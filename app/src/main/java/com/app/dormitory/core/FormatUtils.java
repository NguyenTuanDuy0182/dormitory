package com.app.dormitory.core;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.util.Pair;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.IdRes;
import androidx.annotation.LayoutRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;

import com.app.dormitory.R;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Tien ich dinh dang tien te, ngay gio, badge trang thai va thong bao loi dung chung toan app
public final class FormatUtils {

    private static final Locale VI_VN = Locale.forLanguageTag("vi-VN");
    private static final Pattern PERIOD_PATTERN =
            Pattern.compile("(?:tháng\\s*)?(\\d{1,2}/\\d{4})", Pattern.CASE_INSENSITIVE);
    private static final Pattern KWH_PATTERN =
            Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*kWh", Pattern.CASE_INSENSITIVE);
    private static final Pattern M3_PATTERN =
            Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*(?:m3|m³)", Pattern.CASE_INSENSITIVE);
    private static final String[] VI_DIGITS = {
            "không", "một", "hai", "ba", "bốn", "năm", "sáu", "bảy", "tám", "chín"
    };
    private static final String[] VI_SCALES = {"", "nghìn", "triệu", "tỷ", "nghìn tỷ"};
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter
            .ofPattern("dd/MM/yyyy")
            .withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter LOCAL_DATE_VN = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter
            .ofPattern("dd/MM/yyyy HH:mm")
            .withZone(ZoneId.systemDefault());

    private FormatUtils() {
    }

    @NonNull
    public static String formatCurrency(double amount) {
        NumberFormat nf = NumberFormat.getNumberInstance(VI_VN);
        nf.setMaximumFractionDigits(0);
        return nf.format(Math.round(amount)) + " đ";
    }

    @NonNull
    public static String formatNumber(double value) {
        NumberFormat nf = NumberFormat.getNumberInstance(VI_VN);
        nf.setMaximumFractionDigits(2);
        nf.setMinimumFractionDigits(0);
        return nf.format(value);
    }

    @NonNull
    public static String inferFeeType(@Nullable String feeType, @Nullable String titleFallback) {
        if (!TextUtils.isEmpty(feeType)) {
            return feeType.trim().toUpperCase(Locale.ROOT);
        }
        String lower = titleFallback != null ? titleFallback.toLowerCase(VI_VN) : "";
        if (lower.contains("điện")) {
            return Constants.FEE_TYPE_ELECTRICITY;
        }
        if (lower.contains("nước")) {
            return Constants.FEE_TYPE_WATER;
        }
        if (lower.contains("phòng")) {
            return Constants.FEE_TYPE_ROOM;
        }
        if (lower.contains("internet") || lower.contains("wifi") || lower.contains("mạng")) {
            return Constants.FEE_TYPE_INTERNET;
        }
        if (lower.contains("dịch vụ") || lower.contains("gửi xe") || lower.contains("vệ sinh")) {
            return Constants.FEE_TYPE_SERVICE;
        }
        return Constants.FEE_TYPE_OTHER;
    }

    @NonNull
    public static String formatFeeTypeLabel(@Nullable String feeType, @Nullable String titleFallback) {
        String resolved = inferFeeType(feeType, titleFallback);
        switch (resolved) {
            case Constants.FEE_TYPE_ELECTRICITY:
                return "Tiền điện";
            case Constants.FEE_TYPE_WATER:
                return "Tiền nước";
            case Constants.FEE_TYPE_ROOM:
                return "Tiền phòng 12 tháng";
            case Constants.FEE_TYPE_SERVICE:
                return "Phí dịch vụ";
            case Constants.FEE_TYPE_INTERNET:
                return "Phí Internet";
            default:
                return "Khoản thu KTX";
        }
    }

    @NonNull
    public static String resolveBillingPeriod(@Nullable String billingPeriod,
                                              @Nullable String title,
                                              @Nullable String description) {
        if (!TextUtils.isEmpty(billingPeriod)) {
            return billingPeriod.trim();
        }
        String source = !TextUtils.isEmpty(title) ? title : description;
        if (!TextUtils.isEmpty(source)) {
            Matcher matcher = PERIOD_PATTERN.matcher(source);
            if (matcher.find()) {
                return matcher.group(1);
            }
        }
        return "";
    }

