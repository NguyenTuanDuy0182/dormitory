package com.app.dormitory.feature.booking.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;

import java.util.Calendar;

/**
 * Shared presentation helper for Member 3 (Shared Facility & Guest Room Booking).
 * Maps domain constants and error codes to localized Vietnamese resources and status styles.
 */
public final class BookingUiHelper {

    public static final String[] FACILITY_TYPE_CODES = {
            Constants.FACILITY_GYM,
            Constants.FACILITY_LAUNDRY,
            Constants.FACILITY_STUDY_HALL,
            Constants.FACILITY_SPORTS
    };

    private BookingUiHelper() {
    }

    @NonNull
    public static String[] getFacilityTypeLabels(@NonNull Context context) {
        String[] labels = new String[FACILITY_TYPE_CODES.length];
        for (int i = 0; i < FACILITY_TYPE_CODES.length; i++) {
            labels[i] = getFacilityTypeLabel(context, FACILITY_TYPE_CODES[i]);
        }
        return labels;
    }

    @NonNull
    public static String getFacilityTypeLabel(@NonNull Context context, @Nullable String typeCode) {
        if (Constants.FACILITY_GYM.equals(typeCode)) {
            return context.getString(R.string.bkg_type_gym);
        }
        if (Constants.FACILITY_LAUNDRY.equals(typeCode)) {
            return context.getString(R.string.bkg_type_laundry);
        }
        if (Constants.FACILITY_STUDY_HALL.equals(typeCode)) {
            return context.getString(R.string.bkg_type_study_hall);
        }
        if (Constants.FACILITY_SPORTS.equals(typeCode)) {
            return context.getString(R.string.bkg_type_sports);
        }
        return TextUtils.isEmpty(typeCode)
                ? context.getString(R.string.bkg_placeholder_dash)
                : typeCode;
    }

    public static void bindFacilityStatusBadge(@NonNull TextView badgeView, @Nullable String status) {
        int bgColorRes;
        int textColorRes;
        int labelRes;
        if (Constants.STATUS_APPROVED.equals(status)) {
            bgColorRes = R.color.status_approved_bg;
            textColorRes = R.color.status_approved_text;
            labelRes = R.string.bkg_status_approved;
        } else if (Constants.STATUS_REJECTED.equals(status)) {
            bgColorRes = R.color.status_rejected_bg;
            textColorRes = R.color.status_rejected_text;
            labelRes = R.string.bkg_status_rejected;
        } else {
            bgColorRes = R.color.status_pending_bg;
            textColorRes = R.color.status_pending_text;
            labelRes = R.string.bkg_status_pending;
        }
        applyBadgeStyle(badgeView, labelRes, bgColorRes, textColorRes);
    }

    public static void bindGuestStatusBadge(@NonNull TextView badgeView, @Nullable String status) {
        int bgColorRes;
        int textColorRes;
        int labelRes;
        if (Constants.STATUS_ALLOCATED.equals(status)) {
            bgColorRes = R.color.status_paid_bg;
            textColorRes = R.color.status_paid_text;
            labelRes = R.string.bkg_status_allocated;
        } else if (Constants.STATUS_APPROVED.equals(status)) {
            bgColorRes = R.color.status_info_bg;
            textColorRes = R.color.status_info_text;
            labelRes = R.string.bkg_status_approved;
        } else if (Constants.STATUS_REJECTED.equals(status)) {
            bgColorRes = R.color.status_rejected_bg;
            textColorRes = R.color.status_rejected_text;
            labelRes = R.string.bkg_status_rejected;
        } else {
            bgColorRes = R.color.status_pending_bg;
            textColorRes = R.color.status_pending_text;
            labelRes = R.string.bkg_status_pending;
        }
        applyBadgeStyle(badgeView, labelRes, bgColorRes, textColorRes);
    }

    private static void applyBadgeStyle(
            @NonNull TextView badgeView,
            int labelRes,
            int bgColorRes,
            int textColorRes
    ) {
        Context ctx = badgeView.getContext();
        badgeView.setText(labelRes);
        badgeView.setTextColor(ContextCompat.getColor(ctx, textColorRes));
        ViewCompat.setBackgroundTintList(
                badgeView,
                ColorStateList.valueOf(ContextCompat.getColor(ctx, bgColorRes))
        );
    }

    @NonNull
    public static String mapErrorMessage(
            @NonNull Context context,
            @Nullable String errorCode,
            boolean isGuestRoomFlow
    ) {
        if (TextUtils.isEmpty(errorCode)) {
            return context.getString(R.string.bkg_err_unknown);
        }
        switch (errorCode) {
            case Constants.ERR_VALIDATION:
                return context.getString(R.string.bkg_err_validation);
            case Constants.ERR_SLOT_CONFLICT:
                return context.getString(R.string.bkg_err_slot_conflict);
            case Constants.ERR_INVALID_DURATION:
                return context.getString(isGuestRoomFlow
                        ? R.string.bkg_err_invalid_duration_guest
                        : R.string.bkg_err_invalid_duration_facility);
            case Constants.ERR_PAST_DATE:
                return context.getString(R.string.bkg_err_past_date);
            case Constants.ERR_ALREADY_REVIEWED:
                return context.getString(R.string.bkg_err_already_reviewed);
            case Constants.ERR_CANNOT_CANCEL_APPROVED:
                return context.getString(R.string.bkg_err_cannot_cancel_approved);
            case Constants.ERR_NOT_FOUND:
                return context.getString(R.string.bkg_err_not_found);
            case Constants.ERR_INVALID_STATE:
                return context.getString(R.string.bkg_err_invalid_state);
            case Constants.ERR_BOOKING_NOT_APPROVED:
                return context.getString(R.string.bkg_err_booking_not_approved);
            case Constants.ERR_GUEST_ROOM_UNAVAILABLE:
                return context.getString(R.string.bkg_err_guest_room_unavailable);
            case Constants.ERR_PERMISSION_DENIED:
                return context.getString(R.string.bkg_err_permission_denied);
            case Constants.ERR_FAILED_PRECONDITION:
                return context.getString(R.string.bkg_err_failed_precondition);
            case Constants.ERR_UNAUTHENTICATED:
                return context.getString(R.string.bkg_err_unauthenticated);
            case Constants.ERR_NETWORK:
                return context.getString(R.string.common_error_network);
            default:
                return errorCode;
        }
    }

    public static long startOfTodayMillis() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }
}
