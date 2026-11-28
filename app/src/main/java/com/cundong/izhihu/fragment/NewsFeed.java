package com.cundong.izhihu.fragment;

import com.cundong.izhihu.entity.NewsListEntity;
import com.cundong.izhihu.entity.NewsListEntity.NewsEntity;
import com.cundong.izhihu.util.ZhihuUtils;

import java.util.ArrayList;
import java.util.Objects;

/** The newest day's stories and the contiguous history already displayed below them. */
final class NewsFeed {
	final ArrayList<NewsEntity> rows = new ArrayList<>();
	private int firstDaySize;
	private String oldestDate;

	String oldestDate() {
		return oldestDate;
	}

	boolean updateLatest(NewsListEntity page) {
		if (page == null || page.stories == null || page.stories.isEmpty()) {
			return false;
		}
		String newestDate = rows.isEmpty() ? null : rows.get(0).title;
		if (newestDate != null && page.date.compareTo(newestDate) < 0) {
			return false;
		}
		if (page.date.equals(newestDate)) {
			if (sameFirstDay(page)) {
				return false;
			}
			rows.subList(1, firstDaySize).clear();
		} else {
			if (newestDate == null || !newestDate.equals(ZhihuUtils.getBeforeDate(page.date))) {
				rows.clear();
				oldestDate = page.date;
			}
			rows.add(0, header(page.date));
		}
		rows.addAll(1, page.stories);
		firstDaySize = 1 + page.stories.size();
		return true;
	}

	boolean appendPrevious(String requestedFrom, NewsListEntity page) {
		// The API validates the returned date against the requested previous day.
		if (page == null || !requestedFrom.equals(oldestDate)) {
			return false;
		}
		rows.add(header(page.date));
		rows.addAll(page.stories);
		oldestDate = page.date;
		return true;
	}

	private boolean sameFirstDay(NewsListEntity page) {
		if (page.stories.size() + 1 != firstDaySize) {
			return false;
		}
		for (int i = 0; i < page.stories.size(); i++) {
			NewsEntity old = rows.get(i + 1);
			NewsEntity fresh = page.stories.get(i);
			if (old.id != fresh.id || old.is_read != fresh.is_read || old.type != fresh.type
					|| old.subscribed != fresh.subscribed || old.theme_id != fresh.theme_id
					|| old.isTag != fresh.isTag || !Objects.equals(old.title, fresh.title)
					|| !Objects.equals(old.hint, fresh.hint) || !Objects.equals(old.images, fresh.images) || !Objects.equals(old.share_url, fresh.share_url)
					|| !Objects.equals(old.ga_prefix, fresh.ga_prefix) || !Objects.equals(old.theme_name, fresh.theme_name)) {
				return false;
			}
		}
		return true;
	}

	private static NewsEntity header(String date) {
		NewsEntity header = new NewsEntity();
		header.isTag = true;
		header.title = date;
		return header;
	}
}
