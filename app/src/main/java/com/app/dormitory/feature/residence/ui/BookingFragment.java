package com.app.dormitory.feature.residence.ui;

import com.app.dormitory.MainActivity;
import com.app.dormitory.R;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import java.util.Arrays;
import java.util.List;

public class BookingFragment extends Fragment {

    private static class RoomOption {
        final String roomCode;
        final int availableBeds;

        RoomOption(String roomCode, int availableBeds) {
            this.roomCode = roomCode;
            this.availableBeds = availableBeds;
        }
    }

    private TextView tvUniversity;
    private TextView tvGender;
    private TextView tvArea;
    private TextView tvRoomType;
    private TextView tvBuilding;
    private TextView tvFloorTab;
    private DormMapView dormMapView;
    private LinearLayout roomsListContainer;

    private String selectedBuilding = "D02";
    private String selectedRoomType = "Phòng 6 sinh viên";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.res_fragment_booking, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        tvUniversity = view.findViewById(R.id.tv_university);
        tvGender = view.findViewById(R.id.tv_gender);
        tvArea = view.findViewById(R.id.tv_area);
        tvRoomType = view.findViewById(R.id.tv_room_type);
        tvBuilding = view.findViewById(R.id.tv_building);
        tvFloorTab = view.findViewById(R.id.tv_floor_tab);
        dormMapView = view.findViewById(R.id.dorm_map_view);
        roomsListContainer = view.findViewById(R.id.rooms_list_container);

