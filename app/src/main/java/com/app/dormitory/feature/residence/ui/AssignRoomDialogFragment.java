package com.app.dormitory.feature.residence.ui;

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
import com.app.dormitory.databinding.ResDialogAssignRoomBinding;
import com.app.dormitory.feature.residence.viewmodel.ResidenceViewModel;
import com.app.dormitory.model.Room;

import java.util.ArrayList;
import java.util.List;

public class AssignRoomDialogFragment extends DialogFragment {

    public static final String REQUEST_KEY = "assign_room_result";
    private static final String ARG_STUDENT_ID = "arg_student_id";

    private ResDialogAssignRoomBinding binding;
    private ResidenceViewModel viewModel;
    private final List<Room> availableRooms = new ArrayList<>();
    @Nullable
    private String selectedRoomId;

    public static AssignRoomDialogFragment newInstance(@NonNull String studentId) {
        AssignRoomDialogFragment fragment = new AssignRoomDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_STUDENT_ID, studentId);
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        binding = ResDialogAssignRoomBinding.inflate(getLayoutInflater());
        viewModel = new ViewModelProvider(this).get(ResidenceViewModel.class);

        String studentId = getArguments() != null ? getArguments().getString(ARG_STUDENT_ID) : "";

        binding.actvAssignRoom.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < availableRooms.size()) {
                selectedRoomId = availableRooms.get(position).getRoomId();
            }
        });

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.res_title_assign_room)
                .setView(binding.getRoot())
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.res_btn_confirm_assign, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    if (TextUtils.isEmpty(selectedRoomId)) {
                        Toast.makeText(requireContext(), "Vui lòng chọn phòng còn chỗ.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    viewModel.allocateRoom(studentId, selectedRoomId);
                }));

        viewModel.getRoomsState().observe(this, resource -> {
            if (resource == null || binding == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS && resource.getData() != null) {
                availableRooms.clear();
                List<String> labels = new ArrayList<>();
                for (Room room : resource.getData()) {
                    if (!Constants.ROOM_TYPE_GUEST.equals(room.getType())) {
                        availableRooms.add(room);
                        labels.add(room.getRoomId() + " (Dãy " + room.getWing()
                                + " • " + room.getCurrentCount() + "/" + room.getCapacity() + ")");
                    }
                }
                ArrayAdapter<String> adapter = new ArrayAdapter<>(
                        requireContext(), android.R.layout.simple_dropdown_item_1line, labels);
                binding.actvAssignRoom.setAdapter(adapter);
            }
        });

        viewModel.getAllocateRoomEvent().observe(this, resource -> {
            if (resource == null || binding == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbAssignRoom.setVisibility(View.VISIBLE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbAssignRoom.setVisibility(View.GONE);
                viewModel.consumeAllocateRoomEvent();
                Toast.makeText(requireContext(), "Xếp phòng thành công", Toast.LENGTH_SHORT).show();
                getParentFragmentManager().setFragmentResult(REQUEST_KEY, new Bundle());
                dismiss();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbAssignRoom.setVisibility(View.GONE);
                viewModel.consumeAllocateRoomEvent();
                Toast.makeText(requireContext(), mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });

        viewModel.loadRooms(null, null, true);
        return dialog;
    }

    @NonNull
    private String mapError(@Nullable String code) {
        if (Constants.ERR_ROOM_FULL.equals(code)) {
            return "Phòng đích đã đầy hoặc không thể xếp ở.";
        }
        if (Constants.ERR_SAME_ROOM.equals(code)) {
            return "Sinh viên hiện đang ở chính phòng này.";
        }
        if (Constants.ERR_NOT_FOUND.equals(code)) {
            return "Không tìm thấy sinh viên hoặc phòng.";
        }
        return code != null ? code : "Không thể xếp phòng.";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
