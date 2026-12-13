package com.app.dormitory.feature.ops.auth;

import android.text.TextUtils;
import android.util.Log;
import android.util.Patterns;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.app.dormitory.core.Constants;
import com.app.dormitory.core.FirebaseProvider;
import com.app.dormitory.core.ResultCallback;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.model.UserSession;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Locale;

public class AuthRepository {

    private static final String TAG = "AuthRepository";

    private final FirebaseAuth firebaseAuth;
    private final FirebaseFirestore firestore;

    public AuthRepository() {
        FirebaseProvider provider = FirebaseProvider.getInstance();
        this.firebaseAuth = provider.getAuth();
        this.firestore = provider.getFirestore();
    }

    public boolean hasActiveSession() {
        return firebaseAuth.getCurrentUser() != null && SessionManager.getInstance().hasSession();
    }

    @Nullable
    public UserSession getCurrentSession() {
        return SessionManager.getInstance().getSession();
    }

    // OPS-01: Sign in, fetch users/{uid}, save UserSession
    public void login(@NonNull String email, @NonNull String password,
                      @NonNull ResultCallback<UserSession> cb) {
        String trimmedEmail = email.trim();
        if (TextUtils.isEmpty(trimmedEmail)
                || !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()
                || password.length() < 6) {
            cb.onError(Constants.ERR_INVALID_INPUT);
            return;
        }

        firebaseAuth.signInWithEmailAndPassword(trimmedEmail, password)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        Exception ex = task.getException();
                        Log.e(TAG, "FirebaseAuth sign-in failed", ex);
                        cb.onError(mapAuthErrorCode(ex));
                        return;
                    }

                    FirebaseUser currentUser = firebaseAuth.getCurrentUser();
                    if (currentUser == null) {
                        cb.onError(Constants.ERR_INVALID_CREDENTIALS);
                        return;
                    }

                    String uid = currentUser.getUid();
                    firestore.collection(Constants.COLLECTION_USERS)
                            .document(uid)
                            .get()
                            .addOnSuccessListener(doc -> {
                                if (!doc.exists()) {
                                    firebaseAuth.signOut();
                                    cb.onError(Constants.ERR_PROFILE_NOT_CONFIGURED);
                                    return;
                                }

                                UserSession session;
                                try {
                                    session = doc.toObject(UserSession.class);
                                } catch (RuntimeException ex) {
                                    Log.e(TAG, "Failed to parse users/" + uid, ex);
                                    firebaseAuth.signOut();
                                    cb.onError(Constants.ERR_PROFILE_NOT_CONFIGURED);
                                    return;
                                }
                                if (session == null || TextUtils.isEmpty(session.getRole())) {
                                    firebaseAuth.signOut();
                                    cb.onError(Constants.ERR_PROFILE_NOT_CONFIGURED);
                                    return;
                                }

                                if (TextUtils.isEmpty(session.getUid())) {
                                    session.setUid(uid);
                                }
                                if (TextUtils.isEmpty(session.getEmail())) {
                                    session.setEmail(currentUser.getEmail());
                                }
                                session.setRole(session.getRole().trim().toUpperCase(Locale.ROOT));

                                SessionManager.getInstance().save(session);
                                cb.onSuccess(session);
                            })
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "Failed to load users/" + uid, ex);
                                firebaseAuth.signOut();
                                cb.onError(mapAuthErrorCode(ex));
                            });
                });
    }

    // OPS-02: Clear local session and sign out
    public void logout(@NonNull ResultCallback<Boolean> cb) {
        SessionManager.getInstance().clear();
        firebaseAuth.signOut();
        cb.onSuccess(true);
    }

    public void sendPasswordReset(@NonNull String email, @NonNull ResultCallback<String> cb) {
        String trimmedEmail = email.trim();
        if (TextUtils.isEmpty(trimmedEmail) || !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
            cb.onError(Constants.ERR_INVALID_INPUT);
            return;
        }
        firebaseAuth.sendPasswordResetEmail(trimmedEmail)
                .addOnSuccessListener(unused ->
                        cb.onSuccess("Đã gửi email đặt lại mật khẩu tới " + trimmedEmail))
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "Password reset failed", ex);
                    cb.onError(mapAuthErrorCode(ex));
                });
    }

    @NonNull
    private String mapAuthErrorCode(@Nullable Exception exception) {
        if (exception instanceof FirebaseNetworkException) {
            return Constants.ERR_NETWORK;
        }
        if (exception instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) exception).getErrorCode();
            switch (code) {
                case "ERROR_INVALID_CREDENTIAL":
                case "ERROR_WRONG_PASSWORD":
                case "ERROR_USER_NOT_FOUND":
                case "ERROR_INVALID_EMAIL":
                    return Constants.ERR_INVALID_CREDENTIALS;
                case "ERROR_USER_DISABLED":
                    return Constants.ERR_USER_DISABLED;
                default:
                    return code;
            }
        }
        return exception != null && exception.getLocalizedMessage() != null
                ? exception.getLocalizedMessage()
                : Constants.ERR_INVALID_CREDENTIALS;
    }
}
