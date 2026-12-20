package com.app.dormitory.feature.booking.ui;

import android.content.Intent;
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
import com.app.dormitory.databinding.BkgFragmentGuestRoomListBinding;
import com.app.dormitory.feature.booking.data.BookingSampleStore;
import com.app.dormitory.feature.booking.ui.adapter.GuestRoomAdapter;
import com.app.dormitory.feature.booking.viewmodel.BookingViewModel;
import com.app.dormitory.model.GuestRoomBooking;

import java.util.Collections;
import java.util.List;

public class GuestRoomListFragment extends Fragment {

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
                ApproveGuestDialogFragment.newInstance(booking.getBookingId())
                        .show(getChildFragmentManager(), "approve_guest");
            }

            @Override
            public void onAllocate(@NonNull GuestRoomBooking booking) {
                AllocateGuestDialogFragment.newInstance(booking.getBookingId())
                        .show(getChildFragmentManager(), "allocate_guest");
            }
        });
        binding.rvGuestBookings.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvGuestBookings.setAdapter(adapter);

        boolean isAdmin = Constants.ROLE_ADMIN.equals(SessionManager.getInstance().getRole());
        binding.fabBookGuestRoom.setVisibility(isAdmin ? View.GONE : View.VISIBLE);
        binding.fabBookGuestRoom.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), BookGuestRoomActivity.class)));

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

    private void reloadGuestBookings() {
        SessionManager session = SessionManager.getInstance();
        String requesterId = null;
        if (Constants.ROLE_STUDENT.equals(session.getRole())) {
            requesterId = !TextUtils.isEmpty(session.getProfileId())
                    ? session.getProfileId() : session.getUid();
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
                binding.tvGuestEmpty.setVisibility(View.GONE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbGuestLoading.setVisibility(View.GONE);
                List<GuestRoomBooking> list = resource.getData() != null
                        ? resource.getData() : Collections.emptyList();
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
                adapter.submitList(Collections.emptyList());
                binding.tvGuestEmpty.setText(Constants.ERR_PERMISSION_DENIED.equals(resource.getMessage())
                        ? R.string.bkg_error_load_permission : R.string.bkg_error_load);
                binding.tvGuestEmpty.setVisibility(View.VISIBLE);
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
