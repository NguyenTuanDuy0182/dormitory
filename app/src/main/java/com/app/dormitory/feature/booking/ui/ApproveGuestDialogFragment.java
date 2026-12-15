package com.app.dormitory.feature.booking.ui;

import android.app.Dialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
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

    private BkgDialogApproveGuestBinding binding;
    private BookingViewModel viewModel;

    public static ApproveGuestDialogFragment newInstance(@NonNull String bookingId) {
        ApproveGuestDialogFragment fragment = new ApproveGuestDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_BOOKING_ID, bookingId);
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        binding = BkgDialogApproveGuestBinding.inflate(getLayoutInflater());
        viewModel = new ViewModelProvider(this).get(BookingViewModel.class);

        String bookingId = getArguments() != null ? getArguments().getString(ARG_BOOKING_ID, "") : "";
        SessionManager session = SessionManager.getInstance();
        String wardenId = !TextUtils.isEmpty(session.getProfileId())
                ? session.getProfileId() : (session.getUid() != null ? session.getUid() : "");

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.bkg_title_approve_guest)
                .setView(binding.getRoot())
                .setNeutralButton(R.string.common_cancel, null)
                .setNegativeButton(R.string.bkg_btn_reject, null)
                .setPositiveButton(R.string.bkg_btn_approve, null)
                .create();

        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v ->
                    viewModel.reviewGuestBooking(bookingId, wardenId, Constants.STATUS_APPROVED));
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v ->
                    viewModel.reviewGuestBooking(bookingId, wardenId, Constants.STATUS_REJECTED));
        });

        viewModel.getReviewGuestEvent().observe(this, resource -> {
            if (resource == null || binding == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbApproveGuest.setVisibility(View.VISIBLE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbApproveGuest.setVisibility(View.GONE);
                viewModel.consumeReviewGuestEvent();
                Toast.makeText(requireContext(), "Đã cập nhật duyệt đơn phòng khách", Toast.LENGTH_SHORT).show();
                dismiss();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbApproveGuest.setVisibility(View.GONE);
                viewModel.consumeReviewGuestEvent();
                Toast.makeText(requireContext(), mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });

        return dialog;
    }

    @NonNull
    private String mapError(@Nullable String code) {
        if (Constants.ERR_INVALID_STATE.equals(code)) {
            return "Đơn không còn ở trạng thái chờ duyệt.";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Chỉ Warden hoặc Admin được phép duyệt đơn.";
        }
        return code != null ? code : "Không thể duyệt đơn.";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
