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
    private static final String KEY_CCCD = "cccd";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_ROLE = "role";
    private static final String KEY_PROFILE_ID = "profile_id";
    private static final String KEY_NAME = "name";
    private static final String KEY_IS_HMC_MEMBER = "is_hmc_member";
    private static final String KEY_DOB = "dob";
    private static final String KEY_GENDER = "gender";
    private static final String KEY_SCHOOL = "school";
    private static final String KEY_MAJOR = "major";
    private static final String KEY_ACADEMIC_YEAR = "academic_year";
    private static final String KEY_PHONE = "phone";
    private static final String KEY_ADDRESS = "address";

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
                .putString(KEY_CCCD, session.getCccd())
                .putString(KEY_EMAIL, session.getEmail())
                .putString(KEY_ROLE, session.getRole())
                .putString(KEY_PROFILE_ID, session.getProfileId())
                .putString(KEY_NAME, session.getName())
                .putBoolean(KEY_IS_HMC_MEMBER, session.isHmcMember())
                .putString(KEY_DOB, session.getDob())
                .putString(KEY_GENDER, session.getGender())
                .putString(KEY_SCHOOL, session.getSchool())
                .putString(KEY_MAJOR, session.getMajor())
                .putString(KEY_ACADEMIC_YEAR, session.getAcademicYear())
                .putString(KEY_PHONE, session.getPhone())
                .putString(KEY_ADDRESS, session.getAddress())
                .apply();
    }

    @Nullable
    public UserSession getSession() {
        String uid = prefs.getString(KEY_UID, null);
        String role = prefs.getString(KEY_ROLE, null);
        if (TextUtils.isEmpty(uid) || TextUtils.isEmpty(role)) {
            return null;
        }
        UserSession session = new UserSession(
                uid,
                prefs.getString(KEY_CCCD, null),
                prefs.getString(KEY_EMAIL, null),
                role,
                prefs.getString(KEY_PROFILE_ID, null),
                prefs.getString(KEY_NAME, null),
                prefs.getBoolean(KEY_IS_HMC_MEMBER, false)
        );
        session.setDob(prefs.getString(KEY_DOB, null));
        session.setGender(prefs.getString(KEY_GENDER, null));
        session.setSchool(prefs.getString(KEY_SCHOOL, null));
        session.setMajor(prefs.getString(KEY_MAJOR, null));
        session.setAcademicYear(prefs.getString(KEY_ACADEMIC_YEAR, null));
        session.setPhone(prefs.getString(KEY_PHONE, null));
        session.setAddress(prefs.getString(KEY_ADDRESS, null));
        return session;
    }

    public boolean hasSession() {
        return getSession() != null;
    }

    @Nullable
    public String getUid() {
        return prefs.getString(KEY_UID, null);
    }

    @Nullable
    public String getCccd() {
        return prefs.getString(KEY_CCCD, null);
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
