package com.app.dormitory.core;

import android.content.Context;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.app.dormitory.model.UserSession;

public final class SessionManager {

    private static final String LEGACY_PREF_NAME = "dormitory_session_prefs";

    private static volatile SessionManager instance;

    // Store active session in memory only so closing the app never restores login cache
    private volatile UserSession currentSession;

    private SessionManager(@NonNull Context context) {
        // Clear any legacy cached session previously persisted on disk
        context.getApplicationContext()
                .getSharedPreferences(LEGACY_PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .apply();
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
        currentSession = session;
    }

    @Nullable
    public UserSession getSession() {
        UserSession session = currentSession;
        if (session == null
                || TextUtils.isEmpty(session.getUid())
                || TextUtils.isEmpty(session.getRole())) {
            return null;
        }
        return session;
    }

    public boolean hasSession() {
        return getSession() != null;
    }

    @Nullable
    public String getUid() {
        UserSession session = currentSession;
        return session != null ? session.getUid() : null;
    }

    @Nullable
    public String getCccd() {
        UserSession session = currentSession;
        return session != null ? session.getCccd() : null;
    }

    @NonNull
    public String getRole() {
        UserSession session = currentSession;
        if (session == null || TextUtils.isEmpty(session.getRole())) {
            return Constants.ROLE_STUDENT;
        }
        return session.getRole();
    }

    @Nullable
    public String getProfileId() {
        UserSession session = currentSession;
        return session != null ? session.getProfileId() : null;
    }

    @Nullable
    public String getName() {
        UserSession session = currentSession;
        return session != null ? session.getName() : null;
    }

    @Nullable
    public String getEmail() {
        UserSession session = currentSession;
        return session != null ? session.getEmail() : null;
    }

    public boolean isHmcMember() {
        UserSession session = currentSession;
        return session != null && session.isHmcMember();
    }

    public void clear() {
        currentSession = null;
    }
}
