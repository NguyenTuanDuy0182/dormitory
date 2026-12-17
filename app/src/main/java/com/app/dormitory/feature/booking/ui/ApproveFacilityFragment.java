package com.app.dormitory.feature.booking.ui;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.BkgDialogReviewFacilityBinding;
import com.app.dormitory.databinding.BkgFragmentApproveFacilityBinding;
import com.app.dormitory.feature.booking.ui.adapter.FacilityAdapter;
import com.app.dormitory.feature.booking.viewmodel.BookingViewModel;
import com.app.dormitory.model.FacilityAppointment;

import java.util.Collections;
import java.util.List;

public class ApproveFacilityFragment extends Fragment {

    private BkgFragmentApproveFacilityBinding binding;
    private BookingViewModel viewModel;
    private FacilityAdapter adapter;
    @Nullable
    private String pendingDecision;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = BkgFragmentApproveFacilityBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(BookingViewModel.class);

        adapter = new FacilityAdapter(true, new FacilityAdapter.OnFacilityActionListener() {
            @Override
            public void onCancel(@NonNull FacilityAppointment appointment) {
            }

            @Override
            public void onApprove(@NonNull FacilityAppointment appointment) {
                showReviewDialog(appointment, Constants.STATUS_APPROVED);
            }

            @Override
            public void onReject(@NonNull FacilityAppointment appointment) {
                showReviewDialog(appointment, Constants.STATUS_REJECTED);
            }
        });
        binding.rvApproveFacilities.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvApproveFacilities.setAdapter(adapter);

        binding.btnRetryApprove.setOnClickListener(v -> viewModel.loadPendingFacilities());

        observeViewModel();
        viewModel.loadPendingFacilities();
    }

    private void showReviewDialog(@NonNull FacilityAppointment appointment, @NonNull String decision) {
        boolean isApprove = Constants.STATUS_APPROVED.equals(decision);
        BkgDialogReviewFacilityBinding dialogBinding =
                BkgDialogReviewFacilityBinding.inflate(getLayoutInflater());

        String dash = getString(R.string.bkg_placeholder_dash);
        String typeLabel = BookingUiHelper.getFacilityTypeLabel(requireContext(), appointment.getType());
        String summary = getString(
                R.string.bkg_fmt_review_summary,
                typeLabel,
                !TextUtils.isEmpty(appointment.getDate()) ? appointment.getDate() : dash,
                !TextUtils.isEmpty(appointment.getTime()) ? appointment.getTime() : dash,
                appointment.getDuration());
        dialogBinding.tvReviewFacilitySummary.setText(summary);

        int titleRes = isApprove ? R.string.bkg_title_approve_facility : R.string.bkg_title_reject_facility;
        int confirmRes = isApprove ? R.string.bkg_btn_approve : R.string.bkg_btn_reject;

        new AlertDialog.Builder(requireContext())
                .setTitle(titleRes)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(confirmRes, (dialog, which) -> {
                    String reason = dialogBinding.etReviewFacilityReason.getText() != null
                            ? dialogBinding.etReviewFacilityReason.getText().toString().trim()
                            : null;
                    pendingDecision = decision;
                    viewModel.reviewFacility(
                            appointment.getAppointmentId(),
                            getSupervisorId(),
                            decision,
                            TextUtils.isEmpty(reason) ? null : reason);
                })
                .show();
    }

    @NonNull
    private String getSupervisorId() {
        SessionManager session = SessionManager.getInstance();
        if (!TextUtils.isEmpty(session.getProfileId())) {
            return session.getProfileId();
        }
        return session.getUid() != null ? session.getUid() : "";
    }

    private void observeViewModel() {
        viewModel.getPendingFacilitiesState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbApproveLoading.setVisibility(View.VISIBLE);
                binding.layoutApproveError.setVisibility(View.GONE);
                binding.tvApproveEmpty.setVisibility(View.GONE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbApproveLoading.setVisibility(View.GONE);
                binding.layoutApproveError.setVisibility(View.GONE);
                List<FacilityAppointment> list = resource.getData() != null
                        ? resource.getData() : Collections.emptyList();
                adapter.submitList(list);
                binding.tvApproveEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbApproveLoading.setVisibility(View.GONE);
                binding.layoutApproveError.setVisibility(View.VISIBLE);
                binding.tvApproveError.setText(
                        BookingUiHelper.mapErrorMessage(requireContext(), resource.getMessage(), false));
            }
        });

        viewModel.getReviewFacilityEvent().observe(getViewLifecycleOwner(), resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS) {
                viewModel.consumeReviewFacilityEvent();
                int msgRes = Constants.STATUS_REJECTED.equals(pendingDecision)
                        ? R.string.bkg_msg_facility_rejected
                        : R.string.bkg_msg_facility_approved;
                pendingDecision = null;
                Toast.makeText(requireContext(), msgRes, Toast.LENGTH_SHORT).show();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                viewModel.consumeReviewFacilityEvent();
                pendingDecision = null;
                Toast.makeText(
                        requireContext(),
                        BookingUiHelper.mapErrorMessage(requireContext(), resource.getMessage(), false),
                        Toast.LENGTH_LONG
                ).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
