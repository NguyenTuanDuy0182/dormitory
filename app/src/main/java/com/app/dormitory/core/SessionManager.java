package com.app.dormitory.core;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class SessionManager {

    private static final String PREF_NAME = "dormitory_session_prefs";
    private static final String KEY_UID = "uid";
    private static final String KEY_ROLE = "role";
    private static final String KEY_PROFILE_ID = "profile_id";
    private static final String KEY_DISPLAY_NAME = "display_name";
    private static final String KEY_EMAIL = "email";

    private final SharedPreferences prefs;

    public SessionManager(@NonNull Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public void saveSession(@Nullable String uid, @Nullable String role, @Nullable String profileId,
                            @Nullable String displayName, @Nullable String email) {
        prefs.edit()
                .putString(KEY_UID, uid)
                .putString(KEY_ROLE, role)
                .putString(KEY_PROFILE_ID, profileId)
                .putString(KEY_DISPLAY_NAME, displayName)
                .putString(KEY_EMAIL, email)
                .apply();
    }

    @Nullable
    public String getUid() {
        return prefs.getString(KEY_UID, null);
    }

    @NonNull
    public String getRole() {
        return prefs.getString(KEY_ROLE, Constants.ROLE_STUDENT);
    }

    @Nullable
    public String getProfileId() {
        return prefs.getString(KEY_PROFILE_ID, null);
    }

    @Nullable
    public String getDisplayName() {
        return prefs.getString(KEY_DISPLAY_NAME, null);
    }

    @Nullable
    public String getEmail() {
        return prefs.getString(KEY_EMAIL, null);
    }

    public void clear() {
        prefs.edit().clear().apply();
    }
}
