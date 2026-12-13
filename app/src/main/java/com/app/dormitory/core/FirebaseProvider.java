package com.app.dormitory.core;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public final class FirebaseProvider {

    private static volatile FirebaseProvider instance;

    private final FirebaseAuth auth;
    private final FirebaseFirestore firestore;

    private FirebaseProvider() {
        this.auth = FirebaseAuth.getInstance();
        this.firestore = FirebaseFirestore.getInstance();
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
