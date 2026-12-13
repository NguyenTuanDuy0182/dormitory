package com.app.dormitory.feature.ops.auth;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.app.dormitory.core.FirebaseProvider;
import com.app.dormitory.core.ResultCallback;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;

public class AuthRepository {

    private static final String TAG = "AuthRepository";

    private final FirebaseAuth firebaseAuth;

    public AuthRepository() {
        this.firebaseAuth = FirebaseProvider.getInstance().getAuth();
    }

    public boolean isLoggedIn() {
        return firebaseAuth.getCurrentUser() != null;
    }

    @Nullable
    public String getCurrentUserId() {
        FirebaseUser user = firebaseAuth.getCurrentUser();
        return user != null ? user.getUid() : null;
    }

    @Nullable
    public String getCurrentDisplayName() {
        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user == null || user.getDisplayName() == null) {
            return null;
        }
        String trimmed = user.getDisplayName().trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    @Nullable
    public String getCurrentEmail() {
        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user == null || user.getEmail() == null) {
            return null;
        }
        String trimmed = user.getEmail().trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public void login(@NonNull String email, @NonNull String password,
                      @NonNull ResultCallback<String> callback) {
        firebaseAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        callback.onSuccess("Đăng nhập thành công");
                    } else {
                        Exception ex = task.getException();
                        Log.e(TAG, "Login failed", ex);
                        callback.onError(mapFirebaseError(ex));
                    }
                });
    }

    public void register(@NonNull String fullName, @NonNull String email, @NonNull String password,
                         @NonNull ResultCallback<String> callback) {
        firebaseAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = firebaseAuth.getCurrentUser();
                        if (user != null) {
                            UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                                    .setDisplayName(fullName)
                                    .build();
                            user.updateProfile(profileUpdates)
                                    .addOnCompleteListener(updateTask -> {
                                        if (!updateTask.isSuccessful()) {
                                            Log.e(TAG, "Profile name update failed", updateTask.getException());
                                        }
                                        callback.onSuccess("Tạo tài khoản thành công");
                                    });
                        } else {
                            callback.onSuccess("Tạo tài khoản thành công");
                        }
                    } else {
                        Exception ex = task.getException();
                        Log.e(TAG, "Register failed", ex);
                        callback.onError(mapFirebaseError(ex));
                    }
                });
    }

    public void sendPasswordReset(@NonNull String email, @NonNull ResultCallback<String> callback) {
        firebaseAuth.sendPasswordResetEmail(email)
                .addOnSuccessListener(unused ->
                        callback.onSuccess("Đã gửi email đặt lại mật khẩu tới " + email))
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "Password reset failed", ex);
                    callback.onError(mapFirebaseError(ex));
                });
    }

    public void signOut() {
        firebaseAuth.signOut();
    }

    @NonNull
    private String mapFirebaseError(@Nullable Exception exception) {
        if (exception instanceof FirebaseNetworkException) {
            return "Không có kết nối mạng. Vui lòng kiểm tra Internet.";
        }
        if (exception instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) exception).getErrorCode();
            switch (code) {
                case "ERROR_INVALID_CREDENTIAL":
                case "ERROR_WRONG_PASSWORD":
                case "ERROR_USER_NOT_FOUND":
                    return "Email hoặc mật khẩu không chính xác.";
                case "ERROR_EMAIL_ALREADY_IN_USE":
                    return "Email này đã được đăng ký tài khoản.";
                case "ERROR_INVALID_EMAIL":
                    return "Địa chỉ email không hợp lệ.";
                case "ERROR_WEAK_PASSWORD":
                    return "Mật khẩu quá yếu (cần ít nhất 6 ký tự).";
                case "ERROR_USER_DISABLED":
                    return "Tài khoản này đã bị vô hiệu hóa.";
                case "ERROR_TOO_MANY_REQUESTS":
                    return "Thử quá nhiều lần. Vui lòng đợi một lát rồi thử lại.";
                case "ERROR_OPERATION_NOT_ALLOWED":
                    return "Chưa bật phương thức Email/Password trên Firebase Console.";
                default:
                    return exception.getLocalizedMessage() != null
                            ? exception.getLocalizedMessage()
                            : "Xác thực thất bại (" + code + ").";
            }
        }
        return exception != null && exception.getLocalizedMessage() != null
                ? exception.getLocalizedMessage()
                : "Đã xảy ra lỗi xác thực. Vui lòng thử lại.";
    }
}
