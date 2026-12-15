package com.app.dormitory.feature.booking.ui;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.BkgDialogReviewFacilityBinding;
import com.app.dormitory.databinding.BkgFragmentFacilityScheduleBinding;
import com.app.dormitory.feature.booking.data.BookingConstants;
import com.app.dormitory.feature.booking.ui.adapter.FacilityAppointmentAdapter;
import com.app.dormitory.feature.booking.viewmodel.BookingViewModel;
import com.app.dormitory.model.FacilityAppointment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Shared Facility schedule screen implementing BKG-01 (observe & filter), BKG-02 (book),
 * BKG-03 (supervisor/admin review), and BKG-04 (student/admin cancel).
 */
public class FacilityScheduleFragment extends Fragment
        implements FacilityAppointmentAdapter.OnFacilityActionListener {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;

    private BkgFragmentFacilityScheduleBinding binding;
    private BookingViewModel bookingViewModel;
    private FacilityAppointmentAdapter adapter;

    private String currentRole;
    @Nullable
    private String currentProfileId;

    private boolean filterMineOnly;
    @Nullable
    private String selectedTypeFilter;
    @Nullable
    private String selectedDateFilter;
    @Nullable
    private String pendingReviewDecision;

    @NonNull
    public static FacilityScheduleFragment newInstance() {
        return new FacilityScheduleFragment();
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = BkgFragmentFacilityScheduleBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        SessionManager sessionManager = SessionManager.getInstance();
        currentRole = sessionManager.getRole();
        currentProfileId = sessionManager.getProfileId();

        boolean isStudent = Constants.ROLE_STUDENT.equals(currentRole);
        filterMineOnly = isStudent;

        bookingViewModel = new ViewModelProvider(this).get(BookingViewModel.class);

        setupRecyclerView();
        setupRoleControls(isStudent);
        setupFilters();
        observeStates();

        reloadFacilities();
    }

    private void setupRecyclerView() {
        adapter = new FacilityAppointmentAdapter(currentRole, currentProfileId, this);
        binding.rvFacilities.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvFacilities.setAdapter(adapter);
    }

    private void setupRoleControls(boolean isStudent) {
        binding.cgFacilityScope.setVisibility(isStudent ? View.VISIBLE : View.GONE);
        binding.fabBookFacility.setVisibility(isStudent ? View.VISIBLE : View.GONE);

        binding.fabBookFacility.setOnClickListener(v -> {
            if (getChildFragmentManager().findFragmentByTag(BookFacilityDialogFragment.TAG) == null) {
                BookFacilityDialogFragment.newInstance()
                        .show(getChildFragmentManager(), BookFacilityDialogFragment.TAG);
            }
        });
    }

    private void setupFilters() {
        binding.cgFacilityScope.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int checkedId = checkedIds.get(0);
            filterMineOnly = (checkedId == R.id.chip_scope_mine);
            reloadFacilities();
        });

        binding.cgFacilityType.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int checkedId = checkedIds.get(0);
            if (checkedId == R.id.chip_type_gym) {
                selectedTypeFilter = BookingConstants.FACILITY_GYM;
            } else if (checkedId == R.id.chip_type_laundry) {
                selectedTypeFilter = BookingConstants.FACILITY_LAUNDRY;
            } else if (checkedId == R.id.chip_type_study_hall) {
                selectedTypeFilter = BookingConstants.FACILITY_STUDY_HALL;
            } else if (checkedId == R.id.chip_type_sports) {
                selectedTypeFilter = BookingConstants.FACILITY_SPORTS;
            } else {
                selectedTypeFilter = null;
            }
            reloadFacilities();
        });

        binding.btnPickFilterDate.setOnClickListener(v -> showFilterDatePicker());
        binding.btnClearFilterDate.setOnClickListener(v -> {
            selectedDateFilter = null;
            updateDateFilterUi();
            reloadFacilities();
        });
        binding.btnRetryFacilities.setOnClickListener(v -> reloadFacilities());

        updateDateFilterUi();
    }

    private void observeStates() {
        bookingViewModel.getFacilitiesState().observe(getViewLifecycleOwner(), resource -> {
            if (resource == null || binding == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbLoading.setVisibility(View.VISIBLE);
                binding.layoutErrorBanner.setVisibility(View.GONE);
                binding.layoutEmptyFacilities.setVisibility(View.GONE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbLoading.setVisibility(View.GONE);
                binding.layoutErrorBanner.setVisibility(View.GONE);
                List<FacilityAppointment> items = resource.getData();
                adapter.submitList(items);
                boolean isEmpty = items == null || items.isEmpty();
                binding.layoutEmptyFacilities.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
                binding.rvFacilities.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbLoading.setVisibility(View.GONE);
                binding.layoutErrorBanner.setVisibility(View.VISIBLE);
                binding.tvErrorMessage.setText(
                        BookingUiHelper.mapErrorMessage(requireContext(), resource.getMessage(), false)
                );
            }
        });

        bookingViewModel.getReviewFacilityEvent().observe(getViewLifecycleOwner(), resource -> {
            if (resource == null || binding == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS) {
                int msgRes = Constants.STATUS_REJECTED.equals(pendingReviewDecision)
                        ? R.string.bkg_msg_facility_rejected
                        : R.string.bkg_msg_facility_approved;
                Toast.makeText(requireContext(), msgRes, Toast.LENGTH_SHORT).show();
                pendingReviewDecision = null;
                bookingViewModel.consumeReviewFacilityEvent();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                showSnackbar(BookingUiHelper.mapErrorMessage(requireContext(), resource.getMessage(), false));
                pendingReviewDecision = null;
                bookingViewModel.consumeReviewFacilityEvent();
            }
        });

        bookingViewModel.getCancelFacilityEvent().observe(getViewLifecycleOwner(), resource -> {
            if (resource == null || binding == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS) {
                Toast.makeText(requireContext(), R.string.bkg_msg_facility_cancelled, Toast.LENGTH_SHORT).show();
                bookingViewModel.consumeCancelFacilityEvent();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                showSnackbar(BookingUiHelper.mapErrorMessage(requireContext(), resource.getMessage(), false));
                bookingViewModel.consumeCancelFacilityEvent();
            }
        });
    }

    private void reloadFacilities() {
        String studentFilter = filterMineOnly ? currentProfileId : null;
        bookingViewModel.loadFacilities(selectedTypeFilter, selectedDateFilter, studentFilter);
    }

    private void showFilterDatePicker() {
        LocalDate initial = !TextUtils.isEmpty(selectedDateFilter)
                ? LocalDate.parse(selectedDateFilter, DATE_FORMATTER)
                : LocalDate.now();
        DatePickerDialog dialog = new DatePickerDialog(
                requireContext(),
                (datePicker, year, month, dayOfMonth) -> {
                    selectedDateFilter = LocalDate.of(year, month + 1, dayOfMonth).format(DATE_FORMATTER);
                    updateDateFilterUi();
                    reloadFacilities();
                },
                initial.getYear(),
                initial.getMonthValue() - 1,
                initial.getDayOfMonth()
        );
        dialog.show();
    }

    private void updateDateFilterUi() {
        if (binding == null) {
            return;
        }
        if (TextUtils.isEmpty(selectedDateFilter)) {
            binding.tvFilterDate.setText(R.string.bkg_filter_date_all);
            binding.btnClearFilterDate.setVisibility(View.GONE);
        } else {
            binding.tvFilterDate.setText(selectedDateFilter);
            binding.btnClearFilterDate.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void onApproveClick(@NonNull FacilityAppointment appointment) {
        showReviewDialog(appointment, Constants.STATUS_APPROVED);
    }

    @Override
    public void onRejectClick(@NonNull FacilityAppointment appointment) {
        showReviewDialog(appointment, Constants.STATUS_REJECTED);
    }

    @Override
    public void onCancelClick(@NonNull FacilityAppointment appointment) {
        String appointmentId = appointment.getAppointmentId();
        if (TextUtils.isEmpty(appointmentId)) {
            return;
        }
        String typeLabel = BookingUiHelper.getFacilityTypeLabel(requireContext(), appointment.getType());
        String message = getString(
                R.string.bkg_dialog_cancel_message,
                typeLabel,
                appointment.getDate() != null ? appointment.getDate() : "",
                appointment.getTime() != null ? appointment.getTime() : ""
        );

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.bkg_dialog_cancel_title)
                .setMessage(message)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.bkg_btn_cancel_booking, (dialog, which) ->
                        bookingViewModel.cancelFacility(appointmentId))
                .show();
    }

    private void showReviewDialog(
            @NonNull FacilityAppointment appointment,
            @NonNull String decision
    ) {
        String appointmentId = appointment.getAppointmentId();
        if (TextUtils.isEmpty(appointmentId)) {
            return;
        }

        BkgDialogReviewFacilityBinding dialogBinding =
                BkgDialogReviewFacilityBinding.inflate(LayoutInflater.from(requireContext()));

        String typeLabel = BookingUiHelper.getFacilityTypeLabel(requireContext(), appointment.getType());
        dialogBinding.tvReviewSummary.setText(getString(
                R.string.bkg_dialog_review_summary,
                typeLabel,
                appointment.getDate() != null ? appointment.getDate() : "",
                appointment.getTime() != null ? appointment.getTime() : "",
                appointment.getDuration()
        ));

        boolean isReject = Constants.STATUS_REJECTED.equals(decision);
        int titleRes = isReject ? R.string.bkg_dialog_reject_title : R.string.bkg_dialog_approve_title;
        int confirmRes = isReject ? R.string.bkg_btn_reject : R.string.bkg_btn_approve;

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(titleRes)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(confirmRes, (dialog, which) -> {
                    String supervisorId = SessionManager.getInstance().getProfileId();
                    if (TextUtils.isEmpty(supervisorId)) {
                        supervisorId = SessionManager.getInstance().getUid();
                    }
                    if (TextUtils.isEmpty(supervisorId)) {
                        showSnackbar(getString(R.string.bkg_err_unauthenticated));
                        return;
                    }
                    String reason = dialogBinding.etReviewReason.getText() != null
                            ? dialogBinding.etReviewReason.getText().toString().trim()
                            : null;
                    pendingReviewDecision = decision;
                    bookingViewModel.reviewFacility(appointmentId, supervisorId, decision, reason);
                })
                .show();
    }

    private void showSnackbar(@NonNull String message) {
        if (binding != null) {
            Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
