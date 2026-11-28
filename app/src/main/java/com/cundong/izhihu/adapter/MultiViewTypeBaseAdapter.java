package com.cundong.izhihu.adapter;

import java.util.ArrayList;
import java.util.List;

import android.content.Context;
import android.widget.BaseAdapter;

public abstract class MultiViewTypeBaseAdapter<T> extends BaseAdapter {

	protected static int TYPE_COUNTER = 1;
	
	protected Context mContext;
	protected ArrayList<T> mDataList;

	public MultiViewTypeBaseAdapter(Context context, List<T> list) {
		this.mContext = context;
		this.mDataList = list == null ? new ArrayList<T>() : new ArrayList<T>(list);
	}

	public MultiViewTypeBaseAdapter(Context context, List<T> list, int viewTypeCount) {
		this(context, list);
		
		TYPE_COUNTER = viewTypeCount;
	}
	
	public void updateData(List<T> list) {
		this.mDataList = list == null ? new ArrayList<T>() : new ArrayList<T>(list);
		this.notifyDataSetChanged();
	}
	
	@Override
	public int getCount() {
		return mDataList!=null ? mDataList.size() : 0;
	}

	@Override
	public Object getItem(int position) {
		if (position >= mDataList.size())
			return null;
		return mDataList.get(position);
	}

	@Override
	public long getItemId(int position) {
		return position;
	}
	
	@Override
	public int getViewTypeCount() {
		return TYPE_COUNTER;
	}
	
	/**
	 * 该方法需要子类实现，需要根据type返回item布局的resource id
	 * 
	 * @param type
	 * @return
	 */
	public abstract int getItemResourceId(int type);
	
	public void appendData(List<T> rows) {
		mDataList.addAll(rows);
		notifyDataSetChanged();
	}
}
