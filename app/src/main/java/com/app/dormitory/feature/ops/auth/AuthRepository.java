package com.app.dormitory.feature.ops.auth;

import android.text.TextUtils;
import android.util.Log;
import android.util.Patterns;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.app.dormitory.core.AcademicCohortUtils;
import com.app.dormitory.core.CloudinaryUploader;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.FirebaseProvider;
import com.app.dormitory.core.ResultCallback;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.model.UserSession;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.WriteBatch;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class AuthRepository {

    private static final String TAG = "AuthRepository";
    private static final String CCCD_REGEX = "^\\d{12}$";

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

    // OPS-01: Login via 12-digit CCCD (via cccd_lookup) or Email (for staff), then
    // fetch users/{uid}
    public void login(@NonNull String identifier, @NonNull String password,
            @NonNull ResultCallback<UserSession> cb) {
        String trimmed = identifier.trim();
        if (TextUtils.isEmpty(trimmed) || TextUtils.isEmpty(password)) {
            cb.onError(Constants.ERR_INVALID_INPUT);
            return;
        }
        // Do not reveal password-length policy on login failure
        if (password.length() < 6) {
            cb.onError(Constants.ERR_INVALID_CREDENTIALS);
            return;
        }

        if (trimmed.contains("@")) {
            if (!Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()) {
                cb.onError(Constants.ERR_INVALID_CREDENTIALS);
                return;
            }
            signInWithEmail(trimmed, password, cb);
            return;
        }

        if (!trimmed.matches(CCCD_REGEX)) {
            cb.onError(Constants.ERR_INVALID_CREDENTIALS);
            return;
        }

        firestore.collection(Constants.COLLECTION_CCCD_LOOKUP)
                .document(trimmed)
                .get()
                .addOnSuccessListener(lookupDoc -> {
                    if (!lookupDoc.exists()) {
                        cb.onError(Constants.ERR_INVALID_CREDENTIALS);
                        return;
                    }
                    String email = lookupDoc.getString("email");
                    if (TextUtils.isEmpty(email)) {
                        cb.onError(Constants.ERR_INVALID_CREDENTIALS);
                        return;
                    }
                    signInWithEmail(email.trim(), password, cb);
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "Failed to lookup CCCD", ex);
                    cb.onError(mapAuthErrorCode(ex));
                });
    }

    // Register student with CCCD + Email -> create Email auth account + batch write
    // users, cccd_lookup, students
    public void register(@NonNull RegisterRequest req, @NonNull ResultCallback<UserSession> cb) {
        if (!req.cccd.matches(CCCD_REGEX)
                || TextUtils.isEmpty(req.name)
                || TextUtils.isEmpty(req.email)
                || !Patterns.EMAIL_ADDRESS.matcher(req.email).matches()
                || req.password.length() < 6) {
            cb.onError(Constants.ERR_INVALID_INPUT);
            return;
        }

        firestore.collection(Constants.COLLECTION_CCCD_LOOKUP)
                .document(req.cccd)
                .get()
                .addOnSuccessListener(lookupDoc -> {
                    if (lookupDoc.exists()) {
                        cb.onError(Constants.ERR_CCCD_ALREADY_IN_USE);
                        return;
                    }
                    uploadRegistrationPhotos(req, cb);
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "Failed to check CCCD uniqueness", ex);
                    cb.onError(mapAuthErrorCode(ex));
                });
    }

    // Upload CCCD front, CCCD back, and 3x4 portrait before creating Auth user
    private void uploadRegistrationPhotos(@NonNull RegisterRequest req,
            @NonNull ResultCallback<UserSession> cb) {
        uploadOptionalPhoto(req.cccdFrontBytes, "cccd_" + req.cccd + "_front.jpg", new ResultCallback<String>() {
            @Override
            public void onSuccess(@Nullable String frontUrl) {
                uploadOptionalPhoto(req.cccdBackBytes, "cccd_" + req.cccd + "_back.jpg", new ResultCallback<String>() {
                    @Override
                    public void onSuccess(@Nullable String backUrl) {
                        uploadOptionalPhoto(req.avatarBytes, "avatar_" + req.cccd + "_3x4.jpg", new ResultCallback<String>() {
                            @Override
                            public void onSuccess(@Nullable String avatarUrl) {
                                createFirebaseAuthAndProfile(req, frontUrl, backUrl, avatarUrl, cb);
                            }

                            @Override
                            public void onError(@NonNull String errorMessage) {
                                cb.onError(errorMessage);
                            }
                        });
                    }

                    @Override
                    public void onError(@NonNull String errorMessage) {
                        cb.onError(errorMessage);
                    }
                });
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                cb.onError(errorMessage);
            }
        });
    }

    private void uploadOptionalPhoto(@Nullable byte[] bytes, @NonNull String fileName,
            @NonNull ResultCallback<String> cb) {
        if (bytes == null || bytes.length == 0) {
            cb.onSuccess("");
            return;
        }
        CloudinaryUploader.uploadImage(bytes, fileName, cb);
    }

    private void createFirebaseAuthAndProfile(@NonNull RegisterRequest req,
            @Nullable String cccdFrontUrl, @Nullable String cccdBackUrl, @Nullable String avatarUrl,
            @NonNull ResultCallback<UserSession> cb) {
        firebaseAuth.createUserWithEmailAndPassword(req.email, req.password)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        Exception ex = task.getException();
                        Log.e(TAG, "FirebaseAuth register failed", ex);
                        cb.onError(mapAuthErrorCode(ex));
                        return;
                    }

                    FirebaseUser currentUser = firebaseAuth.getCurrentUser();
                    if (currentUser == null) {
                        cb.onError(Constants.ERR_INVALID_CREDENTIALS);
                        return;
                    }

                    String safeFrontUrl = cccdFrontUrl != null ? cccdFrontUrl : "";
                    String safeBackUrl = cccdBackUrl != null ? cccdBackUrl : "";
                    String safeAvatarUrl = avatarUrl != null ? avatarUrl : "";

                    String uid = currentUser.getUid();
                    UserSession session = new UserSession(
                            uid, req.cccd, req.email, Constants.ROLE_STUDENT,
                            req.profileId, req.name, false);
                    session.setDob(req.dob);
                    session.setGender(req.gender);
                    session.setSchool(req.school);
                    session.setMajor(req.major);
                    session.setAcademicYear(req.academicYear);
                    session.setPhone(req.phone);
                    session.setAddress(req.address);
                    session.setAvatarUrl(safeAvatarUrl);
                    session.setCccdFrontUrl(safeFrontUrl);
                    session.setCccdBackUrl(safeBackUrl);

                    Map<String, Object> lookupData = new HashMap<>();
                    lookupData.put("email", req.email);
                    lookupData.put("uid", uid);

                    AcademicCohortUtils.CohortInfo cohort = AcademicCohortUtils.parseRange(req.academicYear);
                    if (cohort == null) {
                        cohort = AcademicCohortUtils.fromStudyYear(1);
                    }

                    Map<String, Object> studentData = new HashMap<>();
                    studentData.put("uid", uid);
                    studentData.put("studentId", req.profileId);
                    studentData.put("cccd", req.cccd);
                    studentData.put("name", req.name);
                    studentData.put("dob", req.dob);
                    studentData.put("gender", req.gender);
                    studentData.put("school", req.school);
                    studentData.put("program", req.major);
                    studentData.put("year", cohort.studyYear);
                    studentData.put("entryYear", cohort.entryYear);
                    studentData.put("graduationYear", cohort.graduationYear);
                    studentData.put("academicYear", cohort.academicYear);
                    studentData.put("contact", req.phone);
                    studentData.put("address", req.address);
                    studentData.put("email", req.email);
                    studentData.put("roomId", "");
                    studentData.put("avatarUrl", safeAvatarUrl);
                    studentData.put("cccdFrontUrl", safeFrontUrl);
                    studentData.put("cccdBackUrl", safeBackUrl);

                    WriteBatch batch = firestore.batch();
                    batch.set(firestore.collection(Constants.COLLECTION_USERS).document(uid), session);
                    batch.set(firestore.collection(Constants.COLLECTION_CCCD_LOOKUP).document(req.cccd), lookupData);
                    batch.set(firestore.collection(Constants.COLLECTION_STUDENTS).document(uid), studentData);

                    batch.commit()
                            .addOnSuccessListener(unused -> {
                                SessionManager.getInstance().save(session);
                                cb.onSuccess(session);
                            })
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "Failed to persist registered user profile", ex);
                                // Roll back Auth user to avoid orphaned Auth account
                                currentUser.delete().addOnCompleteListener(del -> firebaseAuth.signOut());
                                cb.onError(mapAuthErrorCode(ex));
                            });
                });
    }

    private void signInWithEmail(@NonNull String email, @NonNull String password,
            @NonNull ResultCallback<UserSession> cb) {
        firebaseAuth.signInWithEmailAndPassword(email, password)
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
                                UserSession session = parseUserSession(doc, currentUser);
                                if (session == null) {
                                    firebaseAuth.signOut();
                                    cb.onError(Constants.ERR_PROFILE_NOT_CONFIGURED);
                                    return;
                                }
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

    // OPS-03: Refresh current user session from Firestore without offline cache fallback
    public void getCurrentUserSession(@NonNull ResultCallback<UserSession> cb) {
        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            SessionManager.getInstance().clear();
            cb.onError(Constants.ERR_UNAUTHENTICATED);
            return;
        }

        String uid = currentUser.getUid();
        firestore.collection(Constants.COLLECTION_USERS)
                .document(uid)
                .get()
                .addOnSuccessListener(doc -> {
                    UserSession session = parseUserSession(doc, currentUser);
                    if (session == null) {
                        SessionManager.getInstance().clear();
                        firebaseAuth.signOut();
                        cb.onError(Constants.ERR_UNAUTHENTICATED);
                        return;
                    }
                    SessionManager.getInstance().save(session);
                    cb.onSuccess(session);
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "Failed to refresh users/" + uid, ex);
                    cb.onError(mapAuthErrorCode(ex));
                });
    }

    // Password reset accepting either 12-digit CCCD or Email
    public void sendPasswordReset(@NonNull String identifier, @NonNull ResultCallback<String> cb) {
        String trimmed = identifier.trim();
        if (trimmed.contains("@")) {
            if (!Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()) {
                cb.onError(Constants.ERR_INVALID_INPUT);
                return;
            }
            sendResetToEmail(trimmed, cb);
            return;
        }

        if (!trimmed.matches(CCCD_REGEX)) {
            cb.onError(Constants.ERR_INVALID_INPUT);
            return;
        }

        firestore.collection(Constants.COLLECTION_CCCD_LOOKUP)
                .document(trimmed)
                .get()
                .addOnSuccessListener(lookupDoc -> {
                    String email = lookupDoc.exists() ? lookupDoc.getString("email") : null;
                    if (TextUtils.isEmpty(email)) {
                        cb.onError(Constants.ERR_INVALID_CREDENTIALS);
                        return;
                    }
                    sendResetToEmail(email.trim(), cb);
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "Failed to lookup CCCD for password reset", ex);
                    cb.onError(mapAuthErrorCode(ex));
                });
    }

    private void sendResetToEmail(@NonNull String email, @NonNull ResultCallback<String> cb) {
        firebaseAuth.sendPasswordResetEmail(email)
                .addOnSuccessListener(unused -> cb.onSuccess("Đã gửi email đặt lại mật khẩu tới " + email))
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "Password reset failed", ex);
                    cb.onError(mapAuthErrorCode(ex));
                });
    }

    @Nullable
    private UserSession parseUserSession(@NonNull DocumentSnapshot doc, @NonNull FirebaseUser user) {
        if (!doc.exists()) {
            return null;
        }
        UserSession session;
        try {
            session = doc.toObject(UserSession.class);
        } catch (RuntimeException ex) {
            Log.e(TAG, "Failed to parse users/" + user.getUid(), ex);
            return null;
        }
        if (session == null || TextUtils.isEmpty(session.getRole())) {
            return null;
        }
        if (TextUtils.isEmpty(session.getUid())) {
            session.setUid(user.getUid());
        }
        if (TextUtils.isEmpty(session.getEmail())) {
            session.setEmail(user.getEmail());
        }
        session.setRole(session.getRole().trim().toUpperCase(Locale.ROOT));
        return session;
    }

    private boolean isNetworkError(@Nullable Exception exception) {
        if (exception instanceof FirebaseNetworkException) {
            return true;
        }
        if (exception instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) exception).getCode();
            return code == FirebaseFirestoreException.Code.UNAVAILABLE
                    || code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED;
        }
        return false;
    }

    @NonNull
    private String mapAuthErrorCode(@Nullable Exception exception) {
        if (isNetworkError(exception)) {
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
                case "ERROR_EMAIL_ALREADY_IN_USE":
                    return Constants.ERR_EMAIL_ALREADY_IN_USE;
                case "ERROR_WEAK_PASSWORD":
                    return Constants.ERR_WEAK_PASSWORD;
                default:
                    return code;
            }
        }
        return exception != null && exception.getLocalizedMessage() != null
                ? exception.getLocalizedMessage()
                : Constants.ERR_INVALID_CREDENTIALS;
    }
}