        view.findViewById(R.id.btn_back_booking).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_HOME);
            }
        });

        view.findViewById(R.id.btn_menu_booking).setOnClickListener(v ->
                showQuickMenu(v)
        );

        setupDropdown(view.findViewById(R.id.dropdown_university), tvUniversity, new String[]{
                "ĐH Công nghệ Kỹ thuật TPHCM",
                "ĐH Bách Khoa TP.HCM",
                "ĐH Khoa học Tự nhiên TP.HCM",
                "ĐH Công nghệ Thông tin TP.HCM"
        }, null);

        setupDropdown(view.findViewById(R.id.dropdown_gender), tvGender, new String[]{
                "Nam", "Nữ"
        }, null);

        setupDropdown(view.findViewById(R.id.dropdown_area), tvArea, new String[]{
                "Khu B", "Khu A"
        }, null);

        setupDropdown(view.findViewById(R.id.dropdown_room_type), tvRoomType, new String[]{
                "Phòng 6 sinh viên",
                "Phòng 4 sinh viên",
                "Phòng 8 sinh viên"
        }, chosen -> {
            selectedRoomType = chosen;
            renderRooms();
        });

        setupDropdown(view.findViewById(R.id.dropdown_building), tvBuilding, new String[]{
                "D02", "D03", "D04", "D05", "D06",
                "B01", "B02", "B03", "B04", "B05",
                "C01", "C02", "C03", "C04", "C05", "C06",
                "BA1", "BA2", "BA3", "BA4", "BA5",
                "E01", "E02", "E03", "E04"
        }, chosen -> {
            selectedBuilding = chosen;
            dormMapView.setSelectedBuilding(chosen);
            renderRooms();
        });

        dormMapView.setSelectedBuilding(selectedBuilding);
        dormMapView.setOnBuildingSelectedListener(code -> {
            selectedBuilding = code;
            tvBuilding.setText(code);
            renderRooms();
        });

        renderRooms();
    }

    private interface OnSelectionCallback {
        void onSelected(String value);
    }

    private void setupDropdown(View anchor, TextView targetText, String[] options,
                               @Nullable OnSelectionCallback callback) {
        anchor.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(requireContext(), anchor);
            for (int i = 0; i < options.length; i++) {
                popup.getMenu().add(0, i, i, options[i]);
            }
            popup.setOnMenuItemClickListener(item -> {
                String value = options[item.getItemId()];
                targetText.setText(value);
                if (callback != null) {
                    callback.onSelected(value);
                }
                return true;
            });
            popup.show();
        });
    }

    private void showQuickMenu(View anchor) {
        PopupMenu popup = new PopupMenu(requireContext(), anchor);
        popup.getMenu().add(0, 0, 0, "Tổng quan Quản lý");
        popup.getMenu().add(0, 1, 1, "Hồ sơ sinh viên");
        popup.getMenu().add(0, 2, 2, "Hướng dẫn đặt phòng");
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 0 && getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_HOME);
            } else if (item.getItemId() == 1 && getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_PROFILE);
            } else {
                Toast.makeText(requireContext(), "Chọn toà nhà trên bản đồ để xem phòng trống", Toast.LENGTH_SHORT).show();
            }
            return true;
        });
        popup.show();
    }

    private void renderRooms() {
        roomsListContainer.removeAllViews();

        List<RoomOption> rooms;
        String floorLabel;
        if ("D02".equals(selectedBuilding)) {
            floorLabel = "Tầng 3 (2)";
            rooms = Arrays.asList(
                    new RoomOption("P 302", 1),
                    new RoomOption("P 303", 2)
            );
        } else if (selectedBuilding.startsWith("B")) {
            floorLabel = "Tầng 4 (2)";
            rooms = Arrays.asList(
                    new RoomOption("P 401", 2),
                    new RoomOption("P 405", 1)
            );
        } else if (selectedBuilding.startsWith("C")) {
            floorLabel = "Tầng 2 (2)";
            rooms = Arrays.asList(
                    new RoomOption("P 204", 3),
                    new RoomOption("P 208", 1)
            );
        } else {
            floorLabel = "Tầng 3 (2)";
            rooms = Arrays.asList(
                    new RoomOption("P 301", 1),
                    new RoomOption("P 306", 2)
            );
        }

        tvFloorTab.setText(floorLabel);
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        int iconWidthPx = Math.round(16 * getResources().getDisplayMetrics().density);
        int iconHeightPx = Math.round(21 * getResources().getDisplayMetrics().density);
        int iconGapPx = Math.round(2 * getResources().getDisplayMetrics().density);

        for (int i = 0; i < rooms.size(); i++) {
            RoomOption room = rooms.get(i);
            View card = inflater.inflate(R.layout.res_item_room_card, roomsListContainer, false);

            if (i == rooms.size() - 1) {
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) card.getLayoutParams();
                lp.bottomMargin = 0;
                card.setLayoutParams(lp);
            }

            TextView tvCode = card.findViewById(R.id.tv_room_code);
            TextView tvSub = card.findViewById(R.id.tv_room_subtitle);
            TextView btnStatus = card.findViewById(R.id.btn_room_status);
            LinearLayout iconsRow = card.findViewById(R.id.person_icons_container);

            tvCode.setText(room.roomCode);
            tvSub.setText(selectedRoomType);
            btnStatus.setText("Trống " + room.availableBeds + " chỗ");

            int iconsToShow = Math.min(room.availableBeds, 4);
            for (int k = 0; k < iconsToShow; k++) {
                ImageView icon = new ImageView(requireContext());
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(iconWidthPx, iconHeightPx);
                if (k > 0) ilp.leftMargin = iconGapPx;
                icon.setLayoutParams(ilp);
                icon.setImageResource(R.drawable.ic_bed_person);
                iconsRow.addView(icon);
            }

            btnStatus.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                    .setTitle("Xác nhận đặt phòng")
                    .setMessage("Đăng ký " + room.roomCode + " • Toà " + selectedBuilding
                            + " (" + selectedRoomType + ")?\nTrạng thái: Trống " + room.availableBeds + " chỗ.")
                    .setPositiveButton("Xác nhận", (d, which) ->
                            Toast.makeText(requireContext(),
                                    "Đã gửi yêu cầu đặt phòng " + room.roomCode + " - Toà " + selectedBuilding,
                                    Toast.LENGTH_SHORT).show())
                    .setNegativeButton("Đóng", null)
                    .show());

            roomsListContainer.addView(card);
        }
    }
}
