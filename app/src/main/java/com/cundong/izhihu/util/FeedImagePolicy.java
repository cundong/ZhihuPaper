package com.cundong.izhihu.util;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;

import androidx.annotation.MainThread;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LiveData;
import androidx.preference.PreferenceManager;

/** Shares the current image download policy between visible lists and the front-page carousel. */
public final class FeedImagePolicy extends LiveData<Boolean> {
	private static FeedImagePolicy instance;

	private final Context application;
	private final SharedPreferences preferences;
	private boolean listeningToNetwork;
	private final SharedPreferences.OnSharedPreferenceChangeListener onPreferenceChanged =
			(prefs, key) -> {
				if (key == null || NetWorkHelper.WIFI_IMAGES_ONLY.equals(key)) updatePolicy();
			};
	private final BroadcastReceiver connectivity = new BroadcastReceiver() {
		@Override public void onReceive(Context context, Intent intent) {
			if (!isInitialStickyBroadcast()) refresh();
		}
	};

	private FeedImagePolicy(Context context) {
		application = context.getApplicationContext();
		preferences = PreferenceManager.getDefaultSharedPreferences(application);
	}

	@MainThread
	public static LiveData<Boolean> get(Context context) {
		if (instance == null) instance = new FeedImagePolicy(context);
		return instance;
	}

	@Override protected void onActive() {
		preferences.registerOnSharedPreferenceChangeListener(onPreferenceChanged);
		updatePolicy();
	}

	@Override protected void onInactive() {
		preferences.unregisterOnSharedPreferenceChangeListener(onPreferenceChanged);
		listenToNetwork(false);
	}

	private void updatePolicy() {
		listenToNetwork(preferences.getBoolean(NetWorkHelper.WIFI_IMAGES_ONLY, false));
		refresh();
	}

	private void listenToNetwork(boolean listen) {
		if (listen == listeningToNetwork) return;
		if (listen) {
			// Dynamically registered CONNECTIVITY_ACTION tracks the default network on API 21+.
			ContextCompat.registerReceiver(application, connectivity, new IntentFilter(
					ConnectivityManager.CONNECTIVITY_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED);
		} else {
			application.unregisterReceiver(connectivity);
		}
		listeningToNetwork = listen;
	}

	private void refresh() {
		boolean allowed = NetWorkHelper.canFetchImages(application);
		if (!Boolean.valueOf(allowed).equals(getValue())) setValue(allowed);
	}
}
