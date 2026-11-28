package com.cundong.izhihu.fragment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import androidx.annotation.Nullable;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.AbsListView.OnScrollListener;
import android.widget.AdapterView;
import android.widget.AdapterView.OnItemClickListener;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.cundong.izhihu.Constants;
import com.cundong.izhihu.R;
import com.cundong.izhihu.ZhihuApplication;
import com.cundong.izhihu.activity.NewsDetailActivity;
import com.cundong.izhihu.adapter.NewsAdapter;
import com.cundong.izhihu.db.NewsDataSource;
import com.cundong.izhihu.entity.NewsListEntity;
import com.cundong.izhihu.entity.NewsListEntity.NewsEntity;
import com.cundong.izhihu.http.NewsApiClient;
import com.cundong.izhihu.http.NewsApiClient.Payload;
import com.cundong.izhihu.task.BaseGetNewsTask;
import com.cundong.izhihu.task.BaseGetNewsTask.ResponseListener;
import com.cundong.izhihu.task.GetLatestNewsTask;
import com.cundong.izhihu.task.BackgroundTask;
import com.cundong.izhihu.util.ListUtils;
import com.cundong.izhihu.util.ReadingQueue;
import com.cundong.izhihu.util.FeedImagePolicy;
import com.cundong.izhihu.util.ZhihuUtils;

public class NewsListFragment extends BaseFragment implements ResponseListener, OnItemClickListener {

	private ListView mListView;
	private View mEmptyContainer;
	private ProgressBar mProgressBar;
	private NewsAdapter mAdapter = null;
	
	private FeedCarousel carousel;
	private boolean mayFetchImages;
	private List<NewsEntity> covers = Collections.emptyList();
	private final NewsFeed mFeed = new NewsFeed();
	private LoadCacheNewsTask mCacheTask;
	private GetLatestNewsTask mLatestTask;
	private GetMoreNewsTask mMoreTask;
	private long pageRetryAfter;
	
