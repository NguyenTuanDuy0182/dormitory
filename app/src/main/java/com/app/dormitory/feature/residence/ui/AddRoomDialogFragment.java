package com.app.dormitory.feature.residence.ui;

import android.app.Dialog;
import android.os.Bundle;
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
import com.app.dormitory.databinding.ResDialogAddRoomBinding;
import com.app.dormitory.feature.residence.viewmodel.ResidenceViewModel;
import com.app.dormitory.model.Room;

public class AddRoomDialogFragment extends DialogFragment {

    private static final String[] ROOM_TYPE_CODES = {
            Constants.ROOM_TYPE_6_STUDENTS,
            Constants.ROOM_TYPE_8_STUDENTS,
            Constants.ROOM_TYPE_SERVICE_4,
            Constants.ROOM_TYPE_GUEST
    };
    private static final int[] DEFAULT_CAPACITIES = {6, 8, 4, 2};

    private ResDialogAddRoomBinding binding;
    private ResidenceViewModel viewModel;
    private String selectedTypeCode = Constants.ROOM_TYPE_6_STUDENTS;

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        binding = ResDialogAddRoomBinding.inflate(getLayoutInflater());
        viewModel = new ViewModelProvider(this).get(ResidenceViewModel.class);

        String[] roomTypeLabels = {
                getString(R.string.res_room_type_6),
                getString(R.string.res_room_type_8),
                getString(R.string.res_room_type_service_4),
                getString(R.string.res_room_type_guest)
        };
        ArrayAdapter<String> typeAdapter = new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_dropdown_item_1line, roomTypeLabels);
        binding.actvRoomType.setAdapter(typeAdapter);
        binding.actvRoomType.setText(roomTypeLabels[0], false);
        binding.etRoomCapacity.setText(String.valueOf(DEFAULT_CAPACITIES[0]));

        binding.actvRoomType.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < ROOM_TYPE_CODES.length) {
                selectedTypeCode = ROOM_TYPE_CODES[position];
                binding.etRoomCapacity.setText(String.valueOf(DEFAULT_CAPACITIES[position]));
            }
        });

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.res_title_add_room)
                .setView(binding.getRoot())
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.res_btn_add_room, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> submitRoom()));

        viewModel.getCreateRoomEvent().observe(this, resource -> {
            if (resource == null || binding == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbAddRoom.setVisibility(View.VISIBLE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbAddRoom.setVisibility(View.GONE);
                viewModel.consumeCreateRoomEvent();
                Toast.makeText(requireContext(), "Đã thêm phòng mới", Toast.LENGTH_SHORT).show();
                dismiss();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbAddRoom.setVisibility(View.GONE);
                viewModel.consumeCreateRoomEvent();
                Toast.makeText(requireContext(), mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });

        return dialog;
    }

    private void submitRoom() {
        String roomId = binding.etRoomId.getText() != null
                ? binding.etRoomId.getText().toString().trim() : "";
        String wing = binding.etRoomWing.getText() != null
                ? binding.etRoomWing.getText().toString().trim() : "";
        String capStr = binding.etRoomCapacity.getText() != null
                ? binding.etRoomCapacity.getText().toString().trim() : "";

        int capacity;
        try {
            capacity = Integer.parseInt(capStr);
        } catch (NumberFormatException ex) {
            capacity = 0;
        }

        Room room = new Room(roomId, wing, selectedTypeCode, capacity, 0, Constants.ROOM_STATUS_VACANT);
        viewModel.createRoom(room);
    }

    @NonNull
    private String mapError(@Nullable String code) {
        if (Constants.ERR_DUPLICATE_ROOM_ID.equals(code)) {
            return "Mã phòng đã tồn tại.";
        }
        if (Constants.ERR_INVALID_CAPACITY.equals(code)) {
            return "Sức chứa phải từ 1 đến 8 giường.";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Chỉ Admin được phép tạo phòng mới.";
        }
        return code != null ? code : "Không thể tạo phòng.";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