    @Nullable
    public static Integer computeBillingDays(@Nullable String startDdMmYyyy,
                                             @Nullable String endDdMmYyyy) {
        if (startDdMmYyyy == null || endDdMmYyyy == null) {
            return null;
        }
        try {
            LocalDate start = LocalDate.parse(startDdMmYyyy.trim(), LOCAL_DATE_VN);
            LocalDate end = LocalDate.parse(endDdMmYyyy.trim(), LOCAL_DATE_VN);
            if (end.isBefore(start)) {
                return null;
            }
            return (int) (ChronoUnit.DAYS.between(start, end) + 1);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    @Nullable
    public static Double extractMentionedKwh(@Nullable String text) {
        return extractMeasurement(text, KWH_PATTERN);
    }

    @Nullable
    public static Double extractMentionedWaterM3(@Nullable String text) {
        return extractMeasurement(text, M3_PATTERN);
    }

    @Nullable
    private static Double extractMeasurement(@Nullable String text, @NonNull Pattern pattern) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        Matcher matcher = pattern.matcher(text);
        if (!matcher.find() || matcher.group(1) == null) {
            return null;
        }
        try {
            return Double.parseDouble(matcher.group(1).replace(',', '.'));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    @NonNull
    public static String formatAmountInWords(double amount) {
        long n = Math.round(Math.max(0.0, amount));
        if (n == 0L) {
            return "Không đồng";
        }
        List<Integer> groups = new ArrayList<>();
        long temp = n;
        while (temp > 0) {
            groups.add((int) (temp % 1000L));
            temp /= 1000L;
        }

        StringBuilder sb = new StringBuilder();
        boolean hasHigherGroup = false;
        for (int i = groups.size() - 1; i >= 0; i--) {
            int g = groups.get(i);
            if (g > 0) {
                if (sb.length() > 0) {
                    sb.append(' ');
                }
                sb.append(readThreeDigits(g, hasHigherGroup));
                if (i < VI_SCALES.length && !VI_SCALES[i].isEmpty()) {
                    sb.append(' ').append(VI_SCALES[i]);
                }
                hasHigherGroup = true;
            }
        }
        String result = sb.toString().trim();
        if (result.isEmpty()) {
            return "Không đồng";
        }
        return Character.toUpperCase(result.charAt(0)) + result.substring(1) + " đồng";
    }

    @NonNull
    private static String readThreeDigits(int number, boolean showZeroHundreds) {
        int h = number / 100;
        int t = (number % 100) / 10;
        int u = number % 10;
        StringBuilder part = new StringBuilder();

        if (h > 0 || showZeroHundreds) {
            part.append(VI_DIGITS[h]).append(" trăm");
        }
        if (t == 0) {
            if (u > 0 && (h > 0 || showZeroHundreds)) {
                part.append(" linh");
            }
        } else if (t == 1) {
            if (part.length() > 0) {
                part.append(' ');
            }
            part.append("mười");
        } else {
            if (part.length() > 0) {
                part.append(' ');
            }
            part.append(VI_DIGITS[t]).append(" mươi");
        }

        if (u > 0) {
            if (part.length() > 0) {
                part.append(' ');
            }
            if (u == 1 && t >= 2) {
                part.append("mốt");
            } else if (u == 4 && t >= 2) {
                part.append("tư");
            } else if (u == 5 && t >= 1) {
                part.append("lăm");
            } else {
                part.append(VI_DIGITS[u]);
            }
        }
        return part.toString();
    }

    @NonNull
    public static String formatDate(long millis) {
        return millis > 0 ? DATE_FORMATTER.format(Instant.ofEpochMilli(millis)) : "Chưa rõ";
    }

    @NonNull
    public static String formatDateTime(long millis) {
        return millis > 0 ? DATE_TIME_FORMATTER.format(Instant.ofEpochMilli(millis)) : "Chưa rõ";
    }

    @NonNull
    public static String formatPaymentMethod(@Nullable String method) {
        if (TextUtils.isEmpty(method)) {
            return "—";
        }
        switch (method) {
            case Constants.PAYMENT_BANK_TRANSFER:
                return "Chuyển khoản ngân hàng";
            case Constants.PAYMENT_MOMO:
                return "Ví MoMo";
            case Constants.PAYMENT_CASH:
                return "Tiền mặt";
            default:
                return method;
        }
    }

    @NonNull
    public static String formatStatusLabel(@NonNull Context ctx, @Nullable String status) {
        if (Constants.STATUS_PAID.equals(status)) {
            return ctx.getString(R.string.status_paid);
        }
        if (Constants.STATUS_PENDING_VERIFY.equals(status)) {
            return ctx.getString(R.string.fin_status_pending_verify);
        }
        if (Constants.STATUS_WAIVED.equals(status)) {
            return ctx.getString(R.string.fin_status_waived);
        }
        if (Constants.STATUS_APPROVED.equals(status)) {
            return ctx.getString(R.string.status_approved);
        }
        if (Constants.STATUS_REJECTED.equals(status)) {
            return ctx.getString(R.string.status_rejected);
        }
        if (Constants.STATUS_PENDING.equals(status)) {
            return ctx.getString(R.string.status_pending);
        }
        return ctx.getString(R.string.fin_status_unpaid);
    }

    public static void applyStatusBadge(@NonNull TextView badgeView, @Nullable String status) {
        Context ctx = badgeView.getContext();
        int bgColor;
        int textColor;
        if (Constants.STATUS_PAID.equals(status)
                || Constants.STATUS_APPROVED.equals(status)
                || Constants.STATUS_RESOLVED.equals(status)) {
            bgColor = R.color.status_paid_bg;
            textColor = R.color.status_paid_text;
        } else if (Constants.STATUS_PENDING_VERIFY.equals(status)
                || Constants.STATUS_PENDING.equals(status)) {
            bgColor = R.color.status_pending_bg;
            textColor = R.color.status_pending_text;
        } else if (Constants.STATUS_WAIVED.equals(status)
                || Constants.COMPLAINT_STATUS_CLOSED.equals(status)) {
            bgColor = R.color.status_closed_bg;
            textColor = R.color.status_closed_text;
        } else {
            bgColor = R.color.status_unpaid_bg;
            textColor = R.color.status_unpaid_text;
        }
        applyBadgeStyle(badgeView, formatStatusLabel(ctx, status), bgColor, textColor);
    }

    // Minimalist dot + colored text status indicator without rounded pill container
    public static void applyStatusInline(@NonNull View dotView,
                                         @NonNull TextView labelView,
                                         @Nullable String status) {
        Context ctx = labelView.getContext();
        int colorRes;
        if (Constants.STATUS_PAID.equals(status)
                || Constants.STATUS_APPROVED.equals(status)
                || Constants.STATUS_RESOLVED.equals(status)) {
            colorRes = R.color.status_paid_text;
        } else if (Constants.STATUS_PENDING_VERIFY.equals(status)
                || Constants.STATUS_PENDING.equals(status)) {
            colorRes = R.color.status_pending_text;
        } else if (Constants.STATUS_WAIVED.equals(status)
                || Constants.COMPLAINT_STATUS_CLOSED.equals(status)) {
            colorRes = R.color.status_closed_text;
        } else {
            colorRes = R.color.status_unpaid_text;
        }
        int color = ContextCompat.getColor(ctx, colorRes);
        dotView.setBackgroundTintList(ColorStateList.valueOf(color));
        labelView.setText(formatStatusLabel(ctx, status));
        labelView.setTextColor(color);
    }

    public static void populateInfoRows(@NonNull LayoutInflater inflater,
                                        @NonNull ViewGroup container,
                                        @LayoutRes int rowLayoutRes,
                                        @IdRes int labelViewId,
                                        @IdRes int valueViewId,
                                        @IdRes int dividerViewId,
                                        @NonNull List<Pair<String, String>> rows) {
        container.removeAllViews();
        for (int i = 0; i < rows.size(); i++) {
            Pair<String, String> row = rows.get(i);
            View itemView = inflater.inflate(rowLayoutRes, container, false);
            TextView tvLabel = itemView.findViewById(labelViewId);
            TextView tvValue = itemView.findViewById(valueViewId);
            View divider = itemView.findViewById(dividerViewId);
            if (tvLabel != null) {
                tvLabel.setText(row.first);
            }
            if (tvValue != null) {
                tvValue.setText(row.second);
            }
            if (divider != null) {
                divider.setVisibility(i == rows.size() - 1 ? View.GONE : View.VISIBLE);
            }
            container.addView(itemView);
        }
    }

    public static void copyToClipboard(@NonNull Context ctx,
                                       @NonNull String label,
                                       @NonNull String value,
                                       @NonNull String toastMessage) {
        ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, value));
            Toast.makeText(ctx, toastMessage, Toast.LENGTH_SHORT).show();
        }
    }

