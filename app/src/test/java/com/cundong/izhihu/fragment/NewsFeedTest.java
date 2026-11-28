package com.cundong.izhihu.fragment;

import com.cundong.izhihu.entity.NewsListEntity;
import com.cundong.izhihu.entity.NewsListEntity.NewsEntity;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class NewsFeedTest {
	private final NewsFeed feed = new NewsFeed();

	@Test
	public void identicalLatestAfterPrefetchKeepsEveryRowWithoutAnAdapterUpdate() {
		feed.updateLatest(page("20261128", 4, 3));
		feed.appendPrevious("20261128", page("20261127", 2, 1));
		ArrayList<NewsEntity> visible = new ArrayList<>(feed.rows);

		assertFalse(feed.updateLatest(page("20261128", 4, 3)));
		assertEquals(visible, feed.rows);
		assertEquals("20261127", feed.oldestDate());
	}

	@Test
	public void revisedLatestReplacesOnlyFirstDayAndPagingContinuesFromHistory() {
		feed.updateLatest(page("20261128", 4, 3));
		feed.appendPrevious("20261128", page("20261127", 2));
		NewsEntity history = feed.rows.get(4);

		assertTrue(feed.updateLatest(page("20261128", 5)));
		assertEquals(5L, feed.rows.get(1).id);
		assertTrue(feed.rows.get(2).isTag);
		assertEquals("20261127", feed.rows.get(2).title);
		assertSame(history, feed.rows.get(3));
		assertTrue(feed.appendPrevious("20261127", page("20261126", 1)));
		assertEquals(6, feed.rows.size());
	}

	@Test
	public void sameIdsStillRefreshReadFlagsAndStoryMetadata() {
		feed.updateLatest(page("20261128", 4));
		NewsListEntity read = page("20261128", 4);
		read.stories.get(0).is_read = true;
		assertTrue(feed.updateLatest(read));
		assertTrue(feed.rows.get(1).is_read);

		NewsListEntity edited = page("20261128", 4);
		edited.stories.get(0).is_read = true;
		edited.stories.get(0).images = new ArrayList<>(Arrays.asList("https://example.org/new.jpg"));
		assertTrue(feed.updateLatest(edited));
		assertEquals(edited.stories.get(0).images, feed.rows.get(1).images);
	}

	@Test
	public void olderHeadCannotOverwriteAFeedEvenIfNewerThanItsOldestPage() {
		feed.updateLatest(page("20261128", 4));
		feed.appendPrevious("20261128", page("20261127", 3));
		feed.appendPrevious("20261127", page("20261126", 2));
		assertFalse(feed.updateLatest(page("20261127", 9)));
		assertEquals(6, feed.rows.size());
		assertEquals("20261128", feed.rows.get(0).title);
	}

	@Test
	public void nextDayPrependsAcrossMonthBoundaryAndKeepsInFlightHistoryValid() {
		feed.updateLatest(page("20261031", 4, 3));
		feed.appendPrevious("20261031", page("20261030", 2));
		ArrayList<NewsEntity> existing = new ArrayList<>(feed.rows);

		assertTrue(feed.updateLatest(page("20261101", 5)));
		assertEquals(existing, feed.rows.subList(2, feed.rows.size()));
		assertEquals("20261030", feed.oldestDate());
		assertTrue(feed.appendPrevious("20261030", page("20261029", 1)));
		assertFalse(feed.updateLatest(page("20261101", 5)));
	}

	@Test
	public void newEditionResetsCursorAndRejectsLateOrRepeatedPagination() {
		feed.updateLatest(page("20261126", 2));
		feed.appendPrevious("20261126", page("20261125", 1));
		feed.updateLatest(page("20261128", 4));

		assertFalse(feed.appendPrevious("20261125", page("20261124", 20)));
		assertEquals(2, feed.rows.size());
		assertTrue(feed.appendPrevious("20261128", page("20261127", 3)));
		assertFalse(feed.appendPrevious("20261128", page("20261127", 3)));
		assertEquals(4, feed.rows.size());
	}

	private static NewsListEntity page(String date, long... ids) {
		NewsListEntity page = new NewsListEntity();
		page.date = date;
		page.stories = new ArrayList<>();
		for (long id : ids) {
			NewsEntity story = new NewsEntity();
			story.id = id;
			story.title = "Story " + id;
			page.stories.add(story);
		}
		return page;
	}
}
