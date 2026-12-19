package com.app.dormitory.core;

import android.text.TextUtils;
import android.util.Log;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public final class FirebaseProvider {

    private static final String TAG = "FirebaseProvider";
    private static final String DEFAULT_DATABASE_ID = "(default)";

    private static volatile FirebaseProvider instance;

    private final FirebaseAuth auth;
    private final FirebaseFirestore firestore;

    private FirebaseProvider() {
        FirebaseApp app = FirebaseApp.getInstance();
        this.auth = FirebaseAuth.getInstance(app);

        String dbId = Constants.FIRESTORE_DATABASE_ID;
        if (TextUtils.isEmpty(dbId) || DEFAULT_DATABASE_ID.equals(dbId)) {
            this.firestore = FirebaseFirestore.getInstance(app);
            Log.i(TAG, "Connected Firebase project=" + app.getOptions().getProjectId()
                    + ", database=(default)");
        } else {
            this.firestore = FirebaseFirestore.getInstance(app, dbId);
            Log.i(TAG, "Connected Firebase project=" + app.getOptions().getProjectId()
                    + ", database=" + dbId);
        }
    }

    public static FirebaseProvider getInstance() {
        if (instance == null) {
            synchronized (FirebaseProvider.class) {
                if (instance == null) {
                    instance = new FirebaseProvider();
                }
            }
        }
        return instance;
    }

    public FirebaseAuth getAuth() {
        return auth;
    }

    public FirebaseFirestore getFirestore() {
        return firestore;
    }
}
