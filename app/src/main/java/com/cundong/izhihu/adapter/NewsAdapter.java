package com.cundong.izhihu.adapter;

import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.Objects;

import android.content.Context;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import androidx.preference.PreferenceManager;
import androidx.core.content.ContextCompat;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.RequestManager;
import com.bumptech.glide.RequestBuilder;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;
import com.bumptech.glide.request.Request;
import com.bumptech.glide.request.RequestOptions;
import androidx.core.view.ViewCompat;
import com.cundong.izhihu.R;
import com.cundong.izhihu.entity.NewsListEntity.NewsEntity;
import com.cundong.izhihu.util.ListUtils;
import com.cundong.izhihu.util.FeedImagePolicy;
import androidx.lifecycle.LifecycleOwner;

/**
 * 类说明： 新闻列表 Adapter
 * 
 * @date 2014-9-7
 * @version 1.0
 */
public class NewsAdapter extends MultiViewTypeBaseAdapter<NewsEntity> {

	// 带图item
	private static final int TYPE_0 = 0;

	// 不带图item
	private static final int TYPE_1 = 1;

	// tag
	private static final int TYPE_2 = 2;

	private static final DrawableTransitionOptions FAVORITE_THUMBNAIL_TRANSITION =
			DrawableTransitionOptions.withCrossFade(500);

	private final int titleColor;
	private final int readTitleColor;
	private final int selectedColor;
	private final String readDescription;
	private final String unreadDescription;
	private final boolean dark;
	private RequestManager imageRequests;

	// 是否当前为收藏夹Adapter
	private boolean mFavoriteFalg = false;

	private final RequestOptions thumbnailOptions;

	/** Selection is keyed by story identity, never by a mutable filtered-list position. */
	private final Set<Long> mSelectedItemIds = new HashSet<Long>();

	private boolean mayFetchImages;

	public NewsAdapter(Context context, List<NewsEntity> list, LifecycleOwner owner) {
		super(context, list);

		dark = PreferenceManager.getDefaultSharedPreferences(context).getBoolean("dark_theme?", false);
		Resources.Theme theme = context.getTheme();
		TypedArray attributes = theme.obtainStyledAttributes(dark ? R.style.Theme_Daily_AppTheme_Dark
				: R.style.Theme_Daily_AppTheme_Light, new int[] { R.attr.listItemTextNorColor,
				R.attr.listItemTextReadColor, R.attr.listItemDefaultImage });
		titleColor = attributes.getColor(0, Color.BLACK);
		readTitleColor = attributes.getColor(1, titleColor);
		int placeholder = attributes.getResourceId(2, 0);
		attributes.recycle();
		selectedColor = ContextCompat.getColor(context, R.color.listview_multi_sel_bg);
		readDescription = context.getString(R.string.reader_read_state);
		unreadDescription = context.getString(R.string.reader_unread_state);
		thumbnailOptions = new RequestOptions().placeholder(placeholder).error(placeholder)
				.fallback(placeholder).diskCacheStrategy(DiskCacheStrategy.AUTOMATIC).centerCrop();
		FeedImagePolicy.get(context).observe(owner, allowed -> {
			if (mayFetchImages != allowed) {
				mayFetchImages = allowed;
				notifyDataSetChanged();
			}
		});
	}

	public void setFavoriteFlag(boolean favoriteFalg) {
		this.mFavoriteFalg = favoriteFalg;
	}

	public void toggleSelection(int position) {
		NewsEntity item = getNewsItem(position);
		if (item == null || item.id <= 0L) {
			return;
		}
		if (!mSelectedItemIds.add(item.id)) {
			mSelectedItemIds.remove(item.id);
		}
		notifyDataSetChanged();
	}

	private NewsEntity getNewsItem(int position) {
		return position >= 0 && position < mDataList.size() ? mDataList.get(position) : null;
	}

	public void clearSelection() {
		mSelectedItemIds.clear();
		notifyDataSetChanged();
	}

	public int getSelectedCount() {
		return mSelectedItemIds.size();
	}

	public Set<Long> getSelectedNewsIds() {
		return new HashSet<Long>(mSelectedItemIds);
	}

	@Override
	public boolean areAllItemsEnabled() {
		return mFavoriteFalg;
	}

	@Override
	public boolean isEnabled(int position) {
		return !mDataList.get(position).isTag;
	}

