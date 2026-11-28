package com.cundong.izhihu.activity;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.preference.PreferenceManager;

import com.cundong.izhihu.R;

/** Local reading library and reader preferences. */
public class ProfileActivity extends BaseActivity {
	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setupToolbar(R.layout.library_profile, true);
		getSupportActionBar().setDisplayShowTitleEnabled(false);
		getSupportActionBar().setHomeAsUpIndicator(R.drawable.library_back);

		findViewById(R.id.library_profile_favorites).setOnClickListener(v ->
				startActivity(new Intent(this, FavoriteActivity.class)));
		findViewById(R.id.library_profile_download).setOnClickListener(v -> {
			setResult(RESULT_OK, new Intent().setAction(MainActivity.ACTION_DOWNLOAD));
			finish();
		});
		findViewById(R.id.library_profile_settings).setOnClickListener(v ->
				startActivity(new Intent(this, OtherPrefsActivity.class)));
		((ImageView) findViewById(R.id.library_theme_icon)).setImageResource(
				isDarkTheme ? R.drawable.library_sun : R.drawable.library_moon);
		((TextView) findViewById(R.id.library_theme_label)).setText(
				isDarkTheme ? R.string.library_profile_day : R.string.setting_dark_theme_title);
		findViewById(R.id.library_profile_theme).setOnClickListener(v -> {
			boolean dark = !isDarkTheme;
			PreferenceManager.getDefaultSharedPreferences(this).edit()
					.putBoolean(PREF_DARK_THEME, dark).apply();
			syncSplashScreenTheme(dark);
			recreateActivity();
		});
	}

	@Override
	protected void onRestart() {
		super.onRestart();
		if (PreferenceManager.getDefaultSharedPreferences(this)
				.getBoolean(PREF_DARK_THEME, false) != isDarkTheme) {
			recreateActivity();
		}
	}
}
