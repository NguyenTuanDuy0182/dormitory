package com.app.dormitory.feature.finance.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class FinanceFormatHelper {

    private static final Locale VI_VN = Locale.forLanguageTag("vi-VN");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter
            .ofPattern("dd/MM/yyyy")
            .withZone(ZoneId.systemDefault());

    private FinanceFormatHelper() {
    }

    @NonNull
    public static String formatCurrency(double amount) {
        NumberFormat nf = NumberFormat.getNumberInstance(VI_VN);
        nf.setMaximumFractionDigits(0);
        return nf.format(amount) + " đ";
    }

    @NonNull
    public static String formatDate(long millis) {
        if (millis <= 0) {
            return "";
        }
        return DATE_FORMATTER.format(Instant.ofEpochMilli(millis));
    }

    public static void applyFeeStatusBadge(@NonNull Context ctx,
                                           @NonNull TextView badgeView,
                                           @Nullable String status,
                                           boolean overdue) {
        int bgRes;
        int textRes;
        String label;
        if (Constants.STATUS_PAID.equals(status)) {
            bgRes = R.color.status_paid_bg;
            textRes = R.color.status_paid_text;
            label = ctx.getString(R.string.fin_status_paid);
        } else if (Constants.STATUS_PENDING_VERIFY.equals(status)) {
            bgRes = R.color.status_pending_bg;
            textRes = R.color.status_pending_text;
            label = ctx.getString(R.string.fin_status_pending_verify);
        } else if (overdue) {
            bgRes = R.color.status_unpaid_bg;
            textRes = R.color.status_unpaid_text;
            label = ctx.getString(R.string.fin_status_overdue);
        } else {
            bgRes = R.color.status_unpaid_bg;
            textRes = R.color.status_unpaid_text;
            label = ctx.getString(R.string.fin_status_unpaid);
        }
        applyBadge(ctx, badgeView, label, bgRes, textRes);
    }

    public static void applyPenaltyStatusBadge(@NonNull Context ctx,
                                               @NonNull TextView badgeView,
                                               @Nullable String status) {
        int bgRes;
        int textRes;
        String label;
        if (Constants.STATUS_PAID.equals(status)) {
            bgRes = R.color.status_paid_bg;
            textRes = R.color.status_paid_text;
            label = ctx.getString(R.string.fin_status_paid);
        } else if (Constants.STATUS_WAIVED.equals(status)) {
            bgRes = R.color.status_closed_bg;
            textRes = R.color.status_closed_text;
            label = ctx.getString(R.string.fin_status_waived);
        } else {
            bgRes = R.color.status_unpaid_bg;
            textRes = R.color.status_unpaid_text;
            label = ctx.getString(R.string.fin_status_unpaid);
        }
        applyBadge(ctx, badgeView, label, bgRes, textRes);
    }

    @NonNull
    public static String mapFinanceError(@Nullable String code, @NonNull String fallback) {
        if (Constants.ERR_STUDENT_NOT_FOUND.equals(code)) {
            return "Không tìm thấy sinh viên với MSSV hoặc UID này.";
        }
        if (Constants.ERR_INVALID_AMOUNT.equals(code)) {
            return "Số tiền không hợp lệ.";
        }
        if (Constants.ERR_FEE_NOT_FOUND.equals(code) || Constants.ERR_NOT_FOUND.equals(code)) {
            return "Không tìm thấy dữ liệu khoản mục.";
        }
        if (Constants.ERR_ALREADY_PAID.equals(code) || Constants.ERR_ALREADY_SETTLED.equals(code)) {
            return "Khoản mục này đã được thanh toán hoặc xử lý trước đó.";
        }
        if (Constants.ERR_CANNOT_EDIT_PAID_PENALTY.equals(code)) {
            return "Không thể chỉnh sửa khoản phạt đã thu tiền.";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Bạn không có quyền thực hiện thao tác này.";
        }
        if (Constants.ERR_FAILED_PRECONDITION.equals(code)) {
            return "Thiếu chỉ mục Firestore cho truy vấn này.";
        }
        if (Constants.ERR_VALIDATION.equals(code)) {
            return "Vui lòng kiểm tra lại thông tin đã nhập.";
        }
        return code != null ? code : fallback;
    }

    private static void applyBadge(@NonNull Context ctx,
                                   @NonNull TextView badgeView,
                                   @NonNull String label,
                                   int bgRes,
                                   int textRes) {
        badgeView.setText(label);
        badgeView.setTextColor(ContextCompat.getColor(ctx, textRes));
        ViewCompat.setBackgroundTintList(
                badgeView,
                ColorStateList.valueOf(ContextCompat.getColor(ctx, bgRes))
        );
    }
}