    @NonNull
    public static String mapError(@Nullable String code, @NonNull String fallback) {
        if (Constants.ERR_STUDENT_NOT_FOUND.equals(code)) {
            return "Không tìm thấy sinh viên với mã này.";
        }
        if (Constants.ERR_INVALID_AMOUNT.equals(code)) {
            return "Số tiền phải lớn hơn 0.";
        }
        if (Constants.ERR_FEE_NOT_FOUND.equals(code) || Constants.ERR_NOT_FOUND.equals(code)) {
            return "Không tìm thấy dữ liệu được yêu cầu.";
        }
        if (Constants.ERR_ALREADY_PAID.equals(code)) {
            return "Hóa đơn đã được xác nhận thanh toán trước đó.";
        }
        if (Constants.ERR_ROOM_FULL.equals(code)) {
            return "Phòng này đã hết chỗ hoặc không thể xếp ở. Vui lòng chọn phòng khác.";
        }
        if (Constants.ERR_BOOKING_EXPIRED.equals(code)) {
            return "Hết thời gian giữ chỗ 20 phút. Vui lòng đặt phòng lại.";
        }
        if (Constants.ERR_PENDING_ROOM_INVOICE.equals(code)) {
            return "Bạn đã được Ban quản lý xếp phòng và có hóa đơn tiền phòng chờ thanh toán. Vui lòng vào mục Tài chính để thanh toán.";
        }
        if (Constants.ERR_ALREADY_SETTLED.equals(code)) {
            return "Khoản phạt này đã thu hoặc đã được miễn.";
        }
        if (Constants.ERR_CANNOT_EDIT_PAID_PENALTY.equals(code)) {
            return "Không thể sửa khoản phạt đã thu tiền.";
        }
        if (Constants.ERR_INVALID_STATUS.equals(code)) {
            return "Trạng thái không hợp lệ.";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Bạn không có quyền thực hiện thao tác này.";
        }
        if (Constants.ERR_FAILED_PRECONDITION.equals(code)) {
            return "Thiếu Composite Index Firestore cho truy vấn này.";
        }
        if (Constants.ERR_VALIDATION.equals(code)) {
            return "Vui lòng kiểm tra lại thông tin đã nhập.";
        }
        if (Constants.ERR_NETWORK.equals(code)) {
            return "Không có kết nối mạng. Vui lòng thử lại.";
        }
        return code != null ? code : fallback;
    }

    @NonNull
    public static String formatCountdown(long remainingMillis) {
        long totalSeconds = Math.max(0L, (remainingMillis + 999L) / 1000L);
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        return String.format(Locale.US, "%02d:%02d", minutes, seconds);
    }

    private static void applyBadgeStyle(@NonNull TextView view,
                                        @NonNull String label,
                                        int bgColorRes,
                                        int textColorRes) {
        Context ctx = view.getContext();
        view.setText(label);
        view.setTextColor(ContextCompat.getColor(ctx, textColorRes));
        ViewCompat.setBackgroundTintList(
                view,
                ColorStateList.valueOf(ContextCompat.getColor(ctx, bgColorRes))
        );
    }
}
