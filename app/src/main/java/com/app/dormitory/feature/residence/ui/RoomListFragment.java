package com.app.dormitory.feature.residence.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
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
import com.app.dormitory.databinding.ResFragmentRoomListBinding;
import com.app.dormitory.feature.residence.ui.adapter.RoomAdapter;
import com.app.dormitory.feature.residence.viewmodel.ResidenceViewModel;
import com.app.dormitory.model.Room;

import java.util.Collections;
import java.util.List;

public class RoomListFragment extends Fragment {

    private ResFragmentRoomListBinding binding;
    private ResidenceViewModel viewModel;
    private RoomAdapter adapter;

    @Nullable
    private String selectedType = null;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = ResFragmentRoomListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(ResidenceViewModel.class);

        adapter = new RoomAdapter(room ->
                Toast.makeText(requireContext(),
                        "Phòng " + room.getRoomId() + " (" + room.getCurrentCount() + "/" + room.getCapacity() + ")",
                        Toast.LENGTH_SHORT).show());
        binding.rvRooms.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvRooms.setAdapter(adapter);

        if (Constants.ROLE_ADMIN.equals(SessionManager.getInstance().getRole())) {
            binding.fabAddRoom.setVisibility(View.VISIBLE);
            binding.fabAddRoom.setOnClickListener(v ->
                    new AddRoomDialogFragment().show(getChildFragmentManager(), "add_room"));
        } else {
            binding.fabAddRoom.setVisibility(View.GONE);
        }

        binding.chipGroupRoomType.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            if (id == R.id.chip_room_6) {
                selectedType = Constants.ROOM_TYPE_6_STUDENTS;
            } else if (id == R.id.chip_room_8) {
                selectedType = Constants.ROOM_TYPE_8_STUDENTS;
            } else if (id == R.id.chip_room_service_4) {
                selectedType = Constants.ROOM_TYPE_SERVICE_4;
            } else if (id == R.id.chip_room_guest) {
                selectedType = Constants.ROOM_TYPE_GUEST;
            } else {
                selectedType = null;
            }
            reloadRooms();
        });

        binding.switchAvailableOnly.setOnCheckedChangeListener((buttonView, isChecked) -> reloadRooms());
        binding.etFilterWing.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                reloadRooms();
                return true;
            }
            return false;
        });
        binding.etFilterWing.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                reloadRooms();
            }
        });

        observeRooms();
        reloadRooms();
    }

    private void reloadRooms() {
        String wing = binding.etFilterWing.getText() != null
                ? binding.etFilterWing.getText().toString().trim() : "";
        boolean availableOnly = binding.switchAvailableOnly.isChecked();
        viewModel.loadRooms(wing.isEmpty() ? null : wing, selectedType, availableOnly);
    }

    private void observeRooms() {
        viewModel.getRoomsState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbRoomsLoading.setVisibility(View.VISIBLE);
                binding.tvRoomsEmpty.setVisibility(View.GONE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbRoomsLoading.setVisibility(View.GONE);
                List<Room> list = resource.getData() != null
                        ? resource.getData() : Collections.emptyList();
                adapter.submitList(list);
                binding.tvRoomsEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbRoomsLoading.setVisibility(View.GONE);
                String msg = Constants.ERR_FAILED_PRECONDITION.equals(resource.getMessage())
                        ? "Thiếu Composite Index Firestore (wing + type + roomId)."
                        : (resource.getMessage() != null ? resource.getMessage() : "Không thể tải danh sách phòng.");
                Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
