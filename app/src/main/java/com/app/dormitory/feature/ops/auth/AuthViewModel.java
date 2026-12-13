package com.app.dormitory.feature.ops.auth;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.app.dormitory.core.Resource;
import com.app.dormitory.core.ResultCallback;
import com.app.dormitory.model.UserSession;

public class AuthViewModel extends ViewModel {

    private final AuthRepository authRepository;
    private final MutableLiveData<Resource<UserSession>> loginState = new MutableLiveData<>();
    private final MutableLiveData<Resource<UserSession>> sessionState = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loggedOutEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<String>> resetPasswordState = new MutableLiveData<>();

    public AuthViewModel() {
        this.authRepository = new AuthRepository();
    }

    public boolean hasActiveSession() {
        return authRepository.hasActiveSession();
    }

    @Nullable
    public UserSession getCurrentSession() {
        return authRepository.getCurrentSession();
    }

    public LiveData<Resource<UserSession>> getLoginState() {
        return loginState;
    }

    public LiveData<Resource<UserSession>> getSessionState() {
        return sessionState;
    }

    public LiveData<Boolean> getLoggedOutEvent() {
        return loggedOutEvent;
    }

    public LiveData<Resource<String>> getResetPasswordState() {
        return resetPasswordState;
    }

    public void checkSession() {
        sessionState.setValue(Resource.loading());
        authRepository.getCurrentUserSession(new ResultCallback<UserSession>() {
            @Override
            public void onSuccess(@Nullable UserSession session) {
                sessionState.setValue(Resource.success(session));
            }

            @Override
            public void onError(@NonNull String errorCode) {
                sessionState.setValue(Resource.error(errorCode));
            }
        });
    }

    public void login(@NonNull String email, @NonNull String password) {
        loginState.setValue(Resource.loading());
        authRepository.login(email, password, new ResultCallback<UserSession>() {
            @Override
            public void onSuccess(@Nullable UserSession session) {
                loginState.setValue(Resource.success(session));
            }

            @Override
            public void onError(@NonNull String errorCode) {
                loginState.setValue(Resource.error(errorCode));
            }
        });
    }

    public void logout() {
        authRepository.logout(new ResultCallback<Boolean>() {
            @Override
            public void onSuccess(@Nullable Boolean loggedOut) {
                if (Boolean.TRUE.equals(loggedOut)) {
                    loggedOutEvent.setValue(true);
                }
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                loggedOutEvent.setValue(true);
            }
        });
    }

    public void consumeLoggedOutEvent() {
        loggedOutEvent.setValue(false);
    }

    public void sendPasswordReset(@NonNull String email) {
        resetPasswordState.setValue(Resource.loading());
        authRepository.sendPasswordReset(email, new ResultCallback<String>() {
            @Override
            public void onSuccess(@Nullable String message) {
                resetPasswordState.setValue(Resource.success(message));
            }

            @Override
            public void onError(@NonNull String errorCode) {
                resetPasswordState.setValue(Resource.error(errorCode));
            }
        });
    }
}
