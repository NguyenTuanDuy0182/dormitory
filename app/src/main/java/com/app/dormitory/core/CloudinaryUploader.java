package com.app.dormitory.core;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class CloudinaryUploader {

    private static final String TAG = "CloudinaryUploader";
    private static final String UPLOAD_URL =
            "https://api.cloudinary.com/v1_1/" + Constants.CLOUDINARY_CLOUD_NAME + "/image/upload";
    private static final MediaType IMAGE_MEDIA_TYPE = MediaType.parse("image/*");

    private static final OkHttpClient HTTP_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build();

    private static final ExecutorService IO_EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private CloudinaryUploader() {
    }

    public static void uploadImage(@NonNull Context context, @NonNull Uri imageUri,
                                   @NonNull ResultCallback<String> callback) {
        Context appContext = context.getApplicationContext();
        IO_EXECUTOR.execute(() -> {
            try {
                byte[] bytes = readBytes(appContext, imageUri);
                String fileName = "img_" + System.currentTimeMillis() + ".jpg";
                uploadImage(bytes, fileName, callback);
            } catch (IOException e) {
                Log.e(TAG, "Failed to read image URI", e);
                postError(callback, "Không thể đọc ảnh đã chọn.");
            }
        });
    }

    public static void uploadImage(@NonNull byte[] imageBytes, @NonNull String fileName,
                                   @NonNull ResultCallback<String> callback) {
        if (imageBytes.length == 0) {
            postError(callback, "Dữ liệu ảnh trống.");
            return;
        }

        RequestBody fileBody = RequestBody.create(imageBytes, IMAGE_MEDIA_TYPE);
        RequestBody requestBody = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("file", fileName, fileBody)
                .addFormDataPart("upload_preset", Constants.CLOUDINARY_UPLOAD_PRESET)
                .build();

        Request request = new Request.Builder()
                .url(UPLOAD_URL)
                .post(requestBody)
                .build();

        HTTP_CLIENT.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                Log.e(TAG, "Cloudinary upload request failed", e);
                postError(callback, "Lỗi mạng khi tải ảnh lên. Vui lòng thử lại.");
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                try (ResponseBody body = response.body()) {
                    String bodyStr = body != null ? body.string() : "";
                    if (!response.isSuccessful()) {
                        Log.e(TAG, "Cloudinary error HTTP " + response.code() + ": " + bodyStr);
                        postError(callback, "Tải ảnh thất bại (HTTP " + response.code() + ").");
                        return;
                    }
                    JSONObject json = new JSONObject(bodyStr);
                    String secureUrl = json.optString("secure_url", "");
                    if (secureUrl.isEmpty()) {
                        postError(callback, "Không nhận được đường dẫn ảnh từ Cloudinary.");
                        return;
                    }
                    postSuccess(callback, secureUrl);
                } catch (Exception e) {
                    Log.e(TAG, "Failed to parse Cloudinary response", e);
                    postError(callback, "Lỗi xử lý phản hồi từ Cloudinary.");
                }
            }
        });
    }

    private static byte[] readBytes(@NonNull Context context, @NonNull Uri uri) throws IOException {
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IOException("Cannot open input stream for URI: " + uri);
            }
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int read;
            while ((read = input.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
            }
            return buffer.toByteArray();
        }
    }

    private static void postSuccess(@NonNull ResultCallback<String> callback, @NonNull String url) {
        MAIN_HANDLER.post(() -> callback.onSuccess(url));
    }

    private static void postError(@NonNull ResultCallback<String> callback, @NonNull String message) {
        MAIN_HANDLER.post(() -> callback.onError(message));
    }
}
