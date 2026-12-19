package com.app.dormitory.feature.booking.ui;

import android.app.Dialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.BkgDialogApproveGuestBinding;
import com.app.dormitory.feature.booking.viewmodel.BookingViewModel;

public class ApproveGuestDialogFragment extends DialogFragment {

    private static final String ARG_BOOKING_ID = "arg_booking_id";
    private static final String ARG_SUMMARY = "arg_summary";
    private static final String KEY_PENDING_DECISION = "key_pending_decision";

    private BkgDialogApproveGuestBinding binding;
    private BookingViewModel viewModel;
    @Nullable
    private AlertDialog alertDialog;
    @Nullable
    private String pendingDecision;

    public static ApproveGuestDialogFragment newInstance(@NonNull String bookingId) {
        return newInstance(bookingId, null);
    }

    public static ApproveGuestDialogFragment newInstance(
            @NonNull String bookingId,
            @Nullable String summary
    ) {
        ApproveGuestDialogFragment fragment = new ApproveGuestDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_BOOKING_ID, bookingId);
        args.putString(ARG_SUMMARY, summary);
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        binding = BkgDialogApproveGuestBinding.inflate(getLayoutInflater());
        viewModel = new ViewModelProvider(this).get(BookingViewModel.class);

        if (savedInstanceState != null) {
            pendingDecision = savedInstanceState.getString(KEY_PENDING_DECISION);
        }

        Bundle args = getArguments();
        String bookingId = args != null ? args.getString(ARG_BOOKING_ID, "") : "";
        String summary = args != null ? args.getString(ARG_SUMMARY) : null;
        if (!TextUtils.isEmpty(summary)) {
            binding.tvApproveGuestDesc.setText(summary);
        }

        SessionManager session = SessionManager.getInstance();
        String wardenId = !TextUtils.isEmpty(session.getProfileId())
                ? session.getProfileId()
                : (session.getUid() != null ? session.getUid() : "");

        final AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.bkg_title_approve_guest)
                .setView(binding.getRoot())
                .setNeutralButton(R.string.common_cancel, null)
                .setNegativeButton(R.string.bkg_btn_reject, null)
                .setPositiveButton(R.string.bkg_btn_approve, null)
                .create();
        alertDialog = dialog;

        dialog.setOnShowListener(d -> {
            Button positiveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (positiveButton != null) {
                positiveButton.setOnClickListener(v -> {
                    pendingDecision = Constants.STATUS_APPROVED;
                    viewModel.reviewGuestBooking(bookingId, wardenId, Constants.STATUS_APPROVED);
                });
            }
            Button negativeButton = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
            if (negativeButton != null) {
                negativeButton.setOnClickListener(v -> {
                    pendingDecision = Constants.STATUS_REJECTED;
                    viewModel.reviewGuestBooking(bookingId, wardenId, Constants.STATUS_REJECTED);
                });
            }
        });

        viewModel.getReviewGuestEvent().observe(this, resource -> {
            if (resource == null || binding == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.tvApproveGuestError.setVisibility(View.GONE);
                setSubmitting(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setSubmitting(false);
                viewModel.consumeReviewGuestEvent();
                int msgRes = Constants.STATUS_REJECTED.equals(pendingDecision)
                        ? R.string.bkg_msg_guest_rejected
                        : R.string.bkg_msg_guest_approved;
                pendingDecision = null;
                Toast.makeText(requireContext(), msgRes, Toast.LENGTH_SHORT).show();
                dismiss();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setSubmitting(false);
                viewModel.consumeReviewGuestEvent();
                pendingDecision = null;
                binding.tvApproveGuestError.setText(
                        BookingUiHelper.mapErrorMessage(requireContext(), resource.getMessage(), true));
                binding.tvApproveGuestError.setVisibility(View.VISIBLE);
            }
        });

        return alertDialog;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_PENDING_DECISION, pendingDecision);
    }

    private void setSubmitting(boolean submitting) {
        if (binding != null) {
            binding.pbApproveGuest.setVisibility(submitting ? View.VISIBLE : View.GONE);
        }
        setCancelable(!submitting);
        if (alertDialog != null) {
            Button pos = alertDialog.getButton(AlertDialog.BUTTON_POSITIVE);
            Button neg = alertDialog.getButton(AlertDialog.BUTTON_NEGATIVE);
            Button neu = alertDialog.getButton(AlertDialog.BUTTON_NEUTRAL);
            if (pos != null) {
                pos.setEnabled(!submitting);
            }
            if (neg != null) {
                neg.setEnabled(!submitting);
            }
            if (neu != null) {
                neu.setEnabled(!submitting);
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        alertDialog = null;
        binding = null;
    }
}
