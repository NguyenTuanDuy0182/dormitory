package com.app.dormitory.feature.booking.ui;

import android.app.Dialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.databinding.BkgDialogAllocateGuestBinding;
import com.app.dormitory.feature.booking.viewmodel.BookingViewModel;
import com.app.dormitory.model.Room;

import java.util.ArrayList;
import java.util.List;

public class AllocateGuestDialogFragment extends DialogFragment {

    private static final String ARG_BOOKING_ID = "arg_booking_id";

    private BkgDialogAllocateGuestBinding binding;
    private BookingViewModel viewModel;
    private final List<Room> guestRooms = new ArrayList<>();
    @Nullable
    private String selectedRoomId;

    public static AllocateGuestDialogFragment newInstance(@NonNull String bookingId) {
        AllocateGuestDialogFragment fragment = new AllocateGuestDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_BOOKING_ID, bookingId);
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        binding = BkgDialogAllocateGuestBinding.inflate(getLayoutInflater());
        viewModel = new ViewModelProvider(this).get(BookingViewModel.class);

        String bookingId = getArguments() != null ? getArguments().getString(ARG_BOOKING_ID, "") : "";

        binding.actvAllocateGuestRoom.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < guestRooms.size()) {
                selectedRoomId = guestRooms.get(position).getRoomId();
            }
        });

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.bkg_title_allocate_guest)
                .setView(binding.getRoot())
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.bkg_btn_confirm_allocate, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    if (TextUtils.isEmpty(selectedRoomId)) {
                        Toast.makeText(requireContext(), "Vui lòng chọn phòng khách đang trống.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    viewModel.allocateGuestRoom(bookingId, selectedRoomId);
                }));

        viewModel.getVacantGuestRoomsState().observe(this, resource -> {
            if (resource == null || binding == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS && resource.getData() != null) {
                guestRooms.clear();
                List<String> labels = new ArrayList<>();
                for (Room room : resource.getData()) {
                    guestRooms.add(room);
                    labels.add(room.getRoomId() + " (Dãy " + room.getWing() + ")");
                }
                ArrayAdapter<String> adapter = new ArrayAdapter<>(
                        requireContext(), android.R.layout.simple_dropdown_item_1line, labels);
                binding.actvAllocateGuestRoom.setAdapter(adapter);
                if (guestRooms.isEmpty()) {
                    Toast.makeText(requireContext(), "Hiện chưa có phòng khách (GUEST) trống.", Toast.LENGTH_SHORT).show();
                }
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                Toast.makeText(requireContext(),
                        resource.getMessage() != null ? resource.getMessage() : "Không thể tải phòng khách trống.",
                        Toast.LENGTH_SHORT).show();
            }
        });

        viewModel.getAllocateGuestEvent().observe(this, resource -> {
            if (resource == null || binding == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbAllocateGuest.setVisibility(View.VISIBLE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbAllocateGuest.setVisibility(View.GONE);
                viewModel.consumeAllocateGuestEvent();
                Toast.makeText(requireContext(), "Cấp phòng khách thành công", Toast.LENGTH_SHORT).show();
                dismiss();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbAllocateGuest.setVisibility(View.GONE);
                viewModel.consumeAllocateGuestEvent();
                Toast.makeText(requireContext(), mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });

        viewModel.loadVacantGuestRooms();
        return dialog;
    }

    @NonNull
    private String mapError(@Nullable String code) {
        if (Constants.ERR_BOOKING_NOT_APPROVED.equals(code)) {
            return "Đơn phải được duyệt trước khi cấp phòng.";
        }
        if (Constants.ERR_GUEST_ROOM_UNAVAILABLE.equals(code)) {
            return "Phòng không phải loại GUEST hoặc đã kín.";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Chỉ Warden hoặc Admin được phép cấp phòng khách.";
        }
        return code != null ? code : "Không thể cấp phòng khách.";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