	@Override
	public void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
	}
	
	@Override
	public View onCreateView(LayoutInflater inflater, ViewGroup container,
			Bundle savedInstanceState) {
		
		View view = inflater.inflate(R.layout.fragment_main, container, false);
		
		mPullToRefreshLayout = (SwipeRefreshLayout) view.findViewById(R.id.ptr_layout);
		ListView listView = view.findViewById(R.id.list);
		mListView = listView;
		// The refresh layout's direct child also contains the loading and empty states.
		mPullToRefreshLayout.setOnChildScrollUpCallback((layout, child) -> listView.canScrollList(-1));
		mListView.setOnItemClickListener(this);
		mProgressBar = (ProgressBar) view.findViewById(R.id.progress);
		mEmptyContainer = view.findViewById(R.id.empty_container);
		((TextView) view.findViewById(R.id.empty_title)).setText(R.string.error_list_title);
		((TextView) view.findViewById(R.id.empty_subtitle)).setText(R.string.error_list_subtitle);
		view.findViewById(R.id.empty_retry).setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View retryView) {
				doRefresh();
			}
		});
		
		return view;
	}
	
	@Override
	public void onViewCreated(View view, @Nullable Bundle savedInstanceState) {
		super.onViewCreated(view, savedInstanceState);
		carousel = new FeedCarousel(view.getContext(), story -> openStory(story, covers));
		mListView.addHeaderView(carousel, null, false);
		FeedImagePolicy.get(view.getContext()).observe(getViewLifecycleOwner(), allowed -> {
			mayFetchImages = allowed;
			bindCovers();
		});
		bindCovers();
		if (mFeed.rows.isEmpty()) {
			startCacheLoad();
		} else {
			setAdapter(mFeed.rows);
		}
		startLatestLoad();

		mListView.setOnScrollListener(new OnScrollListener() {

			@Override
			public void onScroll(AbsListView view, int firstVisibleItem,
					int visibleItemCount, int totalItemCount) {
				
				int remaining = totalItemCount - firstVisibleItem - visibleItemCount;
				// Let the first screen fill normally; start the next day a few rows before a moving list runs out.
				int prefetchRows = firstVisibleItem > 0 ? 3 : 0;
				if (remaining <= prefetchRows && mMoreTask == null && mFeed.oldestDate() != null
						&& SystemClock.uptimeMillis() >= pageRetryAfter) {
					mMoreTask = trackViewTask(new GetMoreNewsTask(requireContext(), mFeed.oldestDate()));
					mMoreTask.executeOnExecutor(BackgroundTask.THREAD_POOL_EXECUTOR);
				}
			}
			
			@Override
			public void onScrollStateChanged(AbsListView view, int scrollState) {
				
			}
		});
	}

	private void setAdapter(ArrayList<NewsEntity> newsList) {
		// The carousel replaces the edition's first date label. Other days keep their labels.
		List<NewsEntity> rows = newsList.subList(newsList.isEmpty() ? 0 : 1, newsList.size());
		if (mAdapter == null) {
			mAdapter = new NewsAdapter(requireContext(), rows, getViewLifecycleOwner());
			mListView.setAdapter(mAdapter);
		} else {
			mAdapter.updateData(rows);
		}
	}

	private void setListShown(boolean isListViewShown) {
		mListView.setVisibility(isListViewShown ? View.VISIBLE : View.GONE);
		mEmptyContainer.setVisibility(View.GONE);
		mProgressBar.setVisibility(isListViewShown ? View.GONE : View.VISIBLE);
	}

	private void showEmptyState(int titleRes, int subtitleRes) {
		mListView.setVisibility(View.GONE);
		mProgressBar.setVisibility(View.GONE);
		mEmptyContainer.setVisibility(View.VISIBLE);
		((TextView) getView().findViewById(R.id.empty_title)).setText(titleRes);
		((TextView) getView().findViewById(R.id.empty_subtitle)).setText(subtitleRes);
	}
	
	//读取缓存中的最新新闻
	private class LoadCacheNewsTask extends BackgroundTask<String, Void, NewsListEntity> {

		@Override
		protected NewsListEntity doInBackground(java.util.List<String> params) {

			NewsDataSource dataSource = ZhihuApplication.getDataSource();
			try {
				NewsListEntity cached = dataSource.getLatestNews();
				if (cached != null) ZhihuUtils.setReadStatus4NewsList(cached.stories);
				return cached;
			} catch (Exception ignored) {
				return null;
			}
		}

		@Override
		protected void onPostExecute(NewsListEntity result) {
			forgetViewTask(this);
			if (mCacheTask != this || getView() == null) {
				return;
			}
			mCacheTask = null;
			applyLatest(result);
		}
	}
	
	//下载过往的新闻
	private class GetMoreNewsTask extends BaseGetNewsTask {

		private final String requestedFrom;

		GetMoreNewsTask(Context context, String requestedFrom) {
			super(context, null);
			this.requestedFrom = requestedFrom;
		}
		
		@Override
		protected NewsListEntity doInBackground(java.util.List<String> params) {
			
			String theKey = ZhihuUtils.getBeforeDate(requestedFrom);
			NewsDataSource dataSource = (NewsDataSource) getDataSource();
			String oldContent = null;
			try {
				oldContent = dataSource.getContent(theKey);
			} catch (Exception cacheReadException) {
				cacheReadException.printStackTrace();
			}

			if (!TextUtils.isEmpty(oldContent)) {
				try {
					Payload<NewsListEntity> cached = NewsApiClient.parseNewsList(
							oldContent, theKey);
					isRefreshSuccess = true;
					isContentSame = true;
					mException = null;
					ZhihuUtils.setReadStatus4NewsList(cached.entity.stories);
					return cached.entity;
				} catch (Exception ignored) {
					// A legacy or corrupt row is not a last-good cache. Try the source.
				}
			}

			try {
				String newContent = getUrl(Constants.Url.URLDEFORE + requestedFrom);
				Payload<NewsListEntity> network = NewsApiClient.parseNewsList(
						newContent, theKey);
				try {
					isContentSame = checkIsContentSame(oldContent, network.rawJson);
					if (!isContentSame) {
						dataSource.insertOrUpdateNewsList(Constants.NEWS_LIST,
								theKey, network.rawJson);
					}
				} catch (Exception storageException) {
					// Keep the validated response readable even if cache persistence fails.
					storageException.printStackTrace();
				}
				isRefreshSuccess = true;
				mException = null;
				ZhihuUtils.setReadStatus4NewsList(network.entity.stories);
				return network.entity;
			} catch (Exception e) {
				e.printStackTrace();
				isRefreshSuccess = false;
				mException = e;
				return null;
			}
		}

		@Override
		protected void onPostExecute(NewsListEntity result) {
			forgetViewTask(this);
			if (mMoreTask != this || getView() == null) {
				return;
			}
			mMoreTask = null;
			if (!isRefreshSuccess) {
				// A failed request must not be retried on every scroll callback near the end.
				pageRetryAfter = SystemClock.uptimeMillis() + 2000;
				return;
			}
			int previousSize = mFeed.rows.size();
			if (mFeed.appendPrevious(requestedFrom, result)) {
				mAdapter.appendData(mFeed.rows.subList(previousSize, mFeed.rows.size()));
			}
		}
	}
	
	@Override
	public void onPreExecute() {
		
	}

	@Override
	public void onProgressUpdate(String value) {
		
	}
	
	@Override
	public void onPostExecute(NewsListEntity result) {
		if (getView() == null) {
			return;
		}
		forgetViewTask(mLatestTask);
		mLatestTask = null;
		finishRefresh();
		if (result != null && !ListUtils.isEmpty(result.stories)) {
			// A cache snapshot started before this response must not overwrite it.
			cancelViewTask(mCacheTask);
			mCacheTask = null;
		}
		applyLatest(result);
	}

	private void applyLatest(NewsListEntity result) {
		String previousOldest = mFeed.oldestDate();
		boolean rowsChanged = mFeed.updateLatest(result);
		if (result != null && !mFeed.rows.isEmpty() && result.date.equals(mFeed.rows.get(0).title)) {
			covers = result.top_stories;
			if (covers == null || covers.isEmpty()) {
				// Older cached editions may only contain the ordinary story thumbnails.
				covers = Collections.emptyList();
				for (NewsEntity story : result.stories) {
					if (!ListUtils.isEmpty(story.images)) {
						covers = Collections.singletonList(story);
						break;
					}
				}
			}
			bindCovers();
		}
		if (rowsChanged) {
			if (mMoreTask != null && !mFeed.oldestDate().equals(previousOldest)) {
				cancelViewTask(mMoreTask);
				mMoreTask = null;
			}
			setAdapter(mFeed.rows);
			setListShown(true);
		} else if (mFeed.rows.isEmpty() && mCacheTask == null && mLatestTask == null) {
			showEmptyState(R.string.error_list_title, R.string.error_list_subtitle);
		}
	}

	@Override
	public void onFail(Exception e) {
		if (getView() == null) {
			return;
		}
		forgetViewTask(mLatestTask);
		mLatestTask = null;
		applyLatest(null);
		dealException(e);
	}

	@Override
	protected void doRefresh() {
		pageRetryAfter = 0;
		setListShown(!mFeed.rows.isEmpty());
		startLatestLoad();
	}
	
	@Override
	public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
		
		Object selected = parent.getItemAtPosition(position);
		if (selected instanceof NewsEntity) openStory((NewsEntity) selected, mFeed.rows);
	}

	private void openStory(NewsEntity newsEntity, List<NewsEntity> queue) {

		if (newsEntity == null)
			return;
		if (newsEntity.isTag) {
			return;
		}

		Intent intent = new Intent();
		intent.putExtra("id", newsEntity.id);
		intent.putExtra("newsEntity", newsEntity);

		ArrayList<ReadingQueue.Item> queueItems = new ArrayList<ReadingQueue.Item>();
		for (NewsEntity item : queue) {
			if (item == null || item.isTag || item.id <= 0L) {
				continue;
			}
			String image = ListUtils.isEmpty(item.images) ? item.image : item.images.get(0);
			queueItems.add(new ReadingQueue.Item(item.id, item.title, item.share_url, image));
		}
		ReadingQueue.install(queueItems);
		ReadingQueue.Window window = ReadingQueue.around(newsEntity.id, null, null);
		ReadingQueue.put(intent, ReadingQueue.EXTRA_PREVIOUS, window.getPrevious());
		ReadingQueue.put(intent, ReadingQueue.EXTRA_NEXT, window.getNext());

		intent.setClass(getActivity(), NewsDetailActivity.class);
		startActivity(intent);
		
		SetReadFlagTask task = trackViewTask(new SetReadFlagTask(newsEntity));
		task.executeOnExecutor(BackgroundTask.THREAD_POOL_EXECUTOR);
	}
	
	public void updateList() {
		startCacheLoad();
	}

	private void startCacheLoad() {
		cancelViewTask(mCacheTask);
		mCacheTask = trackViewTask(new LoadCacheNewsTask());
		mCacheTask.executeOnExecutor(BackgroundTask.THREAD_POOL_EXECUTOR);
	}

	private void startLatestLoad() {
		if (mLatestTask != null) {
			mLatestTask.clearListener();
			cancelViewTask(mLatestTask);
		}
		mLatestTask = trackViewTask(new GetLatestNewsTask(requireContext(), this));
		mLatestTask.executeOnExecutor(BackgroundTask.THREAD_POOL_EXECUTOR);
	}

	private void bindCovers() {
		carousel.bind(covers, mayFetchImages);
	}

	@Override
	public void onResume() {
		super.onResume();
		if (carousel != null) carousel.setActive(true);
	}

	@Override
	public void onPause() {
		if (carousel != null) carousel.setActive(false);
		super.onPause();
	}

	@Override
	public void onDestroyView() {
		if (mLatestTask != null) {
			mLatestTask.clearListener();
		}
		if (mMoreTask != null) {
			mMoreTask.clearListener();
		}
		mCacheTask = null;
		mLatestTask = null;
		mMoreTask = null;
		mAdapter = null;
		carousel = null;
		mListView = null;
		mEmptyContainer = null;
		mProgressBar = null;
		mPullToRefreshLayout = null;
		super.onDestroyView();
	}

	@Override
	protected void onRestoreState(Bundle savedInstanceState) {

	}

	@Override
	protected void onSaveState(Bundle outState) {

	}

	@Override
	protected void onFirstTimeLaunched() {

	}
	
	private class SetReadFlagTask extends BackgroundTask<String, Void, Boolean> {

		private NewsEntity mNewsEntity;

		public SetReadFlagTask(NewsEntity newsEntity) {
			mNewsEntity = newsEntity;
		}

		@Override
		protected Boolean doInBackground(java.util.List<String> params) {
			return ZhihuApplication.getNewsReadDataSource().readNews(String.valueOf(mNewsEntity.id));
		}

		@Override
		protected void onPostExecute(Boolean result) {
			forgetViewTask(this);
			if (Boolean.TRUE.equals(result)) {
				ZhihuUtils.setReadStatus4NewsEntity(mFeed.rows, mNewsEntity);
				if (mAdapter != null) mAdapter.notifyDataSetChanged();
			}
		}
	}
}
