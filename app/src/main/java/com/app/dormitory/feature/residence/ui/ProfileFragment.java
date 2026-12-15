package com.app.dormitory.feature.residence.ui;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.MainActivity;
import com.app.dormitory.R;
import com.app.dormitory.databinding.ResFragmentProfileBinding;
import com.app.dormitory.databinding.ResItemProfileInfoRowBinding;
import com.app.dormitory.feature.ops.auth.AuthViewModel;
import com.app.dormitory.model.UserSession;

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

    private ResFragmentProfileBinding binding;
    private AuthViewModel authViewModel;
    private TextView[] tabViews;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = ResFragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        authViewModel = new ViewModelProvider(requireActivity()).get(AuthViewModel.class);

        binding.btnBackProfile.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_HOME);
            }
        });

        binding.btnMenuProfile.setOnClickListener(this::showQuickMenu);

        binding.tvRoomLocation.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_BOOKING);
            }
        });

        binding.boxCccdFront.setOnClickListener(v ->
                Toast.makeText(requireContext(), "Xem ảnh CCCD mặt trước: 079205012345_F.jpg", Toast.LENGTH_SHORT).show()
        );
        binding.boxCccdBack.setOnClickListener(v ->
                Toast.makeText(requireContext(), "Xem ảnh CCCD mặt sau: 079205012345_B.jpg", Toast.LENGTH_SHORT).show()
        );

        binding.btnLogoutProfile.setOnClickListener(v -> confirmLogout());

        UserSession session = authViewModel.getCurrentSession();
        if (session != null) {
            if (!TextUtils.isEmpty(session.getName())) {
                binding.tvStudentName.setText(session.getName());
            }
            if (!TextUtils.isEmpty(session.getProfileId())) {
                binding.tvStudentProfileId.setText(session.getProfileId());
            }
            if (!TextUtils.isEmpty(session.getAcademicYear()) && !TextUtils.isEmpty(session.getMajor())) {
                binding.tvStudentSubtitle.setText("Khóa " + session.getAcademicYear() + " • " + session.getMajor());
            }
        }

        tabViews = new TextView[]{
                binding.tabGeneral,
                binding.tabContact,
                binding.tabOther,
                binding.tabInsurance,
                binding.tabTransactions
        };

        for (int i = 0; i < tabViews.length; i++) {
            final int index = i;
            tabViews[i].setOnClickListener(v -> selectProfileTab(index));
        }

        selectProfileTab(0);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        tabViews = null;
        binding = null;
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
        if (binding == null || tabViews == null) {
            return;
        }

        int activeColor = ContextCompat.getColor(requireContext(), R.color.primary_blue);
        int inactiveColor = ContextCompat.getColor(requireContext(), R.color.text_muted);

        for (int i = 0; i < tabViews.length; i++) {
            boolean active = (i == selectedIndex);
            tabViews[i].setBackgroundResource(active ? R.drawable.bg_tab_active : R.drawable.bg_tab_inactive);
            tabViews[i].setTextColor(active ? activeColor : inactiveColor);
            tabViews[i].setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
        }

        UserSession session = authViewModel.getCurrentSession();
        String userName = valueOrDefault(session != null ? session.getName() : null, "Nguyễn Văn An");
        String userEmail = valueOrDefault(session != null ? session.getEmail() : null, "an.nguyen24@hcmut.edu.vn");
        String userCccd = valueOrDefault(session != null ? session.getCccd() : null, "079205012345");
        String userDob = valueOrDefault(session != null ? session.getDob() : null, "15/08/2005");
        String userGender = valueOrDefault(session != null ? session.getGender() : null, "Nam");
        String userSchool = valueOrDefault(session != null ? session.getSchool() : null, "ĐH Bách Khoa TP.HCM");
        String userMajor = valueOrDefault(session != null ? session.getMajor() : null, "Khoa học Máy tính");
        String userYear = valueOrDefault(session != null ? session.getAcademicYear() : null, "2024 - 2028");
        String userPhone = valueOrDefault(session != null ? session.getPhone() : null, "0912 345 678");
        String userAddress = valueOrDefault(session != null ? session.getAddress() : null, "TP. Thủ Đức, TP.HCM");

        List<InfoRow> rows;
        switch (selectedIndex) {
            case 1:
                rows = Arrays.asList(
                        new InfoRow("Số điện thoại", userPhone),
                        new InfoRow("Email sinh viên", userEmail),
                        new InfoRow("Địa chỉ trên CCCD", userAddress),
                        new InfoRow("Người thân liên hệ", "Nguyễn Văn Bình (Cha)"),
                        new InfoRow("SĐT người thân", "0908 765 432")
                );
                binding.idCardSection.setVisibility(View.GONE);
                break;
            case 2:
                rows = Arrays.asList(
                        new InfoRow("Niên khóa", userYear),
                        new InfoRow("Hệ đào tạo", "Đại học Chính quy"),
                        new InfoRow("Đối tượng ưu tiên", "Không"),
                        new InfoRow("Ngày nhận phòng", "01/09/2024"),
                        new InfoRow("Trạng thái hồ sơ", "Đã xác thực")
                );
                binding.idCardSection.setVisibility(View.GONE);
                break;
            case 3:
                rows = Arrays.asList(
                        new InfoRow("Mã số BHYT", "SV479205012345"),
                        new InfoRow("Nơi ĐK KCB ban đầu", "BV ĐK Khu vực Thủ Đức"),
                        new InfoRow("Hiệu lực từ", "01/01/2026"),
                        new InfoRow("Hiệu lực đến", "31/12/2026"),
                        new InfoRow("Trạng thái thẻ", "Đang có hiệu lực")
                );
                binding.idCardSection.setVisibility(View.GONE);
                break;
            case 4:
                rows = Arrays.asList(
                        new InfoRow("Tiền phòng HK1 26-27", "1.200.000 đ • Thành công"),
                        new InfoRow("Điện nước Tháng 11", "185.000 đ • Thành công"),
                        new InfoRow("Nạp tiền TKĐĐ", "+2.000.000 đ • Thành công"),
                        new InfoRow("Số dư TKĐĐ hiện tại", "615.000 đ")
                );
                binding.idCardSection.setVisibility(View.GONE);
                break;
            case 0:
            default:
                rows = Arrays.asList(
                        new InfoRow("Họ và tên", userName),
                        new InfoRow("Ngày sinh", userDob),
                        new InfoRow("Giới tính", userGender),
                        new InfoRow("Số CCCD", userCccd),
                        new InfoRow("Trường học", userSchool),
                        new InfoRow("Khoa / Ngành", userMajor),
                        new InfoRow("Dân tộc / Tôn giáo", "Kinh / Không")
                );
                binding.idCardSection.setVisibility(View.VISIBLE);
                break;
        }

        renderInfoRows(rows);
    }

    private void renderInfoRows(List<InfoRow> rows) {
        binding.profileRowsContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (int i = 0; i < rows.size(); i++) {
            InfoRow row = rows.get(i);
            ResItemProfileInfoRowBinding rowBinding =
                    ResItemProfileInfoRowBinding.inflate(inflater, binding.profileRowsContainer, false);
            rowBinding.tvRowLabel.setText(row.label);
            rowBinding.tvRowValue.setText(row.value);
            rowBinding.rowDivider.setVisibility(i == rows.size() - 1 ? View.GONE : View.VISIBLE);
            binding.profileRowsContainer.addView(rowBinding.getRoot());
        }
    }

    private String valueOrDefault(@Nullable String value, @NonNull String fallback) {
        return TextUtils.isEmpty(value) ? fallback : value;
    }
}
