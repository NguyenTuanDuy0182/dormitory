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
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class AssignRoomDialogFragment extends DialogFragment {

    public static final String REQUEST_KEY = "assign_room_result";
    private static final String ARG_STUDENT_ID = "arg_student_id";

    private ResDialogAssignRoomBinding binding;
    private ResidenceViewModel viewModel;
    private final List<Room> availableRooms = new ArrayList<>();
    @NonNull
    private List<Room> latestRooms = Collections.emptyList();
    @NonNull
    private Map<String, List<Long>> pendingRoomExpirations = Collections.emptyMap();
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
                latestRooms = resource.getData();
                refreshRoomDropdown();
            }
        });

        viewModel.getPendingRoomExpirationsState().observe(this, expirations -> {
            pendingRoomExpirations = expirations != null ? expirations : Collections.emptyMap();
            if (binding != null && !latestRooms.isEmpty()) {
                refreshRoomDropdown();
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
                boolean createdPendingInvoice = Boolean.TRUE.equals(resource.getData());
                viewModel.consumeAllocateRoomEvent();
                Toast.makeText(
                        requireContext(),
                        createdPendingInvoice
                                ? "Đã tạo hóa đơn tiền phòng 12 tháng. Sinh viên sẽ vào phòng sau khi thanh toán."
                                : "Chuyển phòng thành công",
                        createdPendingInvoice ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT
                ).show();
                getParentFragmentManager().setFragmentResult(REQUEST_KEY, new Bundle());
                dismiss();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbAssignRoom.setVisibility(View.GONE);
                viewModel.consumeAllocateRoomEvent();
                Toast.makeText(requireContext(), mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });

        viewModel.loadRooms(null, null, true);
        viewModel.loadPendingRoomBookingCounts();
        return dialog;
    }

    private void refreshRoomDropdown() {
        if (binding == null || !isAdded()) {
            return;
        }
        long now = System.currentTimeMillis();
        availableRooms.clear();
        List<String> labels = new ArrayList<>();
        boolean selectedStillAvailable = false;

        for (Room room : latestRooms) {
            if (Constants.ROOM_TYPE_GUEST.equals(room.getType())) {
                continue;
            }
            int activePending = countActivePending(room.getRoomId(), now);
            int usedSlots = room.getCurrentCount() + activePending;
            if (usedSlots >= room.getCapacity()) {
                continue;
            }
            availableRooms.add(room);
            if (room.getRoomId().equals(selectedRoomId)) {
                selectedStillAvailable = true;
            }
            String pendingSuffix = activePending > 0 ? " • " + activePending + " chờ TT" : "";
            labels.add(room.getRoomId() + " (Dãy " + room.getWing()
                    + " • " + room.getCurrentCount() + "/" + room.getCapacity()
                    + pendingSuffix + ")");
        }
        if (!selectedStillAvailable) {
            selectedRoomId = null;
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_dropdown_item_1line, labels);
        binding.actvAssignRoom.setAdapter(adapter);
    }

    private int countActivePending(@Nullable String roomId, long now) {
        if (TextUtils.isEmpty(roomId)) {
            return 0;
        }
        List<Long> expirations = pendingRoomExpirations.get(roomId);
        if (expirations == null || expirations.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (Long exp : expirations) {
            if (exp != null && exp > now) {
                count++;
            }
        }
        return count;
    }

    @NonNull
    private String mapError(@Nullable String code) {
        if (Constants.ERR_ROOM_FULL.equals(code)) {
            return "Phòng đích đã đầy hoặc đang được giữ hết chỗ.";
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
        if (viewModel != null) {
            viewModel.stopRooms();
            viewModel.stopPendingRoomBookingCounts();
        }
        super.onDestroyView();
        binding = null;
    }
}
