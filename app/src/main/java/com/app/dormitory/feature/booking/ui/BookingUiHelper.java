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
import com.app.dormitory.feature.booking.data.BookingConstants;

/**
 * Presentation helper mapping Booking domain constants and error codes to localized UI text and colors.
 */
public final class BookingUiHelper {

    private BookingUiHelper() {
    }

    @NonNull
    public static String getFacilityTypeLabel(@NonNull Context context, @Nullable String type) {
        if (BookingConstants.FACILITY_GYM.equals(type)) {
            return context.getString(R.string.bkg_type_gym);
        }
        if (BookingConstants.FACILITY_LAUNDRY.equals(type)) {
            return context.getString(R.string.bkg_type_laundry);
        }
        if (BookingConstants.FACILITY_STUDY_HALL.equals(type)) {
            return context.getString(R.string.bkg_type_study_hall);
        }
        if (BookingConstants.FACILITY_SPORTS.equals(type)) {
            return context.getString(R.string.bkg_type_sports);
        }
        return TextUtils.isEmpty(type) ? context.getString(R.string.bkg_filter_all) : type;
    }

    public static void bindStatusBadge(@NonNull TextView badgeView, @Nullable String status) {
        Context context = badgeView.getContext();
        int bgColorRes;
        int textColorRes;
        int labelRes;

        if (Constants.STATUS_APPROVED.equals(status)) {
            bgColorRes = R.color.status_approved_bg;
            textColorRes = R.color.status_approved_text;
            labelRes = R.string.status_approved;
        } else if (Constants.STATUS_REJECTED.equals(status)) {
            bgColorRes = R.color.status_rejected_bg;
            textColorRes = R.color.status_rejected_text;
            labelRes = R.string.status_rejected;
        } else if (BookingConstants.STATUS_ALLOCATED.equals(status)) {
            bgColorRes = R.color.badge_blue_bg;
            textColorRes = R.color.primary_blue_dark;
            labelRes = R.string.bkg_status_allocated;
        } else {
            bgColorRes = R.color.status_pending_bg;
            textColorRes = R.color.status_pending_text;
            labelRes = R.string.status_pending;
        }

        badgeView.setText(labelRes);
        badgeView.setTextColor(ContextCompat.getColor(context, textColorRes));
        ViewCompat.setBackgroundTintList(
                badgeView,
                ColorStateList.valueOf(ContextCompat.getColor(context, bgColorRes))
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
            case BookingConstants.ERR_VALIDATION:
                return context.getString(R.string.bkg_err_validation);
            case BookingConstants.ERR_SLOT_CONFLICT:
                return context.getString(R.string.bkg_err_slot_conflict);
            case BookingConstants.ERR_INVALID_DURATION:
                return context.getString(isGuestRoomFlow
                        ? R.string.bkg_err_invalid_duration_guest
                        : R.string.bkg_err_invalid_duration_facility);
            case BookingConstants.ERR_PAST_DATE:
                return context.getString(R.string.bkg_err_past_date);
            case BookingConstants.ERR_ALREADY_REVIEWED:
                return context.getString(R.string.bkg_err_already_reviewed);
            case BookingConstants.ERR_CANNOT_CANCEL_APPROVED:
                return context.getString(R.string.bkg_err_cannot_cancel_approved);
            case BookingConstants.ERR_NOT_FOUND:
                return context.getString(R.string.bkg_err_not_found);
            case BookingConstants.ERR_INVALID_STATE:
                return context.getString(R.string.bkg_err_invalid_state);
            case BookingConstants.ERR_BOOKING_NOT_APPROVED:
                return context.getString(R.string.bkg_err_booking_not_approved);
            case BookingConstants.ERR_GUEST_ROOM_UNAVAILABLE:
                return context.getString(R.string.bkg_err_guest_room_unavailable);
            case BookingConstants.ERR_PERMISSION_DENIED:
                return context.getString(R.string.bkg_err_permission_denied);
            case BookingConstants.ERR_FAILED_PRECONDITION:
                return context.getString(R.string.bkg_err_failed_precondition);
            case Constants.ERR_UNAUTHENTICATED:
                return context.getString(R.string.bkg_err_unauthenticated);
            case Constants.ERR_NETWORK:
                return context.getString(R.string.common_error_network);
            default:
                return errorCode;
        }
    }
}
