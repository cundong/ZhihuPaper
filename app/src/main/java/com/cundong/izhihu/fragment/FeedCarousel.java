package com.cundong.izhihu.fragment;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.viewpager.widget.PagerAdapter;
import androidx.viewpager.widget.ViewPager;

import com.bumptech.glide.Glide;
import com.cundong.izhihu.R;
import com.cundong.izhihu.entity.NewsListEntity.NewsEntity;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Horizontally paged front-page covers; the entire header scrolls with the feed. */
final class FeedCarousel extends FrameLayout {
	interface OnStoryClick { void open(NewsEntity story); }

	private final ViewPager pager;
	private final LinearLayout dots;
	private final OnStoryClick onStoryClick;
	private final boolean dark;
	private List<NewsEntity> stories = Collections.emptyList();
	private boolean active;
	private boolean fetchImages;
	private boolean dragging;
	private final Runnable advance = this::pagerAdvance;

	FeedCarousel(Context context, OnStoryClick listener) {
		super(context);
		onStoryClick = listener;
		dark = androidx.preference.PreferenceManager.getDefaultSharedPreferences(context).getBoolean("dark_theme?", false);
		setPadding(0, 0, 0, dp(8));
		pager = new ViewPager(context);
		addView(pager, new LayoutParams(-1, -1));
		dots = new LinearLayout(context);
		dots.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
		LayoutParams indicator = new LayoutParams(-2, dp(4), Gravity.BOTTOM | Gravity.END);
		indicator.setMarginEnd(dp(25));
		indicator.bottomMargin = dp(16);
		addView(dots, indicator);
		pager.addOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener() {
			@Override public void onPageSelected(int position) { renderDots(position); }
			@Override public void onPageScrollStateChanged(int state) {
				dragging = state != ViewPager.SCROLL_STATE_IDLE;
				if (!dragging && stories.size() > 1) {
					if (pager.getCurrentItem() == 0) pager.setCurrentItem(stories.size(), false);
					else if (pager.getCurrentItem() > stories.size()) pager.setCurrentItem(1, false);
				}
				schedule();
			}
		});
	}

	void bind(List<NewsEntity> data, boolean images) {
		if (data == null) data = Collections.emptyList();
		if (fetchImages == images && sameCovers(data)) return;
		fetchImages = images;
		stories = data;
		pager.setAdapter(new Covers());
		pager.setCurrentItem(stories.size() > 1 ? 1 : 0, false);
		renderDots(pager.getCurrentItem());
		requestLayout();
		schedule();
	}

	private boolean sameCovers(List<NewsEntity> data) {
		if (data.size() != stories.size()) return false;
		for (int i = 0; i < stories.size(); i++) {
			NewsEntity a = stories.get(i), b = data.get(i);
			if (a.id != b.id || !Objects.equals(a.title, b.title) || !Objects.equals(coverImage(a), coverImage(b))
					|| !Objects.equals(a.image_hue, b.image_hue) || !Objects.equals(a.hint, b.hint)
					|| !Objects.equals(a.share_url, b.share_url)) return false;
		}
		return true;
	}

	@Override protected void onMeasure(int widthSpec, int heightSpec) {
		int width = MeasureSpec.getSize(widthSpec);
		int maxHeight = Math.round(getResources().getDisplayMetrics().heightPixels * .8f);
		int height = stories.isEmpty() ? dp(8) : Math.min(width, maxHeight);
		super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
	}

	void setActive(boolean active) {
		this.active = active;
		schedule();
	}

	@Override protected void onAttachedToWindow() {
		super.onAttachedToWindow();
		schedule();
	}

	@Override protected void onDetachedFromWindow() {
		removeCallbacks(advance);
		super.onDetachedFromWindow();
	}

	private void schedule() {
		removeCallbacks(advance);
		if (active && isAttachedToWindow() && !dragging && stories.size() > 1) {
			android.view.accessibility.AccessibilityManager manager =
					(android.view.accessibility.AccessibilityManager) getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
			if (manager == null || !manager.isTouchExplorationEnabled()) postDelayed(advance, 5000);
		}
	}

	private void pagerAdvance() {
		pager.setCurrentItem(pager.getCurrentItem() + 1, true);
	}

	private int indexOf(int position) {
		return stories.size() <= 1 ? 0 : (position + stories.size() - 1) % stories.size();
	}

	private void renderDots(int position) {
		dots.removeAllViews();
		if (stories.size() < 2) return;
		for (int i = 0; i < stories.size(); i++) {
			boolean selected = i == indexOf(position);
			GradientDrawable shape = new GradientDrawable();
			shape.setCornerRadius(dp(2));
			shape.setColor(selected ? Color.WHITE : 0x80FFFFFF);
			View dot = new View(getContext());
			dot.setBackground(shape);
			LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(selected ? 16 : 4), dp(4));
			if (i > 0) size.setMarginStart(dp(6));
			dots.addView(dot, size);
		}
	}

	private String coverImage(NewsEntity story) {
		return com.cundong.izhihu.util.NewsUrlUtils.isHttpUrl(story.image) ? story.image : story.images.get(0);
	}

	private int dp(int value) {
		return Math.round(value * getResources().getDisplayMetrics().density);
	}

	private final class Covers extends PagerAdapter {
		@Override public int getCount() { return stories.size() > 1 ? stories.size() + 2 : stories.size(); }

		@Override public boolean isViewFromObject(@NonNull View view, @NonNull Object object) { return view == object; }

		@NonNull @Override public Object instantiateItem(@NonNull ViewGroup container, int position) {
			NewsEntity story = stories.get(indexOf(position));
			View page = LayoutInflater.from(container.getContext()).inflate(R.layout.feed_cover, container, false);
			int color = 0xFF49525A;
			if (story.image_hue != null && story.image_hue.matches("0x[0-9a-fA-F]{6}")) {
				color = Color.parseColor("#" + story.image_hue.substring(2));
			}
			float shade = dark ? .70f : .95f;
			color = Color.rgb(Math.round(Color.red(color) * shade), Math.round(Color.green(color) * shade),
					Math.round(Color.blue(color) * shade));
			page.setBackgroundColor(color);
			page.findViewById(R.id.feed_cover_mask).setBackground(new GradientDrawable(
					GradientDrawable.Orientation.TOP_BOTTOM, new int[]{color & 0x00FFFFFF, color, color}));
			ImageView photo = page.findViewById(R.id.feed_cover_photo);
			photo.setColorFilter(dark ? 0x4D000000 : 0x0D000000, android.graphics.PorterDuff.Mode.SRC_ATOP);
			Glide.with(photo).load(coverImage(story)).onlyRetrieveFromCache(!fetchImages)
					.centerCrop().dontAnimate().into(photo);
			((TextView) page.findViewById(R.id.feed_cover_title)).setText(story.title);
			TextView hint = page.findViewById(R.id.feed_cover_hint);
			hint.setText(story.hint);
			hint.setVisibility(TextUtils.isEmpty(story.hint) ? GONE : VISIBLE);
			page.setContentDescription(story.title + "，" + getContext().getString(R.string.feed_page_position,
					indexOf(position) + 1, stories.size()));
			page.setOnClickListener(v -> onStoryClick.open(story));
			container.addView(page);
			return page;
		}

		@Override public void destroyItem(@NonNull ViewGroup container, int position, @NonNull Object object) {
			View page = (View) object;
			container.removeView(page);
		}
	}
}
