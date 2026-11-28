package com.cundong.izhihu.activity;

import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.View;
import android.widget.ImageButton;
import android.graphics.Color;
import android.widget.Toast;

import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.cundong.izhihu.R;
import com.cundong.izhihu.ZhihuApplication;
import com.cundong.izhihu.entity.NewsDetailEntity;
import com.cundong.izhihu.entity.NewsListEntity.NewsEntity;
import com.cundong.izhihu.fragment.NewsDetailFragment;
import com.cundong.izhihu.fragment.NewsDetailFragment.OnContentLoadListener;
import com.cundong.izhihu.task.BackgroundTask;
import com.cundong.izhihu.util.ListUtils;
import com.cundong.izhihu.util.EvernoteShareUtils;
import com.cundong.izhihu.util.NewsUrlUtils;
import com.cundong.izhihu.util.ArticleHtmlRenderer;
import com.cundong.izhihu.util.ReadingQueue;

import java.util.ArrayList;
import java.util.List;

/**
 * 类说明： 	新闻详情页，Activity
 * 
 * @date 	2014-9-20
 * @version 1.0
 */
public class NewsDetailActivity extends BaseActivity implements OnContentLoadListener {

	private ImageButton mFavoriteButton;
	private float swipeStartX, swipeStartY;
	private boolean canSwipeArticle;
	private List<ArticleHtmlRenderer.Section> mSections =
			new ArrayList<ArticleHtmlRenderer.Section>();
	private ReadingQueue.Item mPreviousItem;
	private ReadingQueue.Item mNextItem;
	
	private long mNewsId = 0;
	private NewsEntity mNewsEntity = null;
	private NewsDetailEntity mNewsDetailEntity = null;
	
	private boolean isInFavorite = false;
	private FavoriteStatusGetTask mFavoriteStatusTask;
	private BackgroundTask<Void, Void, Boolean> mFavoriteMutationTask;
	private int mFavoriteGeneration;
	
