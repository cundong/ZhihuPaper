package com.cundong.izhihu.fragment;

import java.util.List;

import org.json.JSONObject;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.net.Uri;
import android.os.Bundle;
import androidx.preference.PreferenceManager;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;

import androidx.webkit.WebViewAssetLoader;
import androidx.core.content.ContextCompat;

import com.cundong.izhihu.R;
import com.cundong.izhihu.activity.NewsDetailImageActivity;
import com.cundong.izhihu.entity.NewsDetailEntity;
import com.cundong.izhihu.task.DetailImageDownloadTask;
import com.cundong.izhihu.task.GetNewsDetailTask;
import com.cundong.izhihu.task.ResponseListener;
import com.cundong.izhihu.util.ArticleHtmlRenderer;
import com.cundong.izhihu.util.NetWorkHelper;
import com.cundong.izhihu.util.NewsUrlUtils;
import com.cundong.izhihu.util.ReaderPage;
import com.cundong.izhihu.task.BackgroundTask;
import com.cundong.izhihu.util.ReaderProgress;
import com.cundong.izhihu.util.ZhihuUtils;

/**
 * 类说明： 	新闻详情页Fragment
 * 
 * @date 	2014-9-20
 * @version 1.0
 */
public class NewsDetailFragment extends BaseFragment implements GetNewsDetailTask.Listener {
	
	private ProgressBar mProgressBar;
	private WebView mWebView;
	private View mErrorContainer;
	private int mPageRevision;
	private String mDocumentUrl;
	private boolean mRetryImages;
	private ViewTreeObserver.OnGlobalLayoutListener mRestoreLayoutListener;
	private static final String APP_ASSET_HOST = "appassets.androidplatform.net";

	private long mNewsId = 0;
	private String[] mDetailImageUrls;
	private String mRenderedContent;
	private int mPendingProgress;
	private DetailImageDownloadTask mImageDownloadTask;
	private GetNewsDetailTask mDetailTask;
	// Keeps the weak task callback alive exactly as long as this view lifecycle.
	private ResponseListener mImageDownloadListener;
	
	private OnContentLoadListener mListener = null;
		
	@Override
	public void onAttach(Context context) {
		super.onAttach(context);
		try {
			mListener = (OnContentLoadListener) context;
		} catch (ClassCastException e) {
			throw new ClassCastException(context.toString()
					+ " must implement OnContentLoadListener");
		}
	}
	
