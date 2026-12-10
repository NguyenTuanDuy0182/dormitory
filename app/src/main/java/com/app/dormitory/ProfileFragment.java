package com.app.dormitory;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.Arrays;
import java.util.List;

public class ProfileFragment extends Fragment {

    private static class InfoRow {
        final String label;
        final String value;

        InfoRow(String label, String value) {
            this.label = label;
            this.value = value;
        }
    }

    private TextView[] tabViews;
    private LinearLayout rowsContainer;
    private View idCardSection;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        rowsContainer = view.findViewById(R.id.profile_rows_container);
        idCardSection = view.findViewById(R.id.id_card_section);

        view.findViewById(R.id.btn_back_profile).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_HOME);
            }
        });

        view.findViewById(R.id.btn_menu_profile).setOnClickListener(this::showQuickMenu);

        view.findViewById(R.id.tv_room_location).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_BOOKING);
            }
        });

        view.findViewById(R.id.box_cccd_front).setOnClickListener(v ->
                Toast.makeText(requireContext(), "Xem ảnh CCCD mặt trước: 079205012345_F.jpg", Toast.LENGTH_SHORT).show()
        );
        view.findViewById(R.id.box_cccd_back).setOnClickListener(v ->
                Toast.makeText(requireContext(), "Xem ảnh CCCD mặt sau: 079205012345_B.jpg", Toast.LENGTH_SHORT).show()
        );

        view.findViewById(R.id.btn_logout_profile).setOnClickListener(v -> confirmLogout());

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        TextView tvStudentName = view.findViewById(R.id.tv_student_name);
        if (currentUser != null && currentUser.getDisplayName() != null && !currentUser.getDisplayName().trim().isEmpty()) {
            tvStudentName.setText(currentUser.getDisplayName().trim());
        }

        tabViews = new TextView[]{
                view.findViewById(R.id.tab_general),
                view.findViewById(R.id.tab_contact),
                view.findViewById(R.id.tab_other),
                view.findViewById(R.id.tab_insurance),
                view.findViewById(R.id.tab_transactions)
        };

        for (int i = 0; i < tabViews.length; i++) {
            final int index = i;
            tabViews[i].setOnClickListener(v -> selectProfileTab(index));
        }

        // Default to THÔNG TIN CHUNG matching Figma screen
        selectProfileTab(0);
    }

    private void showQuickMenu(View anchor) {
        PopupMenu popup = new PopupMenu(requireContext(), anchor);
        popup.getMenu().add(0, 0, 0, "Tổng quan Quản lý");
        popup.getMenu().add(0, 1, 1, "Đặt phòng KTX");
        popup.getMenu().add(0, 2, 2, "Cập nhật hồ sơ");
        popup.getMenu().add(0, 3, 3, "Đăng xuất");
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 0 && getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_HOME);
            } else if (item.getItemId() == 1 && getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_BOOKING);
            } else if (item.getItemId() == 3) {
                confirmLogout();
            } else {
                Toast.makeText(requireContext(), "Hồ sơ đã được xác thực", Toast.LENGTH_SHORT).show();
            }
            return true;
        });
        popup.show();
    }

    private void confirmLogout() {
        new AlertDialog.Builder(requireContext())
                .setTitle("Đăng xuất")
                .setMessage("Bạn có chắc muốn đăng xuất khỏi tài khoản hiện tại?")
                .setPositiveButton("Đăng xuất", (dialog, which) -> {
                    if (getActivity() instanceof MainActivity) {
                        ((MainActivity) getActivity()).signOutAndGoToLogin();
                    }
                })
                .setNegativeButton("Huỷ", null)
                .show();
    }

    private void selectProfileTab(int selectedIndex) {
        int activeColor = ContextCompat.getColor(requireContext(), R.color.primary_blue);
        int inactiveColor = ContextCompat.getColor(requireContext(), R.color.text_muted);

        for (int i = 0; i < tabViews.length; i++) {
            boolean active = (i == selectedIndex);
            tabViews[i].setBackgroundResource(active ? R.drawable.bg_tab_active : R.drawable.bg_tab_inactive);
            tabViews[i].setTextColor(active ? activeColor : inactiveColor);
            tabViews[i].setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
        }

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String userName = (currentUser != null && currentUser.getDisplayName() != null && !currentUser.getDisplayName().trim().isEmpty())
                ? currentUser.getDisplayName().trim()
                : "Nguyễn Văn An";
        String userEmail = (currentUser != null && currentUser.getEmail() != null && !currentUser.getEmail().trim().isEmpty())
                ? currentUser.getEmail().trim()
                : "an.nguyen24@hcmut.edu.vn";

        List<InfoRow> rows;
        switch (selectedIndex) {
            case 1:
                rows = Arrays.asList(
                        new InfoRow("Số điện thoại", "0912 345 678"),
                        new InfoRow("Email sinh viên", userEmail),
                        new InfoRow("Địa chỉ thường trú", "TP. Thủ Đức, TP.HCM"),
                        new InfoRow("Người thân liên hệ", "Nguyễn Văn Bình (Cha)"),
                        new InfoRow("SĐT người thân", "0908 765 432")
                );
                idCardSection.setVisibility(View.GONE);
                break;
            case 2:
                rows = Arrays.asList(
                        new InfoRow("Niên khóa", "2024 - 2028"),
                        new InfoRow("Hệ đào tạo", "Đại học Chính quy"),
                        new InfoRow("Đối tượng ưu tiên", "Không"),
                        new InfoRow("Ngày nhận phòng", "01/09/2024"),
                        new InfoRow("Trạng thái hồ sơ", "Đã xác thực")
                );
                idCardSection.setVisibility(View.GONE);
                break;
            case 3:
                rows = Arrays.asList(
                        new InfoRow("Mã số BHYT", "SV479205012345"),
                        new InfoRow("Nơi ĐK KCB ban đầu", "BV ĐK Khu vực Thủ Đức"),
                        new InfoRow("Hiệu lực từ", "01/01/2026"),
                        new InfoRow("Hiệu lực đến", "31/12/2026"),
                        new InfoRow("Trạng thái thẻ", "Đang có hiệu lực")
                );
                idCardSection.setVisibility(View.GONE);
                break;
            case 4:
                rows = Arrays.asList(
                        new InfoRow("Tiền phòng HK1 26-27", "1.200.000 đ • Thành công"),
                        new InfoRow("Điện nước Tháng 11", "185.000 đ • Thành công"),
                        new InfoRow("Nạp tiền TKĐĐ", "+2.000.000 đ • Thành công"),
                        new InfoRow("Số dư TKĐĐ hiện tại", "615.000 đ")
                );
                idCardSection.setVisibility(View.GONE);
                break;
            case 0:
            default:
                rows = Arrays.asList(
                        new InfoRow("Họ và tên", userName),
                        new InfoRow("Ngày sinh", "15/08/2005"),
                        new InfoRow("Giới tính", "Nam"),
                        new InfoRow("Số CCCD", "079205012345"),
                        new InfoRow("Trường học", "ĐH Bách Khoa TP.HCM"),
                        new InfoRow("Khoa / Ngành", "Khoa học Máy tính"),
                        new InfoRow("Dân tộc / Tôn giáo", "Kinh / Không")
                );
                idCardSection.setVisibility(View.VISIBLE);
                break;
        }

        renderInfoRows(rows);
    }

    private void renderInfoRows(List<InfoRow> rows) {
        rowsContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (int i = 0; i < rows.size(); i++) {
            InfoRow row = rows.get(i);
            View rowView = inflater.inflate(R.layout.item_profile_info_row, rowsContainer, false);
            TextView tvLabel = rowView.findViewById(R.id.tv_row_label);
            TextView tvValue = rowView.findViewById(R.id.tv_row_value);
            View divider = rowView.findViewById(R.id.row_divider);

            tvLabel.setText(row.label);
            tvValue.setText(row.value);
            divider.setVisibility(i == rows.size() - 1 ? View.GONE : View.VISIBLE);

            rowsContainer.addView(rowView);
        }
    }
}
