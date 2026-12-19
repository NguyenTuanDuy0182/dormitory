package com.app.dormitory.feature.booking.ui;

import android.app.Dialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.R;
import com.app.dormitory.core.Resource;
import com.app.dormitory.databinding.BkgDialogAllocateGuestBinding;
import com.app.dormitory.feature.booking.viewmodel.BookingViewModel;
import com.app.dormitory.model.Room;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class AllocateGuestDialogFragment extends DialogFragment {

    private static final String ARG_BOOKING_ID = "arg_booking_id";
    private static final String ARG_PREFERRED_ROOM_ID = "arg_preferred_room_id";
    private static final String KEY_SELECTED_ROOM_ID = "key_selected_room_id";

    private BkgDialogAllocateGuestBinding binding;
    private BookingViewModel viewModel;
    @Nullable
    private AlertDialog alertDialog;
    private final List<Room> guestRooms = new ArrayList<>();
    @Nullable
    private String selectedRoomId;
    @Nullable
    private String preferredRoomId;
    private boolean isSubmitting = false;

    public static AllocateGuestDialogFragment newInstance(@NonNull String bookingId) {
        return newInstance(bookingId, null);
    }

    public static AllocateGuestDialogFragment newInstance(
            @NonNull String bookingId,
            @Nullable String preferredRoomId
    ) {
        AllocateGuestDialogFragment fragment = new AllocateGuestDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_BOOKING_ID, bookingId);
        args.putString(ARG_PREFERRED_ROOM_ID, preferredRoomId);
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        binding = BkgDialogAllocateGuestBinding.inflate(getLayoutInflater());
        viewModel = new ViewModelProvider(this).get(BookingViewModel.class);

        Bundle args = getArguments();
        String bookingId = args != null ? args.getString(ARG_BOOKING_ID, "") : "";
        preferredRoomId = args != null ? args.getString(ARG_PREFERRED_ROOM_ID) : null;
        if (savedInstanceState != null) {
            selectedRoomId = savedInstanceState.getString(KEY_SELECTED_ROOM_ID);
        }

        binding.actvAllocateGuestRoom.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < guestRooms.size()) {
                selectedRoomId = guestRooms.get(position).getRoomId();
                binding.tvAllocateGuestError.setVisibility(View.GONE);
            }
        });

        final AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.bkg_title_allocate_guest)
                .setView(binding.getRoot())
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.bkg_btn_confirm_allocate, null)
                .create();
        alertDialog = dialog;

        dialog.setOnShowListener(d -> {
            updateActionButtons();
            Button positiveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (positiveButton != null) {
                positiveButton.setOnClickListener(v -> {
                    if (TextUtils.isEmpty(selectedRoomId)) {
                        showError(getString(R.string.bkg_err_select_guest_room));
                        return;
                    }
                    binding.tvAllocateGuestError.setVisibility(View.GONE);
                    viewModel.allocateGuestRoom(bookingId, selectedRoomId);
                });
            }
        });

        viewModel.getVacantGuestRoomsState().observe(this, resource -> {
            if (resource == null || binding == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbAllocateGuest.setVisibility(View.VISIBLE);
                binding.tvAllocateNoRooms.setVisibility(View.GONE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS && resource.getData() != null) {
                binding.pbAllocateGuest.setVisibility(View.GONE);
                guestRooms.clear();
                List<String> labels = new ArrayList<>();
                String dash = getString(R.string.bkg_placeholder_dash);
                int matchedSelectedIndex = -1;
                int matchedPreferredIndex = -1;

                for (Room room : resource.getData()) {
                    guestRooms.add(room);
                    String wing = !TextUtils.isEmpty(room.getWing()) ? room.getWing() : dash;
                    labels.add(getString(R.string.bkg_fmt_room_option, room.getRoomId(), wing));
                    int idx = guestRooms.size() - 1;
                    if (!TextUtils.isEmpty(selectedRoomId)
                            && Objects.equals(selectedRoomId, room.getRoomId())) {
                        matchedSelectedIndex = idx;
                    }
                    if (!TextUtils.isEmpty(preferredRoomId)
                            && Objects.equals(preferredRoomId, room.getRoomId())) {
                        matchedPreferredIndex = idx;
                    }
                }

                ArrayAdapter<String> adapter = new ArrayAdapter<>(
                        requireContext(), android.R.layout.simple_dropdown_item_1line, labels);
                binding.actvAllocateGuestRoom.setAdapter(adapter);

                if (guestRooms.isEmpty()) {
                    selectedRoomId = null;
                    binding.actvAllocateGuestRoom.setText("", false);
                    binding.tvAllocateNoRooms.setVisibility(View.VISIBLE);
                } else {
                    binding.tvAllocateNoRooms.setVisibility(View.GONE);
                    if (matchedSelectedIndex >= 0) {
                        selectedRoomId = guestRooms.get(matchedSelectedIndex).getRoomId();
                        binding.actvAllocateGuestRoom.setText(labels.get(matchedSelectedIndex), false);
                    } else if (matchedPreferredIndex >= 0) {
                        selectedRoomId = guestRooms.get(matchedPreferredIndex).getRoomId();
                        binding.actvAllocateGuestRoom.setText(labels.get(matchedPreferredIndex), false);
                    } else {
                        selectedRoomId = null;
                        binding.actvAllocateGuestRoom.setText("", false);
                    }
                }
                updateActionButtons();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbAllocateGuest.setVisibility(View.GONE);
                showError(BookingUiHelper.mapErrorMessage(requireContext(), resource.getMessage(), true));
                updateActionButtons();
            }
        });

        viewModel.getAllocateGuestEvent().observe(this, resource -> {
            if (resource == null || binding == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.tvAllocateGuestError.setVisibility(View.GONE);
                setSubmitting(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setSubmitting(false);
                viewModel.consumeAllocateGuestEvent();
                Toast.makeText(requireContext(), R.string.bkg_msg_guest_allocated, Toast.LENGTH_SHORT).show();
                dismiss();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setSubmitting(false);
                viewModel.consumeAllocateGuestEvent();
                showError(BookingUiHelper.mapErrorMessage(requireContext(), resource.getMessage(), true));
            }
        });

        viewModel.loadVacantGuestRooms();
        return alertDialog;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_SELECTED_ROOM_ID, selectedRoomId);
    }

    private void showError(@NonNull String message) {
        if (binding != null) {
            binding.tvAllocateGuestError.setText(message);
            binding.tvAllocateGuestError.setVisibility(View.VISIBLE);
        }
    }

    private void setSubmitting(boolean submitting) {
        isSubmitting = submitting;
        if (binding != null) {
            binding.pbAllocateGuest.setVisibility(submitting ? View.VISIBLE : View.GONE);
            binding.actvAllocateGuestRoom.setEnabled(!submitting);
        }
        setCancelable(!submitting);
        updateActionButtons();
    }

    private void updateActionButtons() {
        if (alertDialog == null) {
            return;
        }
        Button pos = alertDialog.getButton(AlertDialog.BUTTON_POSITIVE);
        Button neg = alertDialog.getButton(AlertDialog.BUTTON_NEGATIVE);
        if (pos != null) {
            pos.setEnabled(!isSubmitting && !guestRooms.isEmpty());
        }
        if (neg != null) {
            neg.setEnabled(!isSubmitting);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        alertDialog = null;
        binding = null;
    }
}
