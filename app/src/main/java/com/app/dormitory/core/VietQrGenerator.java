package com.app.dormitory.core;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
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
import java.util.Random;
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
    private static final int MOCK_QR_MODULES = 25;
    private static final int MOCK_QR_QUIET_ZONE = 2;
    private static final String VIETQR_API_URL = "https://api.vietqr.io/v2/generate";
    private static final MediaType JSON_MEDIA_TYPE = MediaType.parse("application/json; charset=utf-8");

    private static final OkHttpClient HTTP_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build();

    private static volatile Handler mainHandler;

    private VietQrGenerator() {
    }

    @NonNull
    private static Handler getMainHandler() {
        if (mainHandler == null) {
            synchronized (VietQrGenerator.class) {
                if (mainHandler == null) {
                    mainHandler = new Handler(Looper.getMainLooper());
                }
            }
        }
        return mainHandler;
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
    public static boolean[][] buildMockQrMatrix(@NonNull String content) {
        int n = MOCK_QR_MODULES;
        boolean[][] modules = new boolean[n][n];
        boolean[][] reserved = new boolean[n][n];

        placeFinderPattern(modules, reserved, 0, 0);
        placeFinderPattern(modules, reserved, 0, n - 7);
        placeFinderPattern(modules, reserved, n - 7, 0);
        placeAlignmentPattern(modules, reserved, n - 9, n - 9);

        for (int i = 8; i < n - 8; i++) {
            boolean bit = (i % 2 == 0);
            modules[6][i] = bit;
            modules[i][6] = bit;
            reserved[6][i] = true;
            reserved[i][6] = true;
        }
        modules[n - 8][8] = true;
        reserved[n - 8][8] = true;

        long seed = 1125899906842597L;
        for (int i = 0; i < content.length(); i++) {
            seed = seed * 31L + content.charAt(i);
        }
        Random random = new Random(seed);
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                if (!reserved[r][c]) {
                    modules[r][c] = random.nextBoolean();
                }
            }
        }
        return modules;
    }

    @NonNull
    public static Bitmap createMockQrBitmap(@NonNull String content, int sizePx) {
        int targetSize = Math.max(200, sizePx);
        boolean[][] matrix = buildMockQrMatrix(content);
        int modules = matrix.length;
        int totalGrid = modules + MOCK_QR_QUIET_ZONE * 2;
        float cellSize = targetSize / (float) totalGrid;

        Bitmap bitmap = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(Color.WHITE);

        Paint paint = new Paint();
        paint.setColor(Color.BLACK);
        paint.setStyle(Paint.Style.FILL);
        paint.setAntiAlias(false);

        for (int r = 0; r < modules; r++) {
            for (int c = 0; c < modules; c++) {
                if (matrix[r][c]) {
                    float left = (c + MOCK_QR_QUIET_ZONE) * cellSize;
                    float top = (r + MOCK_QR_QUIET_ZONE) * cellSize;
                    canvas.drawRect(left, top, left + cellSize, top + cellSize, paint);
                }
            }
        }
        return bitmap;
    }

    private static void placeFinderPattern(@NonNull boolean[][] modules,
                                           @NonNull boolean[][] reserved,
                                           int startRow,
                                           int startCol) {
        int n = modules.length;
        for (int dr = -1; dr <= 7; dr++) {
            for (int dc = -1; dc <= 7; dc++) {
                int r = startRow + dr;
                int c = startCol + dc;
                if (r < 0 || r >= n || c < 0 || c >= n) {
                    continue;
                }
                reserved[r][c] = true;
                if (dr == -1 || dr == 7 || dc == -1 || dc == 7) {
                    modules[r][c] = false;
                } else {
                    boolean border = dr == 0 || dr == 6 || dc == 0 || dc == 6;
                    boolean center = dr >= 2 && dr <= 4 && dc >= 2 && dc <= 4;
                    modules[r][c] = border || center;
                }
            }
        }
    }

    private static void placeAlignmentPattern(@NonNull boolean[][] modules,
                                              @NonNull boolean[][] reserved,
                                              int centerRow,
                                              int centerCol) {
        for (int dr = -2; dr <= 2; dr++) {
            for (int dc = -2; dc <= 2; dc++) {
                int r = centerRow + dr;
                int c = centerCol + dc;
                reserved[r][c] = true;
                boolean border = Math.abs(dr) == 2 || Math.abs(dc) == 2;
                boolean center = dr == 0 && dc == 0;
                modules[r][c] = border || center;
            }
        }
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
                        getMainHandler().post(() -> callback.onSuccess(pngBytes));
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
        getMainHandler().post(() -> callback.onError(message));
    }
}
