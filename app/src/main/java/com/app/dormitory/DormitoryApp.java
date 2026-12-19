package com.app.dormitory;

import android.app.Application;

import com.app.dormitory.core.FirebaseProvider;
import com.app.dormitory.core.SessionManager;
import com.google.firebase.FirebaseApp;

public class DormitoryApp extends Application {

        @Override
        public void onCreate() {
                super.onCreate();
                SessionManager.init(this);
                FirebaseApp.initializeApp(this);
                FirebaseProvider.getInstance();
        }
}
