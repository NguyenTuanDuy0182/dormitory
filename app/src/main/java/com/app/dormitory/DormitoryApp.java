package com.app.dormitory;

import android.app.Application;

import com.app.dormitory.core.SessionManager;

public class DormitoryApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        SessionManager.init(this);
    }
}
