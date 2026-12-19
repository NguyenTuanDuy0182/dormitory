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
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

// Tien ich dinh dang tien te, ngay gio, badge trang thai va thong bao loi dung chung toan app
public final class FormatUtils {

    private static final Locale VI_VN = Locale.forLanguageTag("vi-VN");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter
            .ofPattern("dd/MM/yyyy")
            .withZone(ZoneId.systemDefault());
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
    public static String formatCompactCurrency(double amount) {
        if (amount >= 1_000_000) {
            double millions = amount / 1_000_000.0;
            return String.format(VI_VN, millions % 1.0 == 0 ? "%.0fM" : "%.1fM", millions);
        }
        return formatCurrency(amount);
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

    public static void applyOverdueBadge(@NonNull TextView overdueView, boolean overdue) {
        if (!overdue) {
            overdueView.setVisibility(View.GONE);
            return;
        }
        overdueView.setVisibility(View.VISIBLE);
        applyBadgeStyle(
                overdueView,
                overdueView.getContext().getString(R.string.fin_badge_overdue),
                R.color.status_unpaid_bg,
                R.color.status_unpaid_text
        );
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
