package com.app.dormitory.core;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public interface ResultCallback<T> {
    void onSuccess(@Nullable T data);

    void onError(@NonNull String errorMessage);
}
