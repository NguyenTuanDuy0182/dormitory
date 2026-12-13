package com.app.dormitory.core;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.app.dormitory.model.UserSession;

public final class SessionManager {

    private static final String PREF_NAME = "dormitory_session_prefs";
    private static final String KEY_UID = "uid";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_ROLE = "role";
    private static final String KEY_PROFILE_ID = "profile_id";
    private static final String KEY_NAME = "name";
    private static final String KEY_IS_HMC_MEMBER = "is_hmc_member";

    private static volatile SessionManager instance;

    private final SharedPreferences prefs;

    private SessionManager(@NonNull Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static void init(@NonNull Context context) {
        if (instance == null) {
            synchronized (SessionManager.class) {
                if (instance == null) {
                    instance = new SessionManager(context);
                }
            }
        }
    }

    @NonNull
    public static SessionManager getInstance() {
        if (instance == null) {
            throw new IllegalStateException("SessionManager.init(context) must be called in DormitoryApp.onCreate()");
        }
        return instance;
    }

    public void save(@NonNull UserSession session) {
        prefs.edit()
                .putString(KEY_UID, session.getUid())
                .putString(KEY_EMAIL, session.getEmail())
                .putString(KEY_ROLE, session.getRole())
                .putString(KEY_PROFILE_ID, session.getProfileId())
                .putString(KEY_NAME, session.getName())
                .putBoolean(KEY_IS_HMC_MEMBER, session.isHmcMember())
                .apply();
    }

    @Nullable
    public UserSession getSession() {
        String uid = prefs.getString(KEY_UID, null);
        String role = prefs.getString(KEY_ROLE, null);
        if (TextUtils.isEmpty(uid) || TextUtils.isEmpty(role)) {
            return null;
        }
        return new UserSession(
                uid,
                prefs.getString(KEY_EMAIL, null),
                role,
                prefs.getString(KEY_PROFILE_ID, null),
                prefs.getString(KEY_NAME, null),
                prefs.getBoolean(KEY_IS_HMC_MEMBER, false)
        );
    }

    public boolean hasSession() {
        return getSession() != null;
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
    public String getName() {
        return prefs.getString(KEY_NAME, null);
    }

    @Nullable
    public String getEmail() {
        return prefs.getString(KEY_EMAIL, null);
    }

    public boolean isHmcMember() {
        return prefs.getBoolean(KEY_IS_HMC_MEMBER, false);
    }

    public void clear() {
        prefs.edit().clear().apply();
    }
}
