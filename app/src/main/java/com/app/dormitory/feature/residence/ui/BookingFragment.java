package com.app.dormitory.feature.residence.ui;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.MainActivity;
import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.FormatUtils;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.ResFragmentBookingBinding;
import com.app.dormitory.databinding.ResItemRoomCardBinding;
import com.app.dormitory.feature.finance.ui.FeeDetailActivity;
import com.app.dormitory.feature.residence.data.ResidenceRepository;
import com.app.dormitory.feature.residence.viewmodel.ResidenceViewModel;
import com.app.dormitory.model.Room;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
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
    private boolean isStudentRole;
    @Nullable
    private String currentStudentRoomId;
    private boolean isBooking;
    @Nullable
    private String pendingBookingRoomId;
    @Nullable
    private Resource<List<Room>> lastRoomsResult;
    @NonNull
    private Map<String, List<Long>> pendingRoomExpirations = Collections.emptyMap();
    private final Handler pendingRefreshHandler = new Handler(Looper.getMainLooper());
    private final Runnable pendingRefreshRunnable = () -> {
        if (binding != null && lastRoomsResult != null) {
            renderRooms(lastRoomsResult);
        }
    };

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
        isStudentRole = Constants.ROLE_STUDENT.equals(SessionManager.getInstance().getRole());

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
        model.getRoomsState().observe(getViewLifecycleOwner(), result -> {
            lastRoomsResult = result;
            renderRooms(result);
        });
        model.getPendingRoomExpirationsState().observe(getViewLifecycleOwner(), expirations -> {
            pendingRoomExpirations = expirations != null ? expirations : Collections.emptyMap();
            if (lastRoomsResult != null) {
                renderRooms(lastRoomsResult);
            }
        });
        observeStudentAndBookingEvents();
        if (!isHidden()) {
            loadRooms();
            model.loadPendingRoomBookingCounts();
            loadCurrentStudentStatus();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!isHidden()) {
            loadCurrentStudentStatus();
            if (binding != null && lastRoomsResult != null) {
                renderRooms(lastRoomsResult);
            }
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
            pendingRefreshHandler.removeCallbacks(pendingRefreshRunnable);
            model.stopRooms();
            model.stopPendingRoomBookingCounts();
        } else {
            loadRooms();
            model.loadPendingRoomBookingCounts();
            loadCurrentStudentStatus();
        }
    }

    @Override
    public void onDestroyView() {
        pendingRefreshHandler.removeCallbacks(pendingRefreshRunnable);
        model.stopRooms();
        model.stopPendingRoomBookingCounts();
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
        pendingRefreshHandler.removeCallbacks(pendingRefreshRunnable);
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
        long now = System.currentTimeMillis();
        long earliestExpiration = Long.MAX_VALUE;
        for (Room room : rooms) {
            ResItemRoomCardBinding card = ResItemRoomCardBinding.inflate(inflater, binding.roomsListContainer, false);
            int capacity = Math.max(0, room.getCapacity());
            int occupied = Math.max(0, Math.min(capacity, room.getCurrentCount()));
            int rawPending = 0;
            List<Long> roomExpirations = pendingRoomExpirations.get(room.getRoomId());
            if (roomExpirations != null) {
                for (Long exp : roomExpirations) {
                    if (exp != null && exp > now) {
                        rawPending++;
                        if (exp < earliestExpiration) {
                            earliestExpiration = exp;
                        }
                    }
                }
            }
            int pending = Math.max(0, Math.min(capacity - occupied, rawPending));
            int vacant = Math.max(0, capacity - occupied - pending);

            card.tvRoomCode.setText(room.getRoomId());
            renderBedPersonIcons(card.personIconsContainer, capacity, occupied, pending);
            card.tvRoomSubtitle.setText(roomTypeLabel(room.getType()));
            if (vacant > 0) {
                card.btnRoomStatus.setText(getString(R.string.res_rooms_map_status, vacant));
                card.btnRoomStatus.setAlpha(1f);
            } else {
                card.btnRoomStatus.setText(R.string.res_rooms_map_status_full);
                card.btnRoomStatus.setAlpha(0.55f);
            }
            View.OnClickListener clickListener = v -> onRoomClicked(room, vacant);
            card.btnRoomStatus.setOnClickListener(clickListener);
            card.getRoot().setOnClickListener(clickListener);
            binding.roomsListContainer.addView(card.getRoot());
        }
        if (earliestExpiration < Long.MAX_VALUE) {
            long delayMs = Math.max(250L, (earliestExpiration - now) + 250L);
            pendingRefreshHandler.postDelayed(pendingRefreshRunnable, delayMs);
        }
    }

    // Hien thi bieu tuong nua than nguoi tu trai sang phai: Do (da o) -> Cam (dang dat) -> Xanh la (con trong)
    private void renderBedPersonIcons(@NonNull LinearLayout container,
                                      int capacity,
                                      int occupiedCount,
                                      int pendingCount) {
        container.removeAllViews();
        if (capacity <= 0) {
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        int iconSizePx = Math.round((capacity <= 4 ? 16f : (capacity <= 6 ? 14f : 12.5f)) * density);
        int spacingPx = Math.round((capacity <= 6 ? 1.5f : 0.5f) * density);

        int redColor = ContextCompat.getColor(requireContext(), R.color.bed_occupied);
        int orangeColor = ContextCompat.getColor(requireContext(), R.color.bed_pending);
        int greenColor = ContextCompat.getColor(requireContext(), R.color.bed_vacant);

        for (int i = 0; i < capacity; i++) {
            ImageView icon = new ImageView(requireContext());
            icon.setImageResource(R.drawable.ic_person_filled);
            int tintColor;
            if (i < occupiedCount) {
                tintColor = redColor;
            } else if (i < occupiedCount + pendingCount) {
                tintColor = orangeColor;
            } else {
                tintColor = greenColor;
            }
            ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(tintColor));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(iconSizePx, iconSizePx);
            if (i < capacity - 1) {
                params.setMarginEnd(spacingPx);
            }
            icon.setLayoutParams(params);
            container.addView(icon);
        }
    }

    private void loadCurrentStudentStatus() {
        if (!isStudentRole || model == null) {
            return;
        }
        String uid = SessionManager.getInstance().getUid();
        if (!TextUtils.isEmpty(uid)) {
            model.loadStudentDetail(uid);
        }
    }

    private void observeStudentAndBookingEvents() {
        model.getStudentDetailState().observe(getViewLifecycleOwner(), resource -> {
            if (resource != null && resource.getStatus() == Resource.Status.SUCCESS
                    && resource.getData() != null) {
                currentStudentRoomId = resource.getData().getStudent().getRoomId();
            }
        });

        model.getBookRoomEvent().observe(getViewLifecycleOwner(), resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                isBooking = true;
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                isBooking = false;
                String bookedId = pendingBookingRoomId;
                String feeId = resource.getData();
                pendingBookingRoomId = null;
                model.consumeBookRoomEvent();
                if (!TextUtils.isEmpty(bookedId)) {
                    Toast.makeText(requireContext(),
                            getString(R.string.res_msg_book_bed_success, bookedId),
                            Toast.LENGTH_SHORT).show();
                }
                if (!TextUtils.isEmpty(feeId)) {
                    Intent payIntent = new Intent(requireContext(), FeeDetailActivity.class);
                    payIntent.putExtra(FeeDetailActivity.EXTRA_FEE_ID, feeId);
                    payIntent.putExtra(FeeDetailActivity.EXTRA_AUTO_OPEN_PAY, true);
                    startActivity(payIntent);
                }
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                isBooking = false;
                pendingBookingRoomId = null;
                model.consumeBookRoomEvent();
                if (Constants.ERR_ALREADY_HAS_ROOM.equals(resource.getMessage())) {
                    loadCurrentStudentStatus();
                }
                Toast.makeText(requireContext(),
                        mapBookingError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void onRoomClicked(@NonNull Room room, int available) {
        if (isBooking) {
            return;
        }
        if (isStudentRole) {
            if (!TextUtils.isEmpty(currentStudentRoomId)) {
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(room.getRoomId())
                        .setMessage(getString(R.string.res_room_map_already_assigned,
                                available, room.getCapacity(), currentStudentRoomId))
                        .setPositiveButton(android.R.string.ok, null)
                        .show();
                return;
            }
            if (available <= 0) {
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(room.getRoomId())
                        .setMessage(R.string.res_room_map_held_full)
                        .setPositiveButton(android.R.string.ok, null)
                        .show();
                return;
            }
            double monthlyRate = ResidenceRepository.getMonthlyRoomRate(room.getType());
            double annualFee = ResidenceRepository.getAnnualRoomFee(room.getType());
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(room.getRoomId())
                    .setMessage(getString(R.string.res_room_map_book_confirm,
                            roomTypeLabel(room.getType()),
                            available,
                            room.getCapacity(),
                            FormatUtils.formatCurrency(annualFee),
                            FormatUtils.formatCurrency(monthlyRate)))
                    .setNegativeButton(R.string.common_cancel, null)
                    .setPositiveButton(R.string.res_btn_book_bed, (dialog, which) -> {
                        pendingBookingRoomId = room.getRoomId();
                        model.bookRoomForCurrentStudent(room.getRoomId());
                    })
                    .show();
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(room.getRoomId())
                .setMessage(getString(R.string.res_room_map_detail, available, room.getCapacity()))
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    @NonNull
    private String mapBookingError(@Nullable String code) {
        if (Constants.ERR_ALREADY_HAS_ROOM.equals(code)) {
            return getString(R.string.res_err_already_has_room);
        }
        if (Constants.ERR_PENDING_ROOM_INVOICE.equals(code)) {
            return getString(R.string.res_err_pending_room_invoice);
        }
        if (Constants.ERR_ROOM_FULL.equals(code)) {
            return getString(R.string.res_err_room_unavailable);
        }
        if (Constants.ERR_NETWORK.equals(code)) {
            return getString(R.string.common_error_network);
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return getString(R.string.res_err_permission_denied);
        }
        return code != null ? code : getString(R.string.res_rooms_map_error);
    }
}
