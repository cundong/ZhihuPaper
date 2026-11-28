package com.cundong.izhihu.task;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;

import android.content.Context;

import com.cundong.izhihu.Constants;
import com.cundong.izhihu.ZhihuApplication;
import com.cundong.izhihu.db.NewsDataSource;
import com.cundong.izhihu.db.NewsFavoriteDataSource;
import com.cundong.izhihu.entity.LibraryItemEntity;
import com.cundong.izhihu.http.HttpUtils;
import com.cundong.izhihu.entity.NewsDetailEntity;
import com.cundong.izhihu.http.NewsApiClient;
import com.cundong.izhihu.http.NewsApiClient.Payload;
import com.cundong.izhihu.util.ReaderPage;
import com.google.gson.JsonObject;

/**
 * 类说明： 	下载新闻详情页内容，Task
 * 
 * @date 	2014-9-7
 * @version 1.0
 */
public class GetNewsDetailTask extends BackgroundTask<String, ReaderPage, ReaderPage> {
	public interface Listener {
		void onPageReady(ReaderPage page);
		void onLoadFinished();
	}

	private final Context context;
	private final String visibleContent;
	private Listener listener;

	public GetNewsDetailTask(Context context, String visibleContent, Listener listener) {
		this.context = context.getApplicationContext();
		this.visibleContent = visibleContent;
		this.listener = listener;
	}

	public void clearListener() {
		listener = null;
	}

	@Override
	protected ReaderPage doInBackground(List<String> params) {
		if (params.isEmpty()) {
			return null;
		}
		long id = Long.parseLong(params.get(0));
		String cacheKey = "detail_" + id;
		NewsDataSource dataSource = getDataSource();
		Payload<NewsDetailEntity> cached = null;
		try {
			String raw = dataSource.getContent(cacheKey);
			if (raw != null && !raw.isEmpty()) {
				cached = NewsApiClient.parseNewsDetail(raw, id);
			}
		} catch (Exception ignored) {
			// A missing or malformed row must not block the network or saved-library fallback.
		}

		if (cached != null && visibleContent == null && !isCancelled()) {
			publishProgress(ReaderPage.prepare(context, cached));
		}
		if (isCancelled()) {
			return null;
		}
		Payload<NewsDetailEntity> latest;
		try {
			String raw = getUrl(Constants.Url.URL_DETAIL + id);
			if (cached != null && cached.rawJson.equals(raw)) {
				latest = cached;
			} else {
				latest = NewsApiClient.parseNewsDetail(raw, id);
				try {
					dataSource.insertOrUpdateNewsList(Constants.NEWS_DETAIL, cacheKey, raw);
				} catch (Exception storageFailure) {
					storageFailure.printStackTrace();
				}
			}
		} catch (Exception networkFailure) {
			if (cached != null || visibleContent != null || isCancelled()) {
				return null;
			}
			try {
				latest = buildLibraryPayload(getLibraryDataSource().getLibraryItem(String.valueOf(id)), id);
			} catch (Exception unavailable) {
				return null;
			}
		}
		if (isCancelled() || latest.rawJson.equals(visibleContent)
				|| (visibleContent == null && latest == cached)) {
			return null;
		}
		return ReaderPage.prepare(context, latest);
	}

	@Override
	protected void onProgressUpdate(ReaderPage cached) {
		if (listener != null) {
			listener.onPageReady(cached);
		}
	}

	@Override
	protected void onPostExecute(ReaderPage latest) {
		if (listener != null) {
			if (latest != null) {
				listener.onPageReady(latest);
			}
			listener.onLoadFinished();
		}
	}

	@Override
	protected void onCancelled() {
		if (listener != null) {
			listener.onLoadFinished();
		}
	}

	protected NewsDataSource getDataSource() {
		return ZhihuApplication.getDataSource();
	}

	protected String getUrl(String url) throws Exception {
		return HttpUtils.get(context, url, null);
	}

	/**
	 * Rebuilds the existing detail callback contract from the library's raw article HTML.
	 * The synthesized JSON is passed through the same strict validator used for network/cache data,
	 * so a blank body/title, mismatched ID or malformed optional URL cannot enter the reader.
	 */
	static Payload<NewsDetailEntity> buildLibraryPayload(LibraryItemEntity item, long expectedId)
			throws NewsApiClient.InvalidPayloadException {
		JsonObject json = new JsonObject();
		if (item != null && item.newsId != null) {
			try {
				if (Long.parseLong(item.newsId) == expectedId) {
					json.addProperty("id", expectedId);
					json.addProperty("title", item.title);
					json.addProperty("body", item.body);
					addOptionalWebUrl(json, "image", item.logo);
					addOptionalWebUrl(json, "share_url", item.shareUrl);
				}
			} catch (NumberFormatException ignored) {
				// The strict parser below reports one consistent invalid-payload failure.
			}
		}
		return NewsApiClient.parseNewsDetail(json.toString(), expectedId);
	}

	private static void addOptionalWebUrl(JsonObject json, String name, String value) {
		if (value == null || value.trim().length() == 0) {
			return;
		}
		try {
			URI uri = new URI(value.trim());
			String scheme = uri.getScheme();
			if (("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))
					&& uri.getHost() != null && uri.getHost().length() > 0
					&& uri.getUserInfo() == null) {
				json.addProperty(name, value.trim());
			}
		} catch (URISyntaxException ignored) {
			// Optional stale metadata must not make an otherwise valid offline body unusable.
		}
	}

	protected NewsFavoriteDataSource getLibraryDataSource() {
		return ZhihuApplication.getNewsFavoriteDataSource();
	}
}
