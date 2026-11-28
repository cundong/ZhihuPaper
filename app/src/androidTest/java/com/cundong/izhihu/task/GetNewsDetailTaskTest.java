package com.cundong.izhihu.task;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.cundong.izhihu.Constants;
import com.cundong.izhihu.util.ReaderPage;
import com.cundong.izhihu.db.DatabaseHelper;
import com.cundong.izhihu.db.NewsDataSource;
import com.cundong.izhihu.db.NewsFavoriteDataSource;
import com.cundong.izhihu.entity.NewsDetailEntity;
import com.cundong.izhihu.http.NewsApiClient;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

@RunWith(AndroidJUnit4.class)
public class GetNewsDetailTaskTest {

	private Context context;
	private String databaseName;
	private DatabaseHelper helper;
	private NewsDataSource detailCache;
	private NewsFavoriteDataSource library;

	@Before
	public void setUp() {
		context = ApplicationProvider.getApplicationContext();
		databaseName = "zhihu-paper-detail-fallback-" + UUID.randomUUID() + ".db";
		context.deleteDatabase(databaseName);
		helper = DatabaseHelper.createForTesting(context, databaseName);
		detailCache = new NewsDataSource(helper);
		library = new NewsFavoriteDataSource(helper);
	}

	@After
	public void tearDown() {
		if (helper != null) {
			helper.close();
		}
		context.deleteDatabase(databaseName);
	}

	@Test
	public void networkAndInvalidDetailCacheFallBackToMatchingLibraryHtml() throws Exception {
		assertTrue(library.saveLibraryItemAtomically("42", "Library title",
				"https://pic.example.com/42.jpg", "https://daily.zhihu.com/story/42",
				true, "note", Arrays.asList("offline"), "<p>Saved HTML</p>"));
		detailCache.insertOrUpdateNewsList(Constants.NEWS_DETAIL, "detail_42",
				"{\"id\":42,\"title\":\"missing body\"}");

		FailingNetworkTask task = new FailingNetworkTask(context, detailCache, library);
		String result = task.run("42");

		NewsApiClient.Payload<NewsDetailEntity> payload =
				NewsApiClient.parseNewsDetail(result, 42L);
		assertEquals(42L, payload.entity.id);
		assertEquals("Library title", payload.entity.title);
		assertEquals("<p>Saved HTML</p>", payload.entity.body);
	}

	@Test
	public void fallbackDoesNotUseAnotherLibraryArticleOrMalformedCache() {
		assertTrue(library.saveLibraryItemAtomically("43", "Wrong article",
				null, null, true, "", Collections.<String>emptyList(),
				"<p>Wrong body</p>"));
		detailCache.insertOrUpdateNewsList(Constants.NEWS_DETAIL, "detail_42", "not-json");

		FailingNetworkTask task = new FailingNetworkTask(context, detailCache, library);

		assertNull(task.run("42"));
	}

	@Test
	public void cachedArticleIsPreparedOnceWhenTheResponseIsIdentical() throws Exception {
		String cached = story("Cached");
		List<ReaderPage> pages = openCachedStory(cached, cached);
		assertEquals(1, pages.size());
		ReaderPage page = pages.get(0);
		assertEquals("Cached", page.source.entity.title);
		assertEquals("Chapter", page.sections.get(0).getTitle());
		assertEquals(2, page.imageUrls.length);
		assertEquals("//example.org/legacy.jpg", page.imageUrls[1]);
		assertTrue(page.html.contains("reader-section-1"));
		assertTrue(page.html.contains("https://appassets.androidplatform.net/cache/"));
		assertFalse(page.html.contains("untrusted()"));
	}

	@Test
	public void cachedArticleIsDeliveredBeforeChangedNetworkArticle() throws Exception {
		List<ReaderPage> pages = openCachedStory(story("Cached"), story("Updated"));
		assertEquals(2, pages.size());
		assertEquals("Cached", pages.get(0).source.entity.title);
		assertEquals("Updated", pages.get(1).source.entity.title);
		for (ReaderPage page : pages) {
			assertFalse(page.html.contains("查看知乎"));
			assertFalse(page.html.contains("originUrl"));
			assertFalse(page.html.contains("view-more"));
			assertTrue(page.html.contains("正文引用"));
		}
	}

	private String story(String title) {
		com.google.gson.JsonObject json = new com.google.gson.JsonObject();
		json.addProperty("id", 42);
		json.addProperty("title", title);
		json.addProperty("image", "https://example.org/article.jpg");
		json.addProperty("body", "<h2>Chapter</h2><script>untrusted()</script>"
				+ "<div class='meta'><a class='originUrl' href='https://www.zhihu.com/answer/1' hidden>查看知乎原文</a></div>"
				+ "<div class='content'><a href='https://www.zhihu.com/answer/1'>正文引用</a></div>"
				+ "<div class='view-more'><a href='https://www.zhihu.com/question/1'>查看知乎讨论</a></div>"
				+ "<img src='https://example.org/article.jpg' onerror='untrusted()'>"
				+ "<img src='//example.org/legacy.jpg'>");
		return json.toString();
	}

	private List<ReaderPage> openCachedStory(String cached, String network) throws Exception {
		detailCache.insertOrUpdateNewsList(Constants.NEWS_DETAIL, "detail_42", cached);
		List<ReaderPage> pages = new ArrayList<>();
		CountDownLatch finished = new CountDownLatch(1);
		GetNewsDetailTask.Listener listener = new GetNewsDetailTask.Listener() {
			@Override public void onPageReady(ReaderPage page) {
				pages.add(page);
			}
			@Override public void onLoadFinished() {
				finished.countDown();
			}
		};
		GetNewsDetailTask task = new GetNewsDetailTask(context, null, listener) {
			@Override protected String getUrl(String url) {
				return network;
			}
			@Override protected NewsDataSource getDataSource() {
				return detailCache;
			}
		};
		InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> task.execute("42"));
		assertTrue("Reader did not finish", finished.await(10, TimeUnit.SECONDS));
		return pages;
	}

	private static final class FailingNetworkTask extends GetNewsDetailTask {
		private final NewsDataSource detailCache;
		private final NewsFavoriteDataSource library;

		FailingNetworkTask(Context context, NewsDataSource detailCache,
				NewsFavoriteDataSource library) {
			super(context, null, null);
			this.detailCache = detailCache;
			this.library = library;
		}

		String run(String newsId) {
			ReaderPage page = doInBackground(Collections.singletonList(newsId));
			return page == null ? null : page.source.rawJson;
		}

		@Override
		protected String getUrl(String url) throws IOException {
			throw new IOException("offline");
		}

		@Override
		protected NewsDataSource getDataSource() {
			return detailCache;
		}

		@Override
		protected NewsFavoriteDataSource getLibraryDataSource() {
			return library;
		}
	}
}
