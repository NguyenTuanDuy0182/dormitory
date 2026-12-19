package com.app.dormitory.feature.booking.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.BkgFragmentGuestRoomListBinding;
import com.app.dormitory.feature.booking.data.BookingSampleStore;
import com.app.dormitory.feature.booking.ui.adapter.GuestRoomAdapter;
import com.app.dormitory.feature.booking.viewmodel.BookingViewModel;
import com.app.dormitory.model.GuestRoomBooking;

import java.util.Collections;
import java.util.List;

public class GuestRoomListFragment extends Fragment {

    private static final String KEY_SELECTED_STATUS = "key_selected_status";
    private static final String TAG_APPROVE_GUEST = "approve_guest";
    private static final String TAG_ALLOCATE_GUEST = "allocate_guest";

    private BkgFragmentGuestRoomListBinding binding;
    private BookingViewModel viewModel;
    private GuestRoomAdapter adapter;

    @Nullable
    private String selectedStatus = null;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = BkgFragmentGuestRoomListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (savedInstanceState != null) {
            selectedStatus = savedInstanceState.getString(KEY_SELECTED_STATUS);
        }

        viewModel = new ViewModelProvider(this).get(BookingViewModel.class);

        adapter = new GuestRoomAdapter(new GuestRoomAdapter.OnGuestBookingActionListener() {
            @Override
            public void onItemClick(@NonNull GuestRoomBooking booking) {
                Intent intent = new Intent(requireContext(), GuestBookingDetailActivity.class);
                intent.putExtra(GuestBookingDetailActivity.EXTRA_BOOKING_ID, booking.getBookingId());
                startActivity(intent);
            }

            @Override
            public void onReview(@NonNull GuestRoomBooking booking) {
                if (getChildFragmentManager().findFragmentByTag(TAG_APPROVE_GUEST) != null) {
                    return;
                }
                String summary = buildBookingSummary(booking);
                ApproveGuestDialogFragment.newInstance(booking.getBookingId(), summary)
                        .show(getChildFragmentManager(), TAG_APPROVE_GUEST);
            }

            @Override
            public void onAllocate(@NonNull GuestRoomBooking booking) {
                if (getChildFragmentManager().findFragmentByTag(TAG_ALLOCATE_GUEST) != null) {
                    return;
                }
                AllocateGuestDialogFragment.newInstance(
                        booking.getBookingId(), booking.getRequestedRoomId())
                        .show(getChildFragmentManager(), TAG_ALLOCATE_GUEST);
            }
        });
        binding.rvGuestBookings.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvGuestBookings.setAdapter(adapter);

        binding.fabBookGuestRoom
                .setOnClickListener(v -> startActivity(new Intent(requireContext(), BookGuestRoomActivity.class)));
        binding.btnRetryGuest.setOnClickListener(v -> reloadGuestBookings());

        restoreSelectedStatusChip();
        binding.chipGroupGuestStatus.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            if (id == R.id.chip_guest_pending) {
                selectedStatus = Constants.STATUS_PENDING;
            } else if (id == R.id.chip_guest_approved) {
                selectedStatus = Constants.STATUS_APPROVED;
            } else if (id == R.id.chip_guest_allocated) {
                selectedStatus = Constants.STATUS_ALLOCATED;
            } else if (id == R.id.chip_guest_rejected) {
                selectedStatus = Constants.STATUS_REJECTED;
            } else {
                selectedStatus = null;
            }
            reloadGuestBookings();
        });

        observeViewModel();
        reloadGuestBookings();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_SELECTED_STATUS, selectedStatus);
    }

    private void restoreSelectedStatusChip() {
        int chipId;
        if (Constants.STATUS_PENDING.equals(selectedStatus)) {
            chipId = R.id.chip_guest_pending;
        } else if (Constants.STATUS_APPROVED.equals(selectedStatus)) {
            chipId = R.id.chip_guest_approved;
        } else if (Constants.STATUS_ALLOCATED.equals(selectedStatus)) {
            chipId = R.id.chip_guest_allocated;
        } else if (Constants.STATUS_REJECTED.equals(selectedStatus)) {
            chipId = R.id.chip_guest_rejected;
        } else {
            chipId = R.id.chip_guest_all;
        }
        binding.chipGroupGuestStatus.check(chipId);
    }

    @NonNull
    private String buildBookingSummary(@NonNull GuestRoomBooking booking) {
        String dash = getString(R.string.bkg_placeholder_dash);
        String dateLine = getString(
                R.string.bkg_fmt_guest_date,
                !TextUtils.isEmpty(booking.getBookingDate()) ? booking.getBookingDate() : dash,
                booking.getDuration());
        String requesterId = !TextUtils.isEmpty(booking.getRequesterId()) ? booking.getRequesterId() : dash;
        String requesterDisplay = !TextUtils.isEmpty(booking.getRequesterName())
                ? getString(R.string.bkg_fmt_student_meta, booking.getRequesterName(), requesterId)
                : requesterId;
        String requesterLine = getString(R.string.bkg_fmt_guest_requester, requesterDisplay);
        return dateLine + "\n" + requesterLine;
    }

    private void reloadGuestBookings() {
        SessionManager session = SessionManager.getInstance();
        String requesterId = null;
        if (Constants.ROLE_STUDENT.equals(session.getRole())) {
            requesterId = !TextUtils.isEmpty(session.getProfileId())
                    ? session.getProfileId()
                    : session.getUid();
        }
        viewModel.loadGuestBookings(selectedStatus, requesterId);
    }

    private void observeViewModel() {
        viewModel.getGuestBookingsState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbGuestLoading.setVisibility(View.VISIBLE);
                binding.layoutGuestError.setVisibility(View.GONE);
                binding.tvGuestEmpty.setVisibility(View.GONE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbGuestLoading.setVisibility(View.GONE);
                binding.layoutGuestError.setVisibility(View.GONE);
                List<GuestRoomBooking> list = resource.getData() != null
                        ? resource.getData()
                        : Collections.emptyList();
                adapter.submitList(list);
                binding.tvGuestEmpty.setText(R.string.bkg_empty_guest_rooms);
                binding.tvGuestEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                if (BookingSampleStore.consumeFallbackNotice()) {
                    Toast.makeText(requireContext(),
                            "Firestore chưa mở quyền Phòng khách — đang hiển thị dữ liệu mẫu cục bộ.",
                            Toast.LENGTH_LONG).show();
                }
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbGuestLoading.setVisibility(View.GONE);
                binding.layoutGuestError.setVisibility(View.VISIBLE);
                binding.tvGuestError.setText(
                        BookingUiHelper.mapErrorMessage(requireContext(), resource.getMessage(), true));
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
