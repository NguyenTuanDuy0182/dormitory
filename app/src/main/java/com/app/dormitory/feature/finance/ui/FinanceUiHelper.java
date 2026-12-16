package com.app.dormitory.feature.finance.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.databinding.FinItemInfoRowBinding;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public final class FinanceUiHelper {

    public static final class InfoRow {
        @NonNull
        public final String label;
        @NonNull
        public final String value;

        public InfoRow(@NonNull String label, @NonNull String value) {
            this.label = label;
            this.value = value;
        }
    }

    private static final Locale VI_VN = Locale.forLanguageTag("vi-VN");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter
            .ofPattern("dd/MM/yyyy")
            .withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter
            .ofPattern("dd/MM/yyyy HH:mm")
            .withZone(ZoneId.systemDefault());

    private FinanceUiHelper() {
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
        if (millis <= 0) {
            return "Chưa rõ";
        }
        return DATE_FORMATTER.format(Instant.ofEpochMilli(millis));
    }

    @NonNull
    public static String formatDateTime(long millis) {
        if (millis <= 0) {
            return "Chưa rõ";
        }
        return DATE_TIME_FORMATTER.format(Instant.ofEpochMilli(millis));
    }

    public static void applyFeeStatusBadge(@NonNull Context ctx,
                                           @NonNull TextView badgeView,
                                           @Nullable String status) {
        int bgColor;
        int textColor;
        int labelRes;
        if (Constants.STATUS_PAID.equals(status)) {
            bgColor = R.color.status_paid_bg;
            textColor = R.color.status_paid_text;
            labelRes = R.string.fin_status_paid;
        } else if (Constants.STATUS_PENDING_VERIFY.equals(status)) {
            bgColor = R.color.status_pending_bg;
            textColor = R.color.status_pending_text;
            labelRes = R.string.fin_status_pending_verify;
        } else {
            bgColor = R.color.status_unpaid_bg;
            textColor = R.color.status_unpaid_text;
            labelRes = R.string.fin_status_unpaid;
        }
        applyBadge(ctx, badgeView, ctx.getString(labelRes), bgColor, textColor);
    }

    public static void applyOverdueBadge(@NonNull Context ctx,
                                         @NonNull TextView overdueView,
                                         boolean overdue) {
        if (!overdue) {
            overdueView.setVisibility(View.GONE);
            return;
        }
        overdueView.setVisibility(View.VISIBLE);
        applyBadge(
                ctx,
                overdueView,
                ctx.getString(R.string.fin_badge_overdue),
                R.color.status_unpaid_bg,
                R.color.status_unpaid_text
        );
    }

    public static void applyPenaltyStatusBadge(@NonNull Context ctx,
                                               @NonNull TextView badgeView,
                                               @Nullable String status) {
        int bgColor;
        int textColor;
        int labelRes;
        if (Constants.STATUS_PAID.equals(status)) {
            bgColor = R.color.status_paid_bg;
            textColor = R.color.status_paid_text;
            labelRes = R.string.fin_status_paid;
        } else if (Constants.STATUS_WAIVED.equals(status)) {
            bgColor = R.color.status_closed_bg;
            textColor = R.color.status_closed_text;
            labelRes = R.string.fin_status_waived;
        } else {
            bgColor = R.color.status_unpaid_bg;
            textColor = R.color.status_unpaid_text;
            labelRes = R.string.fin_status_unpaid;
        }
        applyBadge(ctx, badgeView, ctx.getString(labelRes), bgColor, textColor);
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
    public static String formatFeeStatusLabel(@NonNull Context ctx, @Nullable String status) {
        if (Constants.STATUS_PAID.equals(status)) {
            return ctx.getString(R.string.fin_status_paid);
        }
        if (Constants.STATUS_PENDING_VERIFY.equals(status)) {
            return ctx.getString(R.string.fin_status_pending_verify);
        }
        return ctx.getString(R.string.fin_status_unpaid);
    }

    @NonNull
    public static String formatPenaltyStatusLabel(@NonNull Context ctx, @Nullable String status) {
        if (Constants.STATUS_PAID.equals(status)) {
            return ctx.getString(R.string.fin_status_paid);
        }
        if (Constants.STATUS_WAIVED.equals(status)) {
            return ctx.getString(R.string.fin_status_waived);
        }
        return ctx.getString(R.string.fin_status_unpaid);
    }

    public static void renderInfoRows(@NonNull LayoutInflater inflater,
                                      @NonNull ViewGroup container,
                                      @NonNull List<InfoRow> rows) {
        container.removeAllViews();
        for (int i = 0; i < rows.size(); i++) {
            InfoRow row = rows.get(i);
            FinItemInfoRowBinding rowBinding =
                    FinItemInfoRowBinding.inflate(inflater, container, false);
            rowBinding.tvFinRowLabel.setText(row.label);
            rowBinding.tvFinRowValue.setText(row.value);
            rowBinding.finRowDivider.setVisibility(i == rows.size() - 1 ? View.GONE : View.VISIBLE);
            container.addView(rowBinding.getRoot());
        }
    }

    @NonNull
    public static String mapFinanceError(@Nullable String code, @NonNull String fallback) {
        if (Constants.ERR_STUDENT_NOT_FOUND.equals(code)) {
            return "Không tìm thấy sinh viên với mã này.";
        }
        if (Constants.ERR_INVALID_AMOUNT.equals(code)) {
            return "Số tiền phải lớn hơn 0.";
        }
        if (Constants.ERR_FEE_NOT_FOUND.equals(code) || Constants.ERR_NOT_FOUND.equals(code)) {
            return "Không tìm thấy khoản mục này.";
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
            return "Trạng thái chỉ được là Chưa nộp hoặc Miễn phạt.";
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
        return code != null ? code : fallback;
    }

    private static void applyBadge(@NonNull Context ctx,
                                   @NonNull TextView badgeView,
                                   @NonNull String label,
                                   int bgColorRes,
                                   int textColorRes) {
        badgeView.setText(label);
        badgeView.setTextColor(ContextCompat.getColor(ctx, textColorRes));
        ViewCompat.setBackgroundTintList(
                badgeView,
                ColorStateList.valueOf(ContextCompat.getColor(ctx, bgColorRes))
        );
    }
}