	@Override
	protected void onCreate(Bundle savedInstanceState) {

		super.onCreate(savedInstanceState);

		setContentView(R.layout.activity_detail);
		View root = findViewById(R.id.reader_root);
		int barColor = ContextCompat.getColor(this, isDarkTheme
				? R.color.reader_actions_dark : R.color.reader_actions_light);
		root.setBackgroundColor(barColor);
		View statusSurface = findViewById(R.id.reader_status_surface);
		getWindow().setStatusBarColor(Color.TRANSPARENT);
		getWindow().setNavigationBarColor(barColor);
		ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
			Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
					| WindowInsetsCompat.Type.displayCutout());
			view.setPadding(bars.left, 0, bars.right, bars.bottom);
			android.view.ViewGroup.LayoutParams params = statusSurface.getLayoutParams();
			params.height = bars.top;
			statusSurface.setLayoutParams(params);
			return insets;
		});
		ViewCompat.requestApplyInsets(root);
		findViewById(R.id.reader_back).setOnClickListener(view -> finish());
		findViewById(R.id.reader_menu).setOnClickListener(this::showReaderActions);
		mFavoriteButton = findViewById(R.id.reader_favorite);
		mFavoriteButton.setOnClickListener(view -> toggleFavorite());
		findViewById(R.id.reader_share).setOnClickListener(view -> {
			Intent share = prepareIntent();
			if (!TextUtils.isEmpty(share.getStringExtra(Intent.EXTRA_TEXT))) {
				startActivity(Intent.createChooser(share, getString(R.string.action_bar_share_with)));
			}
		});

		if (savedInstanceState == null) {
			mPreviousItem = ReadingQueue.get(getIntent(), ReadingQueue.EXTRA_PREVIOUS);
			mNextItem = ReadingQueue.get(getIntent(), ReadingQueue.EXTRA_NEXT);
			
			/**
			 * deal such scheme: <a href="http://daily.zhihu.com/story/4115152">go</>
			 * 
			 * AndroidMainfext.xml config:
			 * <data android:scheme="http" android:host="daily.zhihu.com" android:pathPattern="/story/.*" />
			 */
			Uri data = getIntent().getData();
			mNewsId = NewsUrlUtils.extractStoryId(data == null ? null : data.toString());
			if (mNewsId == 0L) {
				mNewsId = getIntent().getLongExtra("id", 0);
				mNewsEntity = getSerializableExtra(getIntent(), "newsEntity", NewsEntity.class);
			}
		} else {
			mNewsEntity = getSerializable(savedInstanceState, "newsEntity", NewsEntity.class);
			mNewsId = savedInstanceState.getLong("newsID");
			mPreviousItem = ReadingQueue.get(savedInstanceState, ReadingQueue.EXTRA_PREVIOUS);
			mNextItem = ReadingQueue.get(savedInstanceState, ReadingQueue.EXTRA_NEXT);
		}

		if (mNewsId <= 0L) {
			Toast.makeText(this, R.string.fav_add_fail, Toast.LENGTH_SHORT).show();
			finish();
			return;
		}

		updateReadingWindow(mPreviousItem, mNextItem);
		
		if (savedInstanceState == null) {
			Bundle bundle = new Bundle();
			bundle.putLong("id", mNewsId);

			Fragment newFragment = getFragment();
			newFragment.setArguments(bundle);

			setContentFragment(newFragment);
		}

		loadFavoriteStatus();
		executeActivityTask(new MarkArticleReadTask(mNewsId));
	}

	@SuppressWarnings("deprecation")
	private static <T extends java.io.Serializable> T getSerializableExtra(
			Intent intent, String key, Class<T> type) {
		return android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
				? intent.getSerializableExtra(key, type)
				: type.cast(intent.getSerializableExtra(key));
	}

	@SuppressWarnings("deprecation")
	private static <T extends java.io.Serializable> T getSerializable(
			Bundle bundle, String key, Class<T> type) {
		return android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
				? bundle.getSerializable(key, type)
				: type.cast(bundle.getSerializable(key));
	}
	
	@Override
	protected void onResume() {
		super.onResume();
		
		updateReaderActions();
	}

	@Override
	protected void onSaveInstanceState(Bundle outState) {
		super.onSaveInstanceState(outState);
		
		outState.putLong("newsID", mNewsId);
		outState.putSerializable("newsEntity", mNewsEntity);
		ReadingQueue.put(outState, ReadingQueue.EXTRA_PREVIOUS, mPreviousItem);
		ReadingQueue.put(outState, ReadingQueue.EXTRA_NEXT, mNextItem);
	}

	@Override
	protected Fragment getFragment() {
		return new NewsDetailFragment();
	}
	
	@Override
	public boolean dispatchTouchEvent(MotionEvent event) {
		switch (event.getActionMasked()) {
			case MotionEvent.ACTION_DOWN:
				swipeStartX = event.getX();
				swipeStartY = event.getY();
				View article = findViewById(R.id.webview);
				int[] position = new int[2];
				if (article != null) {
					article.getLocationOnScreen(position);
				}
				canSwipeArticle = article != null && article.isShown()
						&& event.getRawY() >= position[1] && event.getRawY() < position[1] + article.getHeight()
						&& !article.canScrollHorizontally(-1) && !article.canScrollHorizontally(1);
				break;
			case MotionEvent.ACTION_POINTER_DOWN:
			case MotionEvent.ACTION_CANCEL:
				canSwipeArticle = false;
				break;
			case MotionEvent.ACTION_UP:
				float distance = event.getX() - swipeStartX;
				float absoluteDistance = Math.abs(distance);
				if (canSwipeArticle && absoluteDistance > 72 * getResources().getDisplayMetrics().density
						&& absoluteDistance > 2 * Math.abs(event.getY() - swipeStartY)
						&& event.getEventTime() - event.getDownTime() < ViewConfiguration.getLongPressTimeout()) {
					boolean movingNext = distance < 0;
					ReadingQueue.Item target = movingNext ? mNextItem : mPreviousItem;
					if (target != null) {
						MotionEvent cancel = MotionEvent.obtain(event);
						cancel.setAction(MotionEvent.ACTION_CANCEL);
						super.dispatchTouchEvent(cancel);
						cancel.recycle();
						canSwipeArticle = false;
						navigateToNeighbor(target, movingNext);
						return true;
					}
				}
				canSwipeArticle = false;
				break;
			default:
				break;
		}
		return super.dispatchTouchEvent(event);
	}

	private void showReaderActions(View anchor) {
		PopupMenu menu = new PopupMenu(this, anchor);
		menu.inflate(R.menu.reader_actions);
		menu.getMenu().findItem(R.id.continuous_previous).setEnabled(mPreviousItem != null);
		menu.getMenu().findItem(R.id.continuous_next).setEnabled(mNextItem != null);
		menu.getMenu().findItem(R.id.menu_item_toc_action_bar).setVisible(mSections.size() >= 2);
		menu.setOnMenuItemClickListener(item -> {
			int id = item.getItemId();
			if (id == R.id.continuous_previous) {
				navigateToNeighbor(mPreviousItem, false);
			} else if (id == R.id.continuous_next) {
				navigateToNeighbor(mNextItem, true);
			} else if (id == R.id.menu_item_toc_action_bar) {
				showTableOfContents();
			} else if (id == R.id.menu_item_evernote_action_bar) {
				shareToEvernote();
			} else {
				return false;
			}
			return true;
		});
		menu.show();
	}

	private void updateReaderActions() {
		mFavoriteButton.setImageResource(isInFavorite
				? R.drawable.reader_star_filled : R.drawable.reader_star);
		mFavoriteButton.setContentDescription(getString(isInFavorite
				? R.string.actionbar_item_fav_cancel : R.string.actionbar_item_fav_add));
		mFavoriteButton.setEnabled(true);
		findViewById(R.id.reader_share).setEnabled(!TextUtils.isEmpty(getArticleShareUrl()));
	}

	private void updateReadingWindow(ReadingQueue.Item fallbackPrevious,
			ReadingQueue.Item fallbackNext) {
		ReadingQueue.Window window = ReadingQueue.around(
				mNewsId, fallbackPrevious, fallbackNext);
		mPreviousItem = window.getPrevious();
		mNextItem = window.getNext();
	}

	private void navigateToNeighbor(ReadingQueue.Item target, boolean movingNext) {
		if (target == null || target.getId() <= 0L || target.getId() == mNewsId) {
			return;
		}

		ReadingQueue.Item oldCurrent = currentQueueItem();
		mNewsId = target.getId();
		onArticleScrolled(mNewsId, 0);
		mNewsEntity = toNewsEntity(target);
		mNewsDetailEntity = null;
		mSections = new ArrayList<ArticleHtmlRenderer.Section>();
		isInFavorite = false;

		updateReadingWindow(movingNext ? oldCurrent : null,
				movingNext ? null : oldCurrent);
		updateReaderActions();

		Bundle bundle = new Bundle();
		bundle.putLong("id", mNewsId);
		Fragment fragment = getFragment();
		fragment.setArguments(bundle);
		setContentFragment(fragment);

		loadFavoriteStatus();
		executeActivityTask(new MarkArticleReadTask(mNewsId));
	}

	private ReadingQueue.Item currentQueueItem() {
		String image = mNewsDetailEntity != null ? mNewsDetailEntity.image
				: mNewsEntity == null || ListUtils.isEmpty(mNewsEntity.images)
				? null : mNewsEntity.images.get(0);
		return new ReadingQueue.Item(mNewsId, getArticleTitle(), getArticleShareUrl(), image);
	}

	private NewsEntity toNewsEntity(ReadingQueue.Item item) {
		NewsEntity entity = new NewsEntity();
		entity.id = item.getId();
		entity.title = item.getTitle();
		entity.share_url = item.getShareUrl();
		if (!TextUtils.isEmpty(item.getImage())) {
			entity.images = new ArrayList<String>();
			entity.images.add(item.getImage());
		}
		return entity;
	}

	private Intent prepareIntent() {
		Intent shareIntent = new Intent(Intent.ACTION_SEND);
		shareIntent.setType("text/plain");
		String title = getArticleTitle();
		String shareText = EvernoteShareUtils.buildShareText(title, getArticleShareUrl());
		if (!TextUtils.isEmpty(title)) {
			shareIntent.putExtra(Intent.EXTRA_TITLE, title);
		}
		if (!TextUtils.isEmpty(shareText)) {
			shareIntent.putExtra(Intent.EXTRA_TEXT, shareText);
		}
		return shareIntent;
	}

	/** Opens 印象笔记 directly when available; a standard chooser is the safe fallback. */
	private void shareToEvernote() {
		Intent shareIntent = prepareIntent();
		if (TextUtils.isEmpty(shareIntent.getStringExtra(Intent.EXTRA_TEXT))) {
			Toast.makeText(this, R.string.evernote_share_unavailable, Toast.LENGTH_SHORT).show();
			return;
		}

		ResolveInfo evernoteTarget = findEvernoteShareTarget(shareIntent);
		try {
			if (evernoteTarget != null && evernoteTarget.activityInfo != null) {
				shareIntent.setPackage(evernoteTarget.activityInfo.packageName);
				startActivity(shareIntent);
			} else {
				startActivity(Intent.createChooser(shareIntent,
						getString(R.string.evernote_share_chooser)));
			}
		} catch (ActivityNotFoundException ignored) {
			startActivity(Intent.createChooser(prepareIntent(),
					getString(R.string.evernote_share_chooser)));
		}
	}

	private ResolveInfo findEvernoteShareTarget(Intent shareIntent) {
		List<ResolveInfo> targets = getPackageManager().queryIntentActivities(shareIntent, 0);
		for (ResolveInfo target : targets) {
			if (EvernoteShareUtils.isEvernoteAppLabel(target.loadLabel(getPackageManager()))) {
				return target;
			}
		}
		return null;
	}

	private String getArticleTitle() {
		return mNewsDetailEntity != null ? mNewsDetailEntity.title
				: mNewsEntity == null ? null : mNewsEntity.title;
	}

	private String getArticleShareUrl() {
		return mNewsDetailEntity != null ? mNewsDetailEntity.share_url
				: mNewsEntity == null ? null : mNewsEntity.share_url;
	}

	private void loadFavoriteStatus() {
		cancelActivityTask(mFavoriteStatusTask);
		mFavoriteStatusTask = trackActivityTask(
				new FavoriteStatusGetTask(mNewsId, ++mFavoriteGeneration));
		mFavoriteStatusTask.executeOnExecutor(BackgroundTask.THREAD_POOL_EXECUTOR);
	}

	private void toggleFavorite() {
		if (mFavoriteMutationTask != null
				&& mFavoriteMutationTask.getStatus() != BackgroundTask.Status.FINISHED) {
			return;
		}
		final long requestedNewsId = mNewsId;
		final int generation = ++mFavoriteGeneration;
		final boolean add = !isInFavorite;
		final String title = getArticleTitle();
		final String shareUrl = getArticleShareUrl();
		final String image = mNewsDetailEntity != null ? mNewsDetailEntity.image
				: mNewsEntity == null || ListUtils.isEmpty(mNewsEntity.images)
				? null : mNewsEntity.images.get(0);
		if (add && (TextUtils.isEmpty(title) || TextUtils.isEmpty(shareUrl))) {
			Toast.makeText(this, R.string.fav_add_fail, Toast.LENGTH_SHORT).show();
			return;
		}
		mFavoriteButton.setEnabled(false);
		mFavoriteMutationTask = trackActivityTask(new BackgroundTask<Void, Void, Boolean>() {
			@Override
			protected Boolean doInBackground(List<Void> params) {
				String id = String.valueOf(requestedNewsId);
				return add
						? ZhihuApplication.getNewsFavoriteDataSource()
								.add2Favorite(id, title, image, shareUrl)
						: ZhihuApplication.getNewsFavoriteDataSource().deleteFromFavorite(id);
			}

			@Override
			protected void onPostExecute(Boolean changed) {
				forgetActivityTask(this);
				if (requestedNewsId != mNewsId || generation != mFavoriteGeneration
						|| isFinishing() || isDestroyed()) {
					return;
				}
				if (Boolean.TRUE.equals(changed)) {
					isInFavorite = add;
					Toast.makeText(NewsDetailActivity.this,
							add ? R.string.fav_add_success : R.string.fav_cancel_success,
							Toast.LENGTH_SHORT).show();
				} else {
					Toast.makeText(NewsDetailActivity.this, R.string.fav_add_fail,
							Toast.LENGTH_SHORT).show();
				}
				updateReaderActions();
			}
		});
		mFavoriteMutationTask.executeOnExecutor(BackgroundTask.THREAD_POOL_EXECUTOR);
	}

	@Override
	public void onArticleScrolled(long id, float pastCover) {
		if (id == mNewsId) {
			findViewById(R.id.reader_status_surface).setAlpha(pastCover);
		}
	}

	@Override
	public void onComplete(NewsDetailEntity newsDetailEntity, List<ArticleHtmlRenderer.Section> sections) {
		// A previous fragment may finish after the reader has already moved on.
		// Never let that stale response replace the active article's share/library state.
		if (newsDetailEntity == null || newsDetailEntity.id != mNewsId) {
			return;
		}
		mNewsDetailEntity = newsDetailEntity;
		mSections = sections;
		updateReaderActions();
	}

	private void showTableOfContents() {
		if (mSections.size() < 2) {
			return;
		}
		CharSequence[] titles = new CharSequence[mSections.size()];
		for (int i = 0; i < mSections.size(); i++) {
			titles[i] = mSections.get(i).getTitle();
		}
		new MaterialAlertDialogBuilder(this)
				.setTitle(R.string.reader_toc_title)
				.setItems(titles, (dialog, which) -> {
					Fragment fragment = getSupportFragmentManager()
							.findFragmentById(R.id.content_container);
					if (fragment instanceof NewsDetailFragment && which >= 0
							&& which < mSections.size()) {
						((NewsDetailFragment) fragment).scrollToSection(
								mSections.get(which).getId());
					}
				})
				.show();
	}

	//获取当前新闻是否已被收藏过
	private class FavoriteStatusGetTask extends BackgroundTask<Void, Void, Boolean> {
		private final long requestedNewsId;
		private final int generation;

		FavoriteStatusGetTask(long requestedNewsId, int generation) {
			this.requestedNewsId = requestedNewsId;
			this.generation = generation;
		}

		@Override
		protected Boolean doInBackground(java.util.List<Void> params) {

			return ZhihuApplication.getNewsFavoriteDataSource()
					.isInFavorite(String.valueOf(requestedNewsId));
		}

		@Override
		protected void onPostExecute(Boolean result) {
			forgetActivityTask(this);
			if (requestedNewsId == mNewsId && generation == mFavoriteGeneration
					&& !isFinishing() && !isDestroyed()) {
				isInFavorite = result;
				updateReaderActions();
			}
		}
	}

	private static class MarkArticleReadTask extends BackgroundTask<Void, Void, Boolean> {
		private final long newsId;

		MarkArticleReadTask(long newsId) {
			this.newsId = newsId;
		}

		@Override
		protected Boolean doInBackground(java.util.List<Void> params) {
			return ZhihuApplication.getNewsReadDataSource().readNews(String.valueOf(newsId));
		}
	}
}