	@Override
	public void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
	}
	
	@Override
	public View onCreateView(LayoutInflater inflater, ViewGroup container,
			Bundle savedInstanceState) {

		View rootView = inflater.inflate(R.layout.fragment_detail, container, false);
		
		mProgressBar = (ProgressBar) rootView.findViewById(R.id.progress);
		mPullToRefreshLayout = (SwipeRefreshLayout) rootView.findViewById(R.id.ptr_layout);
		WebView webView = rootView.findViewById(R.id.webview);
		mWebView = webView;
		webView.getViewTreeObserver().addOnScrollChangedListener(() -> {
			if (mListener != null && webView.getWidth() > 0) {
				float screenWidths = webView.getScrollY() / (float) webView.getWidth();
				mListener.onArticleScrolled(mNewsId, Math.max(0f, Math.min(1f, (screenWidths - .75f) * 5f)));
			}
		});
		// The direct child is the container shared with the progress and error views.
		mPullToRefreshLayout.setOnChildScrollUpCallback((layout, child) -> webView.canScrollVertically(-1));
		mErrorContainer = rootView.findViewById(R.id.detail_error_container);
		rootView.findViewById(R.id.detail_retry).setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View retryView) {
				doRefresh();
			}
		});
		java.io.File imageCacheDir = ZhihuUtils.getDetailImageCacheDir(getActivity());
		WebViewAssetLoader assetLoader = new WebViewAssetLoader.Builder()
				.addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(getActivity()))
				.addPathHandler("/cache/", new WebViewAssetLoader.InternalStoragePathHandler(
						getActivity(), imageCacheDir))
				.build();

		setUpWebViewDefaults(mWebView);
		mPendingProgress = loadReaderProgress();

		mWebView.setWebViewClient(createWebViewClient(assetLoader));
		startDetailLoad();
		
		return rootView;
	}
	
	@SuppressLint("SetJavaScriptEnabled")
	private void setUpWebViewDefaults(WebView webView) {
		
		// 设置缓存模式
		mWebView.getSettings().setCacheMode(WebSettings.LOAD_CACHE_ELSE_NETWORK);
		mWebView.getSettings().setJavaScriptEnabled(true);
		mWebView.getSettings().setDomStorageEnabled(true);
		mWebView.getSettings().setDefaultTextEncodingName("utf-8");
		mWebView.getSettings().setLoadsImagesAutomatically(true);

		// Local assets and cached images are served from a dedicated HTTPS origin.
		// Remote article HTML must not receive file/content access or a Java bridge.
		mWebView.getSettings().setAllowFileAccess(false);
		mWebView.getSettings().setAllowContentAccess(false);
		mWebView.getSettings().setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);

		// Use WideViewport and Zoom out if there is no viewport defined
		mWebView.getSettings().setUseWideViewPort(true);
		mWebView.getSettings().setLoadWithOverviewMode(false);
		mWebView.getSettings().setLayoutAlgorithm(WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING);
		mWebView.getSettings().setSupportZoom(true);
		mWebView.getSettings().setBuiltInZoomControls(true);
		mWebView.getSettings().setDisplayZoomControls(false);
		mWebView.getSettings().setTextZoom(ArticleHtmlRenderer.textZoomForFontScale(
				getResources().getConfiguration().fontScale));
				
		mWebView.setVerticalScrollBarEnabled(false);
		mWebView.setHorizontalScrollBarEnabled(false);
		
		mWebView.getSettings().setJavaScriptCanOpenWindowsAutomatically(false);
		
		mWebView.setWebChromeClient(new WebChromeClient() {
			 
		    @Override
		    public boolean onConsoleMessage(android.webkit.ConsoleMessage cm) {
		        if (com.cundong.izhihu.BuildConfig.DEBUG) {
		            mLogger.d("WebView console [" + cm.messageLevel() + "] "
		                    + cm.message() + " @" + cm.lineNumber());
		        }
		        return true;
		    }
		});
		
		//设置webView背景
		Resources.Theme theme = getActivity().getTheme();
		TypedArray typedArray = null;
		
		SharedPreferences mPerferences = PreferenceManager
				.getDefaultSharedPreferences(getActivity());
		
		if (mPerferences.getBoolean("dark_theme?", false)) {
			typedArray = theme.obtainStyledAttributes(R.style.Theme_Daily_AppTheme_Dark, 
					new int[] { R.attr.webViewBackground });
		} else {
			typedArray = theme.obtainStyledAttributes(R.style.Theme_Daily_AppTheme_Light, 
					new int[] { R.attr.webViewBackground }); 
		}
		
		mWebView.setBackgroundColor(ContextCompat.getColor(requireContext(),
				typedArray.getResourceId(0, 0)));
		typedArray.recycle();
	}
	
	private void setWebViewShown(boolean shown) {
		mWebView.setVisibility(shown ? View.VISIBLE : View.GONE);
		mProgressBar.setVisibility(shown ? View.GONE : View.VISIBLE);
		mErrorContainer.setVisibility(View.GONE);
	}

	private void showDetailError() {
		finishRefresh();
		mProgressBar.setVisibility(View.GONE);
		mWebView.setVisibility(View.GONE);
		mErrorContainer.setVisibility(View.VISIBLE);
	}

	@Override
	protected void doRefresh() {
		if (isAdded()) {
			mRetryImages = mRenderedContent != null;
			startDetailLoad();
		}
	}

	private void startDetailLoad() {
		if (mDetailTask != null) {
			mDetailTask.clearListener();
			cancelViewTask(mDetailTask);
		}
		if (mRenderedContent == null) {
			setWebViewShown(false);
		}
		mDetailTask = trackViewTask(new GetNewsDetailTask(requireContext(), mRenderedContent, this));
		mDetailTask.executeOnExecutor(BackgroundTask.THREAD_POOL_EXECUTOR, String.valueOf(mNewsId));
	}

	@Override
	public void onPageReady(ReaderPage page) {
		if (mWebView == null || page.source.entity.id != mNewsId) {
			return;
		}
		if (mRenderedContent != null && mPendingProgress == 0) {
			mPendingProgress = ReaderProgress.fromScrollPosition(mWebView.getScrollY(), getMaximumScrollY());
		}
		removeProgressListener();
		cancelImageDownload();
		mRetryImages = false;
		mListener.onComplete(page.source.entity, page.sections);
		mDetailImageUrls = page.imageUrls;
		mRenderedContent = page.source.rawJson;
		// Relative assets still resolve in /assets/www/. The query distinguishes late callbacks
		// from the previous document in the same WebView.
		mDocumentUrl = ReaderPage.ASSET_BASE + "?page=" + (++mPageRevision);
		mWebView.loadDataWithBaseURL(mDocumentUrl, page.html, "text/html", "UTF-8", mDocumentUrl);
		setWebViewShown(true);
	}

	@Override
	public void onLoadFinished() {
		forgetViewTask(mDetailTask);
		mDetailTask = null;
		finishRefresh();
		if (mWebView != null && mRenderedContent == null) {
			showDetailError();
		} else if (mRetryImages) {
			mRetryImages = false;
			startImageDownloads();
		}
	}

	private WebViewClient createWebViewClient(WebViewAssetLoader assetLoader) {
		return new WebViewClient() {

			@Override
			public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
				return assetLoader.shouldInterceptRequest(request.getUrl());
			}

			@Override
			@SuppressWarnings("deprecation") // Required fallback callback for API 21-23.
			public WebResourceResponse shouldInterceptRequest(WebView view, String url) {
				return assetLoader.shouldInterceptRequest(Uri.parse(url));
			}

			@Override
			@SuppressWarnings("deprecation") // Required fallback callback for API 21-23.
			public boolean shouldOverrideUrlLoading(WebView view, String url) {
				Uri uri = Uri.parse(url);
				if (APP_ASSET_HOST.equals(uri.getHost())) {
					return false;
				}
				if ("zhihupaper-image".equals(uri.getScheme()) && "open".equals(uri.getHost())) {
					openCachedImage(uri.getQueryParameter("file"));
					return true;
				}
				if (NewsUrlUtils.isHttpUrl(url)) {
					Intent intent = new Intent(Intent.ACTION_VIEW, uri);
					try {
						startActivity(intent);
					} catch (android.content.ActivityNotFoundException missingBrowser) {
						android.widget.Toast.makeText(requireContext(), R.string.reader_no_browser,
								android.widget.Toast.LENGTH_SHORT).show();
					}
				}
				return true;
			}

			@Override
			public void onPageFinished(WebView view, String url) {
				if (view != mWebView || !TextUtils.equals(url, mDocumentUrl)) {
					return;
				}
				if (com.cundong.izhihu.BuildConfig.DEBUG) {
					mLogger.i("Article page finished");
				}
				restoreReaderProgressWhenReady();
				startImageDownloads();
			}
		};
	}

	private void cancelImageDownload() {
		if (mImageDownloadTask != null) {
			mImageDownloadTask.clearListener();
			mImageDownloadTask.cancel(true);
			mImageDownloadTask = null;
		}
		mImageDownloadListener = null;
	}

	private void startImageDownloads() {
		if (!isAdded() || mWebView == null || mDetailImageUrls == null || mDetailImageUrls.length == 0
				|| !NetWorkHelper.canFetchImages(requireContext())) {
			return;
		}
		cancelImageDownload();
		mImageDownloadListener = new ResponseListener() {
			@Override public void onPreExecute() { }
			@Override public void onPostExecute(String content) { }
			@Override public void onProgressUpdate(String imageUrl) {
				runJavascript("img_replace_by_url(" + JSONObject.quote(imageUrl) + ");");
			}
			@Override public void onFail(Exception error) {
				mLogger.error(error);
			}
		};
		mImageDownloadTask = new DetailImageDownloadTask(requireContext(), mImageDownloadListener);
		mImageDownloadTask.executeOnExecutor(BackgroundTask.DOWNLOAD_THREAD_POOL_EXECUTOR, mDetailImageUrls);
	}

	private void runJavascript(String javascript) {
		if (!isAdded() || mWebView == null) {
			return;
		}
		mWebView.evaluateJavascript(javascript, null);
	}

	public void scrollToSection(String sectionId) {
		if (!TextUtils.isEmpty(sectionId)) {
			runJavascript("scrollToReaderSection(" + JSONObject.quote(sectionId) + ");");
		}
	}

	private boolean shouldRestoreReaderProgress() {
		return PreferenceManager.getDefaultSharedPreferences(getActivity())
				.getBoolean("reader_restore_progress", true);
	}

	private int loadReaderProgress() {
		if (!shouldRestoreReaderProgress()) {
			return 0;
		}
		return PreferenceManager.getDefaultSharedPreferences(getActivity())
				.getInt(ReaderProgress.preferenceKey(mNewsId), 0);
	}

	private void restoreReaderProgressWhenReady() {
		if (mPendingProgress <= 0 || mWebView == null || mRestoreLayoutListener != null) {
			return;
		}
		mRestoreLayoutListener = () -> {
			int maxScroll = getMaximumScrollY();
			if (maxScroll > 0) {
				mWebView.scrollTo(0, Math.round(maxScroll * (mPendingProgress / (float) ReaderProgress.MAX_PROGRESS)));
				mPendingProgress = 0;
				removeProgressListener();
			}
		};
		mWebView.getViewTreeObserver().addOnGlobalLayoutListener(mRestoreLayoutListener);
		mRestoreLayoutListener.onGlobalLayout();
	}

	private void removeProgressListener() {
		if (mRestoreLayoutListener != null && mWebView.getViewTreeObserver().isAlive()) {
			mWebView.getViewTreeObserver().removeOnGlobalLayoutListener(mRestoreLayoutListener);
		}
		mRestoreLayoutListener = null;
	}

	private void saveReaderProgress() {
		if (!isAdded() || mWebView == null || mRenderedContent == null || mPendingProgress > 0
				|| !shouldRestoreReaderProgress()) {
			return;
		}
		int maxScroll = getMaximumScrollY();
		if (maxScroll > 0) {
			int progress = ReaderProgress.fromScrollPosition(mWebView.getScrollY(), maxScroll);
			PreferenceManager.getDefaultSharedPreferences(getActivity()).edit()
					.putInt(ReaderProgress.preferenceKey(mNewsId), progress).apply();
		}
	}

	private int getMaximumScrollY() {
		return mWebView == null ? 0 : maximumScrollY(mWebView);
	}

	@SuppressWarnings("deprecation") // No public replacement exposes WebView's rendered content scale.
	private static int maximumScrollY(WebView webView) {
		return Math.max(0, Math.round(webView.getContentHeight() * webView.getScale())
				- webView.getHeight());
	}

	@Override
	public void onPause() {
		saveReaderProgress();
		super.onPause();
	}

	@Override
	public void onDestroyView() {
		saveReaderProgress();
		if (mDetailTask != null) {
			mDetailTask.clearListener();
		}
		removeProgressListener();
		cancelImageDownload();
		mRenderedContent = null;
		mDocumentUrl = null;
		mRetryImages = false;
		mDetailImageUrls = null;
		mDetailTask = null;
		if (mWebView != null) {
			mWebView.stopLoading();
			mWebView.setWebChromeClient(null);
			mWebView.setWebViewClient(null);
			mWebView.destroy();
			mWebView = null;
		}
		mProgressBar = null;
		mErrorContainer = null;
		mPullToRefreshLayout = null;
		super.onDestroyView();
	}

	@Override
	public void onDetach() {
		mListener = null;
		super.onDetach();
	}

	private void openCachedImage(String fileName) {
		if (!isAdded() || !ZhihuUtils.isCacheImgFileName(fileName)) {
			return;
		}
		Intent intent = new Intent(getActivity(), NewsDetailImageActivity.class);
		intent.putExtra("imageUrl", new java.io.File(ZhihuUtils.getDetailImageCacheDir(getActivity()), fileName).getAbsolutePath());
		startActivity(intent);
	}
	
	/**
	 * WebView正文加载成功之后的回调接口
	 * 
	 */
	public interface OnContentLoadListener {
		void onComplete(NewsDetailEntity newsDetailEntity, List<ArticleHtmlRenderer.Section> sections);
		void onArticleScrolled(long id, float pastCover);
	}

	@Override
	protected void onRestoreState(Bundle savedInstanceState) {
		mNewsId = savedInstanceState.getLong("id");
	}

	@Override
	protected void onSaveState(Bundle outState) {
		outState.putLong("id", mNewsId);
	}

	@Override
	protected void onFirstTimeLaunched() {
		Bundle bundle = getArguments();
		mNewsId = bundle != null ? bundle.getLong("id") : 0;
	}
}
