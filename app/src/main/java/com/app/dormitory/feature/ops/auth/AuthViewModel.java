package com.app.dormitory.feature.ops.auth;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.app.dormitory.core.Resource;
import com.app.dormitory.core.ResultCallback;

public class AuthViewModel extends ViewModel {

    private final AuthRepository authRepository;
    private final MutableLiveData<Resource<String>> authState = new MutableLiveData<>();
    private final MutableLiveData<Resource<String>> resetPasswordState = new MutableLiveData<>();

    public AuthViewModel() {
        this.authRepository = new AuthRepository();
    }

    public boolean isLoggedIn() {
        return authRepository.isLoggedIn();
    }

    @Nullable
    public String getCurrentUserId() {
        return authRepository.getCurrentUserId();
    }

    @Nullable
    public String getCurrentDisplayName() {
        return authRepository.getCurrentDisplayName();
    }

    @Nullable
    public String getCurrentEmail() {
        return authRepository.getCurrentEmail();
    }

    public LiveData<Resource<String>> getAuthState() {
        return authState;
    }

    public LiveData<Resource<String>> getResetPasswordState() {
        return resetPasswordState;
    }

    public void login(@NonNull String email, @NonNull String password) {
        authState.setValue(Resource.loading());
        authRepository.login(email, password, new ResultCallback<String>() {
            @Override
            public void onSuccess(@Nullable String message) {
                authState.setValue(Resource.success(message));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                authState.setValue(Resource.error(errorMessage));
            }
        });
    }

    public void register(@NonNull String fullName, @NonNull String email, @NonNull String password) {
        authState.setValue(Resource.loading());
        authRepository.register(fullName, email, password, new ResultCallback<String>() {
            @Override
            public void onSuccess(@Nullable String message) {
                authState.setValue(Resource.success(message));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                authState.setValue(Resource.error(errorMessage));
            }
        });
    }

    public void sendPasswordReset(@NonNull String email) {
        resetPasswordState.setValue(Resource.loading());
        authRepository.sendPasswordReset(email, new ResultCallback<String>() {
            @Override
            public void onSuccess(@Nullable String message) {
                resetPasswordState.setValue(Resource.success(message));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                resetPasswordState.setValue(Resource.error(errorMessage));
            }
        });
    }

    public void signOut() {
        authRepository.signOut();
    }
}
