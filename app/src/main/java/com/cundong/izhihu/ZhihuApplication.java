package com.cundong.izhihu;

import android.app.Application;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceManager;
import androidx.work.Configuration;
import androidx.work.WorkManager;

import com.cundong.izhihu.db.DatabaseHelper;
import com.cundong.izhihu.db.NewsDataSource;
import com.cundong.izhihu.db.NewsFavoriteDataSource;
import com.cundong.izhihu.db.NewsReadDataSource;
import com.cundong.izhihu.task.BackgroundTask;

public class ZhihuApplication extends Application implements Configuration.Provider {

	private static ZhihuApplication mApplication;
	private static NewsDataSource mNewsDataSource;
	private static NewsReadDataSource mNewsReadDataSource;
	private static NewsFavoriteDataSource mNewsFavoriteDataSource;

	@Override
	public void onCreate() {
		super.onCreate();
		mApplication = this;
		// Start the asynchronous preference-file read before the first Activity requests its theme.
		PreferenceManager.getDefaultSharedPreferences(this);
		// Recover previously scheduled work even if this process was opened by a story link.
		Looper.myQueue().addIdleHandler(() -> {
			BackgroundTask.THREAD_POOL_EXECUTOR.execute(() -> WorkManager.getInstance(this));
			return false;
		});
	}

	@NonNull
	@Override
	public Configuration getWorkManagerConfiguration() {
		return new Configuration.Builder().build();
	}

	public static ZhihuApplication getInstance() {
		return mApplication;
	}

	// The first data task opens or upgrades SQLite on its own worker thread.
	public static synchronized NewsDataSource getDataSource() {
		if (mNewsDataSource == null) {
			mNewsDataSource = new NewsDataSource(DatabaseHelper.getInstance(mApplication));
		}
		return mNewsDataSource;
	}

	public static synchronized NewsReadDataSource getNewsReadDataSource() {
		if (mNewsReadDataSource == null) {
			mNewsReadDataSource = new NewsReadDataSource(DatabaseHelper.getInstance(mApplication));
		}
		return mNewsReadDataSource;
	}

	public static synchronized NewsFavoriteDataSource getNewsFavoriteDataSource() {
		if (mNewsFavoriteDataSource == null) {
			mNewsFavoriteDataSource = new NewsFavoriteDataSource(DatabaseHelper.getInstance(mApplication));
		}
		return mNewsFavoriteDataSource;
	}
}
