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

    private static final String KEY_SELECTED_TYPE = "key_selected_type";
    private static final String KEY_SELECTED_DATE = "key_selected_date";

    private BkgFragmentFacilityScheduleBinding binding;
    private BookingViewModel viewModel;
    private FacilityAdapter adapter;

    @Nullable
    private String selectedType = null;
    @Nullable
    private String selectedDate = null;
    private boolean isListLoading = false;
    private boolean isCancelling = false;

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

        if (savedInstanceState != null) {
            selectedType = savedInstanceState.getString(KEY_SELECTED_TYPE);
            selectedDate = savedInstanceState.getString(KEY_SELECTED_DATE);
        }

        viewModel = new ViewModelProvider(this).get(BookingViewModel.class);

        adapter = new FacilityAdapter(false, new FacilityAdapter.OnFacilityActionListener() {
            @Override
            public void onCancel(@NonNull FacilityAppointment appointment) {
                if (!isCancelling) {
                    confirmCancel(appointment);
                }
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
        boolean isStudent = Constants.ROLE_STUDENT.equals(role);
        binding.fabBookFacility.setVisibility(isStudent ? View.VISIBLE : View.GONE);
        binding.fabBookFacility.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), BookFacilityActivity.class)));

        binding.switchMyBookings.setVisibility(isStudent ? View.VISIBLE : View.GONE);
        binding.switchMyBookings.setOnCheckedChangeListener((btn, isChecked) -> reloadFacilities());

        binding.etFacilityFilterDate.setText(selectedDate != null ? selectedDate : "");
        binding.etFacilityFilterDate.setOnClickListener(v -> openDatePicker());
        binding.btnClearFacilityDate.setOnClickListener(v -> {
            selectedDate = null;
            binding.etFacilityFilterDate.setText("");
            updateClearDateVisibility();
            reloadFacilities();
        });
        binding.btnRetryFacilities.setOnClickListener(v -> reloadFacilities());

        restoreSelectedTypeChip();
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

        updateClearDateVisibility();
        observeViewModel();
        reloadFacilities();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_SELECTED_TYPE, selectedType);
        outState.putString(KEY_SELECTED_DATE, selectedDate);
    }

    private void restoreSelectedTypeChip() {
        int chipId;
        if (Constants.FACILITY_GYM.equals(selectedType)) {
            chipId = R.id.chip_fac_gym;
        } else if (Constants.FACILITY_LAUNDRY.equals(selectedType)) {
            chipId = R.id.chip_fac_laundry;
        } else if (Constants.FACILITY_STUDY_HALL.equals(selectedType)) {
            chipId = R.id.chip_fac_study;
        } else if (Constants.FACILITY_SPORTS.equals(selectedType)) {
            chipId = R.id.chip_fac_sports;
        } else {
            chipId = R.id.chip_fac_all;
        }
        binding.chipGroupFacilityType.check(chipId);
    }

    private void updateClearDateVisibility() {
        if (binding != null) {
            binding.btnClearFacilityDate.setVisibility(
                    TextUtils.isEmpty(selectedDate) ? View.GONE : View.VISIBLE);
        }
    }

    private void updateProgressVisibility() {
        if (binding != null) {
            binding.pbFacilitiesLoading.setVisibility(
                    (isListLoading || isCancelling) ? View.VISIBLE : View.GONE);
        }
    }

    private void openDatePicker() {
        LocalDate initial = LocalDate.now();
        if (!TextUtils.isEmpty(selectedDate)) {
            try {
                initial = LocalDate.parse(selectedDate);
            } catch (Exception ignored) {
                initial = LocalDate.now();
            }
        }
        new DatePickerDialog(requireContext(), (view, year, month, dayOfMonth) -> {
            selectedDate = String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, dayOfMonth);
            binding.etFacilityFilterDate.setText(selectedDate);
            updateClearDateVisibility();
            reloadFacilities();
        }, initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth()).show();
    }

    private void confirmCancel(@NonNull FacilityAppointment appointment) {
        String dash = getString(R.string.bkg_placeholder_dash);
        String typeLabel = BookingUiHelper.getFacilityTypeLabel(requireContext(), appointment.getType());
        String dateText = !TextUtils.isEmpty(appointment.getDate()) ? appointment.getDate() : dash;
        String timeText = !TextUtils.isEmpty(appointment.getTime()) ? appointment.getTime() : dash;
        String message = getString(R.string.bkg_confirm_cancel_message, typeLabel, dateText, timeText);

        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.bkg_confirm_cancel_title)
                .setMessage(message)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.bkg_btn_cancel_booking, (dialog, which) -> {
                    if (!isCancelling) {
                        viewModel.cancelFacility(appointment.getAppointmentId());
                    }
                })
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
                isListLoading = true;
                updateProgressVisibility();
                binding.layoutFacilitiesError.setVisibility(View.GONE);
                binding.tvFacilitiesEmpty.setVisibility(View.GONE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                isListLoading = false;
                updateProgressVisibility();
                binding.layoutFacilitiesError.setVisibility(View.GONE);
                List<FacilityAppointment> list = resource.getData() != null
                        ? resource.getData() : Collections.emptyList();
                adapter.submitList(list);
                binding.tvFacilitiesEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                isListLoading = false;
                updateProgressVisibility();
                binding.layoutFacilitiesError.setVisibility(View.VISIBLE);
                binding.tvFacilitiesError.setText(
                        BookingUiHelper.mapErrorMessage(requireContext(), resource.getMessage(), false));
            }
        });

        viewModel.getCancelFacilityEvent().observe(getViewLifecycleOwner(), resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                isCancelling = true;
                updateProgressVisibility();
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                isCancelling = false;
                updateProgressVisibility();
                viewModel.consumeCancelFacilityEvent();
                Toast.makeText(requireContext(), R.string.bkg_msg_facility_cancelled, Toast.LENGTH_SHORT).show();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                isCancelling = false;
                updateProgressVisibility();
                viewModel.consumeCancelFacilityEvent();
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
