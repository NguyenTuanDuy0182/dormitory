package com.app.dormitory.feature.booking.ui;

import android.app.DatePickerDialog;
import android.content.Intent;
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
import com.app.dormitory.databinding.BkgFragmentFacilityScheduleBinding;
import com.app.dormitory.feature.booking.ui.adapter.FacilityAdapter;
import com.app.dormitory.feature.booking.viewmodel.BookingViewModel;
import com.app.dormitory.model.FacilityAppointment;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class FacilityScheduleFragment extends Fragment {

    private BkgFragmentFacilityScheduleBinding binding;
    private BookingViewModel viewModel;
    private FacilityAdapter adapter;

    @Nullable
    private String selectedType = null;
    @Nullable
    private String selectedDate = null;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = BkgFragmentFacilityScheduleBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(BookingViewModel.class);

        adapter = new FacilityAdapter(false, new FacilityAdapter.OnFacilityActionListener() {
            @Override
            public void onCancel(@NonNull FacilityAppointment appointment) {
                confirmCancel(appointment);
            }

            @Override
            public void onApprove(@NonNull FacilityAppointment appointment) {
            }

            @Override
            public void onReject(@NonNull FacilityAppointment appointment) {
            }
        });
        binding.rvFacilities.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvFacilities.setAdapter(adapter);

        String role = SessionManager.getInstance().getRole();
        binding.fabBookFacility.setVisibility(
                Constants.ROLE_STUDENT.equals(role) ? View.VISIBLE : View.GONE);
        binding.fabBookFacility.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), BookFacilityActivity.class)));

        binding.switchMyBookings.setVisibility(
                Constants.ROLE_STUDENT.equals(role) ? View.VISIBLE : View.GONE);
        binding.switchMyBookings.setOnCheckedChangeListener((btn, isChecked) -> reloadFacilities());

        binding.etFacilityFilterDate.setOnClickListener(v -> openDatePicker());
        binding.btnClearFacilityDate.setOnClickListener(v -> {
            selectedDate = null;
            binding.etFacilityFilterDate.setText("");
            reloadFacilities();
        });

        binding.chipGroupFacilityType.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            if (id == R.id.chip_fac_gym) {
                selectedType = Constants.FACILITY_GYM;
            } else if (id == R.id.chip_fac_laundry) {
                selectedType = Constants.FACILITY_LAUNDRY;
            } else if (id == R.id.chip_fac_study) {
                selectedType = Constants.FACILITY_STUDY_HALL;
            } else if (id == R.id.chip_fac_sports) {
                selectedType = Constants.FACILITY_SPORTS;
            } else {
                selectedType = null;
            }
            reloadFacilities();
        });

        observeViewModel();
        reloadFacilities();
    }

    private void openDatePicker() {
        LocalDate now = LocalDate.now();
        new DatePickerDialog(requireContext(), (view, year, month, dayOfMonth) -> {
            selectedDate = String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, dayOfMonth);
            binding.etFacilityFilterDate.setText(selectedDate);
            reloadFacilities();
        }, now.getYear(), now.getMonthValue() - 1, now.getDayOfMonth()).show();
    }

    private void confirmCancel(@NonNull FacilityAppointment appointment) {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.bkg_confirm_cancel_title)
                .setMessage(R.string.bkg_confirm_cancel_message)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.bkg_btn_cancel_booking, (dialog, which) ->
                        viewModel.cancelFacility(appointment.getAppointmentId()))
                .show();
    }

    private void reloadFacilities() {
        String studentId = null;
        if (binding.switchMyBookings.isChecked()) {
            SessionManager session = SessionManager.getInstance();
            studentId = !TextUtils.isEmpty(session.getProfileId())
                    ? session.getProfileId() : session.getUid();
        }
        viewModel.loadFacilities(selectedType, selectedDate, studentId);
    }

    private void observeViewModel() {
        viewModel.getFacilitiesState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbFacilitiesLoading.setVisibility(View.VISIBLE);
                binding.tvFacilitiesEmpty.setVisibility(View.GONE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbFacilitiesLoading.setVisibility(View.GONE);
                List<FacilityAppointment> list = resource.getData() != null
                        ? resource.getData() : Collections.emptyList();
                adapter.submitList(list);
                binding.tvFacilitiesEmpty.setText(R.string.bkg_empty_facilities);
                binding.tvFacilitiesEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbFacilitiesLoading.setVisibility(View.GONE);
                adapter.submitList(Collections.emptyList());
                binding.tvFacilitiesEmpty.setText(Constants.ERR_PERMISSION_DENIED.equals(resource.getMessage())
                        ? R.string.bkg_error_load_permission : R.string.bkg_error_load);
                binding.tvFacilitiesEmpty.setVisibility(View.VISIBLE);
            }
        });

        viewModel.getCancelFacilityEvent().observe(getViewLifecycleOwner(), resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS) {
                viewModel.consumeCancelFacilityEvent();
                Toast.makeText(requireContext(), "Đã hủy lịch tiện ích", Toast.LENGTH_SHORT).show();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                viewModel.consumeCancelFacilityEvent();
                String msg = Constants.ERR_CANNOT_CANCEL_APPROVED.equals(resource.getMessage())
                        ? "Không thể hủy lịch đã được duyệt."
                        : (resource.getMessage() != null ? resource.getMessage() : "Không thể hủy lịch.");
                Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
