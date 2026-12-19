package com.app.dormitory.core;

import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Base64;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONObject;

import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

// Dich vu sinh ma VietQR dong qua API VietQR / SePay fallback (tuong tu CloudinaryUploader)
public final class VietQrGenerator {

    private static final String TAG = "VietQrGenerator";
    private static final String VIETQR_API_URL = "https://api.vietqr.io/v2/generate";
    private static final MediaType JSON_MEDIA_TYPE = MediaType.parse("application/json; charset=utf-8");

    private static final OkHttpClient HTTP_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build();

    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private VietQrGenerator() {
    }

    @NonNull
    public static String buildTransferContent(@Nullable String feeId, @Nullable String studentId) {
        String cleanFee = sanitizeAscii(feeId);
        if (cleanFee.length() > 12) {
            cleanFee = cleanFee.substring(0, 12);
        }
        String cleanStu = sanitizeAscii(studentId);
        if (cleanStu.length() > 16) {
            cleanStu = cleanStu.substring(0, 16);
        }
        String combined = "KTX " + cleanFee + (TextUtils.isEmpty(cleanStu) ? "" : " " + cleanStu);
        return combined.trim().toUpperCase(Locale.ROOT);
    }

    @NonNull
    public static String buildFallbackQrUrl(double amount, @NonNull String transferContent) {
        long roundedAmount = Math.max(0L, Math.round(amount));
        return Uri.parse("https://qr.sepay.vn/img")
                .buildUpon()
                .appendQueryParameter("acc", Constants.VIETQR_ACCOUNT_NO)
                .appendQueryParameter("bank", Constants.VIETQR_BANK_CODE)
                .appendQueryParameter("amount", String.valueOf(roundedAmount))
                .appendQueryParameter("des", transferContent)
                .appendQueryParameter("template", "compact")
                .build()
                .toString();
    }

    public static void fetchVietQrPng(double amount,
                                      @NonNull String transferContent,
                                      @NonNull ResultCallback<byte[]> callback) {
        long roundedAmount = Math.max(0L, Math.round(amount));
        try {
            JSONObject payload = new JSONObject();
            payload.put("accountNo", Constants.VIETQR_ACCOUNT_NO);
            payload.put("accountName", Constants.VIETQR_ACCOUNT_NAME);
            payload.put("acqId", Constants.VIETQR_BANK_ACQ_ID);
            if (roundedAmount > 0) {
                payload.put("amount", roundedAmount);
            }
            payload.put("addInfo", transferContent);
            payload.put("template", "compact2");

            RequestBody body = RequestBody.create(payload.toString(), JSON_MEDIA_TYPE);
            Request request = new Request.Builder()
                    .url(VIETQR_API_URL)
                    .post(body)
                    .build();

            HTTP_CLIENT.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    Log.e(TAG, "VietQR API request failed", e);
                    postError(callback, Constants.ERR_NETWORK);
                }

                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) {
                    try (ResponseBody respBody = response.body()) {
                        String raw = respBody != null ? respBody.string() : "";
                        if (!response.isSuccessful() || TextUtils.isEmpty(raw)) {
                            postError(callback, "HTTP_" + response.code());
                            return;
                        }
                        JSONObject json = new JSONObject(raw);
                        JSONObject data = json.optJSONObject("data");
                        String dataUrl = data != null ? data.optString("qrDataURL", "") : "";
                        int commaIdx = dataUrl.indexOf(',');
                        if (commaIdx < 0) {
                            postError(callback, "INVALID_QR_DATA");
                            return;
                        }
                        byte[] pngBytes = Base64.decode(dataUrl.substring(commaIdx + 1), Base64.DEFAULT);
                        MAIN_HANDLER.post(() -> callback.onSuccess(pngBytes));
                    } catch (Exception ex) {
                        Log.e(TAG, "Failed to parse VietQR response", ex);
                        postError(callback, "PARSE_ERROR");
                    }
                }
            });
        } catch (Exception ex) {
            Log.e(TAG, "Failed to build VietQR payload", ex);
            postError(callback, "BUILD_ERROR");
        }
    }

    @NonNull
    private static String sanitizeAscii(@Nullable String input) {
        if (TextUtils.isEmpty(input)) {
            return "";
        }
        return input.replaceAll("[^A-Za-z0-9]", "");
    }

    private static void postError(@NonNull ResultCallback<byte[]> callback, @NonNull String message) {
        MAIN_HANDLER.post(() -> callback.onError(message));
    }
}
