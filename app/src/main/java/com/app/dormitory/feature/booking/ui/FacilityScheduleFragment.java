package com.app.dormitory.feature.booking.ui;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.BkgFragmentFacilityScheduleBinding;
import com.app.dormitory.feature.booking.data.BookingSampleStore;
import com.app.dormitory.feature.booking.ui.adapter.FacilityAdapter;
import com.app.dormitory.feature.booking.ui.adapter.GuestRoomAdapter;
import com.app.dormitory.feature.booking.ui.adapter.UtilityFeedAdapter;
import com.app.dormitory.feature.booking.viewmodel.BookingViewModel;
import com.app.dormitory.model.FacilityAppointment;
import com.app.dormitory.model.GuestRoomBooking;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class FacilityScheduleFragment extends Fragment {

    public static final String FILTER_GUEST_ROOM = "GUEST_ROOM";

    private static final String[] FILTER_VALUES = {
            null,
            Constants.FACILITY_GYM,
            Constants.FACILITY_LAUNDRY,
            Constants.FACILITY_STUDY_HALL,
            Constants.FACILITY_SPORTS,
            FILTER_GUEST_ROOM
    };

    private BkgFragmentFacilityScheduleBinding binding;
    private BookingViewModel viewModel;
    private UtilityFeedAdapter adapter;
    private TextView[] filterPills;

    private int activeFilterIndex = 0;
    @Nullable
    private String selectedDate = null;

    @Nullable
    private Resource<List<FacilityAppointment>> latestFacilitiesResource;
    @Nullable
    private Resource<List<GuestRoomBooking>> latestGuestResource;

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

        FacilityAdapter.OnFacilityActionListener facilityListener =
                new FacilityAdapter.OnFacilityActionListener() {
                    @Override
                    public void onItemClick(@NonNull FacilityAppointment appointment) {
                        Intent intent = new Intent(requireContext(), FacilityDetailActivity.class);
                        intent.putExtra(FacilityDetailActivity.EXTRA_APPOINTMENT_ID,
                                appointment.getAppointmentId());
                        startActivity(intent);
                    }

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
                };

        GuestRoomAdapter.OnGuestBookingActionListener guestListener =
                new GuestRoomAdapter.OnGuestBookingActionListener() {
                    @Override
                    public void onItemClick(@NonNull GuestRoomBooking booking) {
                        Intent intent = new Intent(requireContext(), GuestBookingDetailActivity.class);
                        intent.putExtra(GuestBookingDetailActivity.EXTRA_BOOKING_ID, booking.getBookingId());
                        startActivity(intent);
                    }

                    @Override
                    public void onReview(@NonNull GuestRoomBooking booking) {
                        ApproveGuestDialogFragment.newInstance(booking.getBookingId())
                                .show(getChildFragmentManager(), "approve_guest");
                    }

                    @Override
                    public void onAllocate(@NonNull GuestRoomBooking booking) {
                        AllocateGuestDialogFragment.newInstance(booking.getBookingId())
                                .show(getChildFragmentManager(), "allocate_guest");
                    }
                };

        adapter = new UtilityFeedAdapter(facilityListener, guestListener);
        binding.rvFacilities.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvFacilities.setAdapter(adapter);

        binding.fabBookFacility.setOnClickListener(v -> openUnifiedBookingForm());
        binding.switchMyBookings.setOnCheckedChangeListener((btn, isChecked) -> reloadData());

        binding.etFacilityFilterDate.setOnClickListener(v -> openDatePicker());
        binding.btnClearFacilityDate.setOnClickListener(v -> {
            selectedDate = null;
            binding.etFacilityFilterDate.setText("");
            reloadData();
        });

        filterPills = new TextView[]{
                binding.pillFacAll,
                binding.pillFacGym,
                binding.pillFacLaundry,
                binding.pillFacStudy,
                binding.pillFacSports,
                binding.pillFacGuest
        };
        for (int i = 0; i < filterPills.length; i++) {
            final int idx = i;
            filterPills[i].setOnClickListener(v -> selectFilter(idx));
        }

        selectFilter(activeFilterIndex);
        observeViewModel();
    }

    private void selectFilter(int index) {
        activeFilterIndex = index;
        if (binding == null || filterPills == null) {
            return;
        }
        int activeColor = ContextCompat.getColor(requireContext(), R.color.primary_blue);
        int inactiveColor = ContextCompat.getColor(requireContext(), R.color.text_secondary);
        for (int i = 0; i < filterPills.length; i++) {
            boolean selected = (i == index);
            filterPills[i].setBackgroundResource(
                    selected ? R.drawable.bg_bkg_pill_active : R.drawable.bg_bkg_pill_inactive);
            filterPills[i].setTextColor(selected ? activeColor : inactiveColor);
            filterPills[i].setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        }
        updateFilterControls();
        reloadData();
    }

    @Nullable
    private String getSelectedFilter() {
        return FILTER_VALUES[activeFilterIndex];
    }

    private void updateFilterControls() {
        if (binding == null) {
            return;
        }
        String role = SessionManager.getInstance().getRole();
        boolean isStudent = Constants.ROLE_STUDENT.equals(role);
        boolean isAdmin = Constants.ROLE_ADMIN.equals(role);
        String filter = getSelectedFilter();
        boolean isGuestFilter = FILTER_GUEST_ROOM.equals(filter);

        binding.switchMyBookings.setVisibility((isStudent && !isGuestFilter) ? View.VISIBLE : View.GONE);

        if (isAdmin) {
            binding.fabBookFacility.setVisibility(View.GONE);
        } else if (isGuestFilter) {
            binding.fabBookFacility.setVisibility(View.VISIBLE);
            binding.fabBookFacility.setText(R.string.bkg_btn_book_guest);
        } else if (filter != null) {
            binding.fabBookFacility.setVisibility(isStudent ? View.VISIBLE : View.GONE);
            binding.fabBookFacility.setText(R.string.bkg_btn_book_facility);
        } else {
            binding.fabBookFacility.setVisibility(View.VISIBLE);
            binding.fabBookFacility.setText(isStudent
                    ? R.string.bkg_btn_book_utility_or_guest
                    : R.string.bkg_btn_book_guest);
        }
    }

    private void openUnifiedBookingForm() {
        boolean isStudent = Constants.ROLE_STUDENT.equals(SessionManager.getInstance().getRole());
        String filter = getSelectedFilter();
        String initialType = filter;
        if (initialType == null) {
            initialType = isStudent ? Constants.FACILITY_GYM : FILTER_GUEST_ROOM;
        }
        Intent intent = new Intent(requireContext(), BookFacilityActivity.class);
        intent.putExtra(BookFacilityActivity.EXTRA_INITIAL_TYPE, initialType);
        startActivity(intent);
    }

    private void openDatePicker() {
        LocalDate now = LocalDate.now();
        new DatePickerDialog(requireContext(), (view, year, month, dayOfMonth) -> {
            selectedDate = String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, dayOfMonth);
            binding.etFacilityFilterDate.setText(selectedDate);
            reloadData();
        }, now.getYear(), now.getMonthValue() - 1, now.getDayOfMonth()).show();
    }

    private void confirmCancel(@NonNull FacilityAppointment appointment) {
        String typeLabel = BookingUiFormatter.formatFacilityType(requireContext(), appointment.getType());
        String dateStr = !TextUtils.isEmpty(appointment.getDate()) ? appointment.getDate() : "—";
        String timeStr = !TextUtils.isEmpty(appointment.getTime()) ? appointment.getTime() : "—";
        String message = getString(R.string.bkg_confirm_cancel_message, typeLabel, dateStr, timeStr);
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.bkg_confirm_cancel_title)
                .setMessage(message)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.bkg_btn_cancel_booking, (dialog, which) ->
                        viewModel.cancelFacility(appointment.getAppointmentId()))
                .show();
    }

    private void reloadData() {
        SessionManager session = SessionManager.getInstance();
        String ownId = !TextUtils.isEmpty(session.getProfileId())
                ? session.getProfileId() : session.getUid();
        String filter = getSelectedFilter();

        boolean includeFacilities = !FILTER_GUEST_ROOM.equals(filter);
        boolean includeGuests = filter == null || FILTER_GUEST_ROOM.equals(filter);

        if (includeFacilities) {
            String studentId = binding.switchMyBookings.isChecked() ? ownId : null;
            viewModel.loadFacilities(filter, selectedDate, studentId);
        }
        if (includeGuests) {
            String requesterId = Constants.ROLE_STUDENT.equals(session.getRole()) ? ownId : null;
            viewModel.loadGuestBookings(null, requesterId);
        }
        renderFeed();
    }

    private void observeViewModel() {
        viewModel.getFacilitiesState().observe(getViewLifecycleOwner(), resource -> {
            latestFacilitiesResource = resource;
            renderFeed();
        });

        viewModel.getGuestBookingsState().observe(getViewLifecycleOwner(), resource -> {
            latestGuestResource = resource;
            renderFeed();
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

    private void renderFeed() {
        if (binding == null) {
            return;
        }
        String filter = getSelectedFilter();
        boolean includeFacilities = !FILTER_GUEST_ROOM.equals(filter);
        boolean includeGuests = filter == null || FILTER_GUEST_ROOM.equals(filter);

        boolean loading = (includeFacilities && latestFacilitiesResource != null
                && latestFacilitiesResource.getStatus() == Resource.Status.LOADING)
                || (includeGuests && latestGuestResource != null
                && latestGuestResource.getStatus() == Resource.Status.LOADING);

        List<UtilityFeedAdapter.UtilityFeedItem> items = new ArrayList<>();
        if (includeFacilities && latestFacilitiesResource != null
                && latestFacilitiesResource.getStatus() == Resource.Status.SUCCESS
                && latestFacilitiesResource.getData() != null) {
            for (FacilityAppointment appt : latestFacilitiesResource.getData()) {
                items.add(UtilityFeedAdapter.UtilityFeedItem.forFacility(appt));
            }
        }
        if (includeGuests && latestGuestResource != null
                && latestGuestResource.getStatus() == Resource.Status.SUCCESS
                && latestGuestResource.getData() != null) {
            for (GuestRoomBooking booking : latestGuestResource.getData()) {
                if (!TextUtils.isEmpty(selectedDate)
                        && !selectedDate.equals(booking.getBookingDate())) {
                    continue;
                }
                items.add(UtilityFeedAdapter.UtilityFeedItem.forGuestBooking(booking));
            }
        }

        boolean hasOnlyErrors = items.isEmpty() && !loading
                && (!includeFacilities || (latestFacilitiesResource != null
                && latestFacilitiesResource.getStatus() == Resource.Status.ERROR))
                && (!includeGuests || (latestGuestResource != null
                && latestGuestResource.getStatus() == Resource.Status.ERROR));

        if (loading && items.isEmpty()) {
            binding.pbFacilitiesLoading.setVisibility(View.VISIBLE);
            binding.tvFacilitiesEmpty.setVisibility(View.GONE);
            return;
        }

        binding.pbFacilitiesLoading.setVisibility(View.GONE);
        adapter.submitList(items);

        if (hasOnlyErrors) {
            String errMsg = includeFacilities && latestFacilitiesResource != null
                    ? latestFacilitiesResource.getMessage()
                    : (latestGuestResource != null ? latestGuestResource.getMessage() : null);
            binding.tvFacilitiesEmpty.setText(Constants.ERR_PERMISSION_DENIED.equals(errMsg)
                    ? R.string.bkg_error_load_permission : R.string.bkg_error_load);
            binding.tvFacilitiesEmpty.setVisibility(View.VISIBLE);
        } else {
            binding.tvFacilitiesEmpty.setText(FILTER_GUEST_ROOM.equals(filter)
                    ? R.string.bkg_empty_guest_rooms : R.string.bkg_empty_facilities);
            binding.tvFacilitiesEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        }

        if (BookingSampleStore.consumeFallbackNotice()) {
            Toast.makeText(requireContext(),
                    "Firestore chưa mở quyền Tiện ích — đang hiển thị dữ liệu mẫu cục bộ.",
                    Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
