package com.cundong.izhihu.fragment;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.cundong.izhihu.R;

/** Reading preferences shared with the feed and article renderer. */
public class PrefsFragment extends PreferenceFragmentCompat {
	@Override
	public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
		setPreferencesFromResource(R.xml.prefs, rootKey);
		Preference darkMode = findPreference("dark_theme?");
		darkMode.setOnPreferenceChangeListener((preference, value) -> {
			((OnPreChangeListener) requireActivity()).onChanged((Boolean) value);
			return true;
		});
	}

	@Override
	public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
		super.onViewCreated(view, savedInstanceState);
		setDivider(null);
	}

	public interface OnPreChangeListener {
		void onChanged(boolean darkTheme);
	}
}
