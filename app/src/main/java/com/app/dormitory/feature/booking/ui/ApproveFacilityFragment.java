package com.app.dormitory.feature.booking.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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
import com.app.dormitory.databinding.BkgFragmentApproveFacilityBinding;
import com.app.dormitory.feature.booking.data.BookingSampleStore;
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
            public void onItemClick(@NonNull FacilityAppointment appointment) {
                Intent intent = new Intent(requireContext(), FacilityDetailActivity.class);
                intent.putExtra(FacilityDetailActivity.EXTRA_APPOINTMENT_ID, appointment.getAppointmentId());
                startActivity(intent);
            }

            @Override
            public void onCancel(@NonNull FacilityAppointment appointment) {
            }

            @Override
            public void onApprove(@NonNull FacilityAppointment appointment) {
                viewModel.reviewFacility(
                        appointment.getAppointmentId(),
                        getSupervisorId(),
                        Constants.STATUS_APPROVED,
                        null);
            }

            @Override
            public void onReject(@NonNull FacilityAppointment appointment) {
                showRejectDialog(appointment);
            }
        });
        binding.rvApproveFacilities.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvApproveFacilities.setAdapter(adapter);
        binding.btnRetryApprove.setOnClickListener(v -> viewModel.loadPendingFacilities());

        observeViewModel();
        viewModel.loadPendingFacilities();
    }

    private void showRejectDialog(@NonNull FacilityAppointment appointment) {
        EditText reasonInput = new EditText(requireContext());
        reasonInput.setHint(R.string.bkg_hint_reject_reason);
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.bkg_btn_reject)
                .setView(reasonInput)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.bkg_btn_reject, (dialog, which) -> {
                    String reason = reasonInput.getText() != null
                            ? reasonInput.getText().toString().trim() : null;
                    viewModel.reviewFacility(
                            appointment.getAppointmentId(),
                            getSupervisorId(),
                            Constants.STATUS_REJECTED,
                            reason);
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
                binding.tvApproveStatCount.setText(list.size() + " lịch");
                binding.tvApproveStatHint.setText(list.isEmpty() ? "Đã xử lý hết" : "Cần xử lý");
                adapter.submitList(list);
                binding.tvApproveEmpty.setText(R.string.bkg_empty_pending_facilities);
                binding.tvApproveEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                if (BookingSampleStore.consumeFallbackNotice()) {
                    Toast.makeText(requireContext(),
                            "Firestore chưa mở quyền Tiện ích — đang hiển thị dữ liệu mẫu cục bộ.",
                            Toast.LENGTH_LONG).show();
                }
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbApproveLoading.setVisibility(View.GONE);
                binding.tvApproveStatCount.setText("0 lịch");
                adapter.submitList(Collections.emptyList());
                binding.tvApproveError.setText(
                        BookingUiHelper.mapErrorMessage(requireContext(), resource.getMessage(), false));
                binding.layoutApproveError.setVisibility(View.VISIBLE);
                binding.tvApproveEmpty.setVisibility(View.GONE);
            }
        });

        viewModel.getReviewFacilityEvent().observe(getViewLifecycleOwner(), resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS) {
                viewModel.consumeReviewFacilityEvent();
                Toast.makeText(requireContext(), "Đã cập nhật trạng thái duyệt lịch", Toast.LENGTH_SHORT).show();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                viewModel.consumeReviewFacilityEvent();
                Toast.makeText(requireContext(), mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });
    }

    @NonNull
    private String mapError(@Nullable String code) {
        if (Constants.ERR_SLOT_CONFLICT.equals(code)) {
            return "Khung giờ này đã có lịch khác được duyệt.";
        }
        if (Constants.ERR_ALREADY_REVIEWED.equals(code)) {
            return "Lịch hẹn này không còn ở trạng thái chờ duyệt.";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Chỉ Supervisor hoặc Admin được phép duyệt lịch.";
        }
        return BookingUiHelper.mapErrorMessage(requireContext(), code, false);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
