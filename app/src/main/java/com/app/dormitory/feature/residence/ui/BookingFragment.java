package com.app.dormitory.feature.residence.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupMenu;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.MainActivity;
import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.databinding.ResFragmentBookingBinding;
import com.app.dormitory.databinding.ResItemRoomCardBinding;
import com.app.dormitory.feature.residence.viewmodel.ResidenceViewModel;
import com.app.dormitory.model.Room;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

public class BookingFragment extends Fragment {

    private static final String BUILDING_KEY = "building";
    private static final String TYPE_KEY = "type";
    private static final List<String> BUILDINGS = Arrays.asList(
            "D02", "D03", "D04", "D05", "D06",
            "B01", "B02", "B03", "B04", "B05",
            "C01", "C02", "C03", "C04", "C05", "C06",
            "BA1", "BA2", "BA3", "BA4", "BA5", "E01", "E02", "E03", "E04"
    );

    private static final List<String> ROOM_TYPES = Arrays.asList(
            null, Constants.ROOM_TYPE_6_STUDENTS, Constants.ROOM_TYPE_8_STUDENTS,
            Constants.ROOM_TYPE_SERVICE_4
    );
    private static final List<Integer> ROOM_LABELS = Arrays.asList(
            R.string.res_filter_all, R.string.res_room_type_6, R.string.res_room_type_8,
            R.string.res_room_type_service_4
    );

    private ResFragmentBookingBinding binding;
    private ResidenceViewModel model;
    private String selectedBuilding = "D02";
    private String selectedType;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup parent,
                             @Nullable Bundle state) {
        binding = ResFragmentBookingBinding.inflate(inflater, parent, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        if (state != null) {
            selectedBuilding = state.getString(BUILDING_KEY, "D02");
            selectedType = state.getString(TYPE_KEY);
        }
        model = new ViewModelProvider(this).get(ResidenceViewModel.class);
        binding.btnBackBooking.setOnClickListener(button -> {
            if (getActivity() instanceof MainActivity main) {
                main.selectTab(MainActivity.TAB_HOME);
            }
        });
        binding.btnMenuBooking.setOnClickListener(this::showQuickMenu);
        binding.dormMapView.setOnBuildingSelectedListener(this::selectBuilding);
        setupDropdown(binding.dropdownBuilding, BUILDINGS, this::selectBuilding);

        List<String> types = new ArrayList<>();
        for (int label : ROOM_LABELS) {
            types.add(getString(label));
        }
        setupDropdown(binding.dropdownRoomType, types, selected -> {
            selectedType = ROOM_TYPES.get(types.indexOf(selected));
            syncLabels();
            loadRooms();
        });

        syncLabels();
        model.getRoomsState().observe(getViewLifecycleOwner(), this::renderRooms);
        if (!isHidden()) {
            loadRooms();
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(BUILDING_KEY, selectedBuilding);
        state.putString(TYPE_KEY, selectedType);
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (binding == null || model == null) {
            return;
        }
        if (hidden) {
            model.stopRooms();
        } else {
            loadRooms();
        }
    }

    @Override
    public void onDestroyView() {
        model.stopRooms();
        binding.dormMapView.setOnBuildingSelectedListener(null);
        binding = null;
        super.onDestroyView();
    }

    private void syncLabels() {
        binding.dormMapView.setSelectedBuilding(selectedBuilding);
        binding.tvBuilding.setText(selectedBuilding);
        binding.tvRoomType.setText(roomTypeLabel(selectedType));
    }

    private void selectBuilding(String building) {
        selectedBuilding = building;
        syncLabels();
        loadRooms();
    }

    private void loadRooms() {
        model.loadRooms(selectedBuilding, selectedType, true);
    }

    private void setupDropdown(View anchor, List<String> values, Consumer<String> onSelected) {
        anchor.setOnClickListener(view -> {
            PopupMenu popup = new PopupMenu(requireContext(), anchor);
            for (int index = 0; index < values.size(); index++) {
                popup.getMenu().add(0, index, index, values.get(index));
            }
            popup.setOnMenuItemClickListener(item -> {
                onSelected.accept(values.get(item.getItemId()));
                return true;
            });
            popup.show();
        });
    }

    private void showQuickMenu(View anchor) {
        PopupMenu popup = new PopupMenu(requireContext(), anchor);
        popup.getMenu().add(0, 0, 0, R.string.res_title_rooms);
        popup.getMenu().add(0, 1, 1, R.string.title_profile);
        popup.setOnMenuItemClickListener(item -> {
            if (getActivity() instanceof MainActivity main) {
                if (item.getItemId() == 0) {
                    main.openRooms();
                } else {
                    main.selectTab(MainActivity.TAB_PROFILE);
                }
            }
            return true;
        });
        popup.show();
    }

    private String roomTypeLabel(String type) {
        int index = ROOM_TYPES.indexOf(type);
        return index < 0 ? type : getString(ROOM_LABELS.get(index));
    }

    private void renderRooms(Resource<List<Room>> result) {
        binding.roomsListContainer.removeAllViews();
        if (result.getStatus() == Resource.Status.LOADING) {
            binding.tvFloorTab.setText(R.string.res_rooms_map_loading);
            return;
        }
        if (result.getStatus() == Resource.Status.ERROR) {
            int message = Constants.ERR_FAILED_PRECONDITION.equals(result.getMessage())
                    ? R.string.res_rooms_map_index : R.string.res_rooms_map_error;
            binding.tvFloorTab.setText(message);
            return;
        }
        List<Room> rooms = result.getData();
        if (rooms != null) {
            List<Room> residenceRooms = new ArrayList<>();
            for (Room room : rooms) {
                if (!Constants.ROOM_TYPE_GUEST.equals(room.getType())) {
                    residenceRooms.add(room);
                }
            }
            rooms = residenceRooms;
        }
        if (rooms == null || rooms.isEmpty()) {
            binding.tvFloorTab.setText(R.string.res_empty_rooms);
            return;
        }

        binding.tvFloorTab.setText(getString(R.string.res_rooms_map_count, rooms.size()));
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (Room room : rooms) {
            ResItemRoomCardBinding card = ResItemRoomCardBinding.inflate(inflater, binding.roomsListContainer, false);
            int available = room.getCapacity() - room.getCurrentCount();
            card.tvRoomCode.setText(room.getRoomId());
            card.tvRoomSubtitle.setText(roomTypeLabel(room.getType()));
            card.btnRoomStatus.setText(getString(R.string.res_rooms_map_status, available));
            card.btnRoomStatus.setOnClickListener(view -> new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(room.getRoomId())
                    .setMessage(getString(R.string.res_room_map_detail, available, room.getCapacity()))
                    .setPositiveButton(android.R.string.ok, null)
                    .show());
            binding.roomsListContainer.addView(card.getRoot());
        }
    }
}
