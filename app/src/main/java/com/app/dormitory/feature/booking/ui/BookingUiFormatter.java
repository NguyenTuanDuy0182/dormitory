package com.app.dormitory.feature.booking.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/**
 * Shared formatting and status-styling utilities across booking adapters and detail screens.
 */
public final class BookingUiFormatter {

    private BookingUiFormatter() {
    }

    @NonNull
    public static String formatFacilityType(@NonNull Context ctx, @Nullable String type) {
        if (Constants.FACILITY_GYM.equals(type)) {
            return ctx.getString(R.string.bkg_type_gym);
        }
        if (Constants.FACILITY_LAUNDRY.equals(type)) {
            return ctx.getString(R.string.bkg_type_laundry);
        }
        if (Constants.FACILITY_STUDY_HALL.equals(type)) {
            return ctx.getString(R.string.bkg_type_study_hall);
        }
        if (Constants.FACILITY_SPORTS.equals(type)) {
            return ctx.getString(R.string.bkg_type_sports);
        }
        return type != null && !type.trim().isEmpty() ? type : "—";
    }

    @NonNull
    public static String formatFacilityGuide(@NonNull Context ctx, @Nullable String type) {
        if (Constants.FACILITY_GYM.equals(type)) {
            return ctx.getString(R.string.bkg_note_gym);
        }
        if (Constants.FACILITY_LAUNDRY.equals(type)) {
            return ctx.getString(R.string.bkg_note_laundry);
        }
        if (Constants.FACILITY_STUDY_HALL.equals(type)) {
            return ctx.getString(R.string.bkg_note_study_hall);
        }
        if (Constants.FACILITY_SPORTS.equals(type)) {
            return ctx.getString(R.string.bkg_note_sports);
        }
        return "—";
    }

    @NonNull
    public static String formatTimeRange(@Nullable String startTime, int durationMinutes) {
        if (startTime == null || startTime.trim().isEmpty()) {
            return durationMinutes > 0 ? durationMinutes + " phút" : "—";
        }
        String cleanTime = startTime.trim();
        if (durationMinutes <= 0) {
            return cleanTime;
        }
        try {
            LocalTime start = LocalTime.parse(cleanTime);
            LocalTime end = start.plusMinutes(durationMinutes);
            return String.format(Locale.ROOT, "%s - %02d:%02d",
                    cleanTime, end.getHour(), end.getMinute());
        } catch (DateTimeParseException ex) {
            return cleanTime;
        }
    }

    @NonNull
    public static String formatCheckoutDate(@Nullable String checkinDate, int durationDays) {
        if (checkinDate == null || checkinDate.trim().isEmpty() || durationDays <= 0) {
            return "—";
        }
        try {
            return LocalDate.parse(checkinDate.trim()).plusDays(durationDays).toString();
        } catch (DateTimeParseException ex) {
            return "—";
        }
    }

    @NonNull
    public static String formatPersonDisplay(@Nullable String name, @Nullable String id) {
        boolean hasName = name != null && !name.trim().isEmpty();
        boolean hasId = id != null && !id.trim().isEmpty();
        if (hasName && hasId) {
            return name.trim() + " • " + id.trim();
        }
        if (hasName) {
            return name.trim();
        }
        if (hasId) {
            return id.trim();
        }
        return "—";
    }

    // Minimalist dot + colored text status indicator matching Finance's FormatUtils.applyStatusInline
    public static void applyFacilityStatusInline(@NonNull View dotView,
                                                 @NonNull TextView labelView,
                                                 @Nullable String status) {
        int textColorRes;
        int labelRes;
        if (Constants.STATUS_APPROVED.equals(status)) {
            textColorRes = R.color.status_approved_text;
            labelRes = R.string.bkg_status_approved;
        } else if (Constants.STATUS_REJECTED.equals(status)) {
            textColorRes = R.color.status_rejected_text;
            labelRes = R.string.bkg_status_rejected;
        } else {
            textColorRes = R.color.status_pending_text;
            labelRes = R.string.bkg_status_pending;
        }
        applyInline(dotView, labelView, labelRes, textColorRes);
    }

    public static void applyGuestStatusInline(@NonNull View dotView,
                                              @NonNull TextView labelView,
                                              @Nullable String status) {
        int textColorRes;
        int labelRes;
        if (Constants.STATUS_ALLOCATED.equals(status)) {
            textColorRes = R.color.status_paid_text;
            labelRes = R.string.bkg_status_allocated;
        } else if (Constants.STATUS_APPROVED.equals(status)) {
            textColorRes = R.color.status_info_text;
            labelRes = R.string.bkg_status_approved;
        } else if (Constants.STATUS_REJECTED.equals(status)) {
            textColorRes = R.color.status_rejected_text;
            labelRes = R.string.bkg_status_rejected;
        } else {
            textColorRes = R.color.status_pending_text;
            labelRes = R.string.bkg_status_pending;
        }
        applyInline(dotView, labelView, labelRes, textColorRes);
    }

    public static void applyFacilityStatusBadge(@NonNull TextView badge, @Nullable String status) {
        int bgColor;
        int textColor;
        int labelRes;
        if (Constants.STATUS_APPROVED.equals(status)) {
            bgColor = R.color.status_approved_bg;
            textColor = R.color.status_approved_text;
            labelRes = R.string.bkg_status_approved;
        } else if (Constants.STATUS_REJECTED.equals(status)) {
            bgColor = R.color.status_rejected_bg;
            textColor = R.color.status_rejected_text;
            labelRes = R.string.bkg_status_rejected;
        } else {
            bgColor = R.color.status_pending_bg;
            textColor = R.color.status_pending_text;
            labelRes = R.string.bkg_status_pending;
        }
        applyBadge(badge, labelRes, bgColor, textColor);
    }

    public static void applyGuestStatusBadge(@NonNull TextView badge, @Nullable String status) {
        int bgColor;
        int textColor;
        int labelRes;
        if (Constants.STATUS_ALLOCATED.equals(status)) {
            bgColor = R.color.status_paid_bg;
            textColor = R.color.status_paid_text;
            labelRes = R.string.bkg_status_allocated;
        } else if (Constants.STATUS_APPROVED.equals(status)) {
            bgColor = R.color.status_info_bg;
            textColor = R.color.status_info_text;
            labelRes = R.string.bkg_status_approved;
        } else if (Constants.STATUS_REJECTED.equals(status)) {
            bgColor = R.color.status_rejected_bg;
            textColor = R.color.status_rejected_text;
            labelRes = R.string.bkg_status_rejected;
        } else {
            bgColor = R.color.status_pending_bg;
            textColor = R.color.status_pending_text;
            labelRes = R.string.bkg_status_pending;
        }
        applyBadge(badge, labelRes, bgColor, textColor);
    }

    private static void applyInline(@NonNull View dotView,
                                    @NonNull TextView labelView,
                                    int labelRes,
                                    int textColorRes) {
        Context ctx = labelView.getContext();
        int color = ContextCompat.getColor(ctx, textColorRes);
        dotView.setBackgroundTintList(ColorStateList.valueOf(color));
        labelView.setText(labelRes);
        labelView.setTextColor(color);
    }

    private static void applyBadge(@NonNull TextView badge, int labelRes, int bgColorRes, int textColorRes) {
        Context ctx = badge.getContext();
        badge.setText(labelRes);
        badge.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, bgColorRes)));
        badge.setTextColor(ContextCompat.getColor(ctx, textColorRes));
    }
}