	@Override
	public int getViewTypeCount() {
		if (mFavoriteFalg) {
			return 2;
		} else {
			return 3;
		}
	}

	@Override
	public int getItemViewType(int position) {

		NewsEntity newsEntity = mDataList.get(position);

		if (newsEntity.isTag) {
			return TYPE_2;
		}
		if (ListUtils.isEmpty(newsEntity.images)) {
			return TYPE_1;
		}
		return TYPE_0;
	}

	@Override
	public int getItemResourceId(int type) {

		if (!mFavoriteFalg && type != TYPE_2) {
			return R.layout.feed_row;
		}
		switch (type) {
		case TYPE_0:
			return R.layout.list_item;
		case TYPE_1:
			return R.layout.list_item_no_image;
		case TYPE_2:
		default:
			return R.layout.list_date_item;
		}
	}

	@Override
	public View getView(int position, View convertView, ViewGroup parent) {
		NewsEntity story = mDataList.get(position);
		BoundRow holder;
		if (convertView == null) {
			int type = getItemViewType(position);
			convertView = LayoutInflater.from(mContext).inflate(getItemResourceId(type), parent, false);
			holder = new BoundRow(convertView, type);
			convertView.setTag(holder);
		} else {
			holder = (BoundRow) convertView.getTag();
		}

		if (holder.date != null) {
			if (holder.story != story) {
				String date = story.title;
				holder.date.setText(mContext.getString(R.string.feed_date, Integer.parseInt(date.substring(4, 6)),
						Integer.parseInt(date.substring(6, 8))));
			}
		} else {
			holder.bindStory(convertView, story);
		}
		holder.story = story;
		return convertView;
	}

	private final class BoundRow {
		final TextView date;
		final TextView title;
		final TextView hint;
		final ImageView photo;
		NewsEntity story;
		boolean read;
		boolean selected;
		boolean imageNetworkAllowed;
		String imageUrl;
		Request imageRequest;

		BoundRow(View row, int type) {
			date = row.findViewById(R.id.date_text);
			title = row.findViewById(R.id.list_item_title);
			hint = row.findViewById(R.id.feed_hint);
			photo = row.findViewById(R.id.list_item_image);
			if (date != null) {
				ViewCompat.setAccessibilityHeading(date, true);
			}
			if (photo != null) {
				if (type == TYPE_1) {
					photo.setVisibility(View.GONE);
				} else if (dark) {
					photo.setColorFilter(0x45000000, android.graphics.PorterDuff.Mode.SRC_ATOP);
				}
			}
			if (title != null && mFavoriteFalg) title.setLineSpacing(0f, 1.12f);
		}

		void bindStory(View row, NewsEntity next) {
			// Pagination can cause ListView to rebind an unchanged visible row.
			if (story != next) {
				title.setText(next.title);
				if (hint != null) {
					hint.setText(next.hint);
					hint.setVisibility(TextUtils.isEmpty(next.hint) ? View.GONE : View.VISIBLE);
				}
				row.setContentDescription(hint == null || TextUtils.isEmpty(next.hint)
						? next.title : next.title + "，" + next.hint);
			}
			// The read bit can change on the same published story object.
			if (!mFavoriteFalg && (story == null || read != next.is_read)) {
				read = next.is_read;
				title.setTextColor(read ? readTitleColor : titleColor);
				ViewCompat.setStateDescription(row, read ? readDescription : unreadDescription);
			}
			if (photo != null && !ListUtils.isEmpty(next.images)) {
				String url = next.images.get(0);
				if (!Objects.equals(imageUrl, url) || imageNetworkAllowed != mayFetchImages
						|| imageRequest == null || (!imageRequest.isRunning() && !imageRequest.isComplete())) {
					imageUrl = url;
					imageNetworkAllowed = mayFetchImages;
					if (imageRequests == null) imageRequests = Glide.with(mContext);
					RequestBuilder<Drawable> image = imageRequests.load(url)
							.apply(thumbnailOptions).onlyRetrieveFromCache(!mayFetchImages);
					if (mFavoriteFalg) image.transition(FAVORITE_THUMBNAIL_TRANSITION);
					imageRequest = image.into(photo).getRequest();
				}
			}
			if (mFavoriteFalg) {
				boolean select = mSelectedItemIds.contains(next.id);
				if (selected != select) {
					selected = select;
					row.setBackgroundColor(select ? selectedColor : Color.TRANSPARENT);
				}
			}
		}
	}
}
