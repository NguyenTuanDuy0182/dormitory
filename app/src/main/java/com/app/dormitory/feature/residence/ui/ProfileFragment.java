package com.app.dormitory.feature.residence.ui;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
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
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.databinding.ResFragmentProfileBinding;
import com.app.dormitory.databinding.ResItemProfileInfoRowBinding;
import com.app.dormitory.feature.ops.auth.AuthViewModel;
import com.app.dormitory.feature.residence.viewmodel.ResidenceViewModel;
import com.app.dormitory.model.Room;
import com.app.dormitory.model.Student;
import com.app.dormitory.model.StudentDetail;
import com.app.dormitory.model.UserSession;
import com.app.dormitory.model.Vehicle;
import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ProfileFragment extends Fragment {

    private static final String UNSET = "Chưa cập nhật";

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
    private ResidenceViewModel residenceViewModel;
    private TextView[] tabViews;

    private boolean isStudentRole;
    private int currentTabIndex = 0;
    @Nullable
    private StudentDetail currentStudentDetail;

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
        residenceViewModel = new ViewModelProvider(this).get(ResidenceViewModel.class);

        UserSession session = authViewModel.getCurrentSession();
        String role = session != null ? session.getRole() : null;
        isStudentRole = Constants.ROLE_STUDENT.equals(role);

        binding.btnBackProfile.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_HOME);
            }
        });

        binding.btnMenuProfile.setOnClickListener(this::showQuickMenu);

        binding.tvRoomLocation.setOnClickListener(v -> {
            if (isStudentRole && getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_BOOKING);
            }
        });

        binding.btnLogoutProfile.setOnClickListener(v -> confirmLogout());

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

        // An cac tab danh rieng cho sinh vien khi dang nhap bang Admin / Nhan su
        binding.tabRow2.setVisibility(isStudentRole ? View.VISIBLE : View.GONE);
        binding.tabRow3.setVisibility(isStudentRole ? View.VISIBLE : View.GONE);

        renderHeaderSummary(session, null);
        selectProfileTab(0);

        if (isStudentRole && session != null && !TextUtils.isEmpty(session.getUid())) {
            observeStudentDetail();
            residenceViewModel.loadStudentDetail(session.getUid());
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshStudentDetailIfVisible();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden) {
            refreshStudentDetailIfVisible();
        }
    }

    private void refreshStudentDetailIfVisible() {
        UserSession session = authViewModel != null ? authViewModel.getCurrentSession() : null;
        if (isStudentRole && session != null && !TextUtils.isEmpty(session.getUid())
                && residenceViewModel != null) {
            residenceViewModel.loadStudentDetail(session.getUid());
        }
    }

    private void observeStudentDetail() {
        residenceViewModel.getStudentDetailState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS && resource.getData() != null) {
                currentStudentDetail = resource.getData();
                renderHeaderSummary(authViewModel.getCurrentSession(), currentStudentDetail);
                selectProfileTab(currentTabIndex);
            }
        });
    }

    private void renderHeaderSummary(@Nullable UserSession session,
                                     @Nullable StudentDetail detail) {
        if (binding == null) {
            return;
        }
        String name = session != null ? session.getName() : null;
        if (detail != null && !TextUtils.isEmpty(detail.getStudent().getName())) {
            name = detail.getStudent().getName();
        }
        binding.tvStudentName.setText(valueOrDefault(name, "Người dùng"));

        Student avatarStudent = detail != null ? detail.getStudent() : null;
        String avatarUrl = firstNonEmptyOrNull(
                avatarStudent != null ? avatarStudent.getAvatarUrl() : null,
                session != null ? session.getAvatarUrl() : null);
        if (!TextUtils.isEmpty(avatarUrl)) {
            Glide.with(this).load(avatarUrl).centerCrop().into(binding.imgStudentAvatar);
        } else {
            binding.imgStudentAvatar.setImageDrawable(null);
        }

        if (!isStudentRole) {
            String role = session != null ? session.getRole() : "";
            binding.tvProfileTitle.setText(
                    Constants.ROLE_ADMIN.equals(role) ? "Hồ sơ quản trị" : "Hồ sơ nhân sự");
            binding.tvProfileIdLabel.setText("Mã nhân sự: ");
            String staffId = session != null && !TextUtils.isEmpty(session.getProfileId())
                    ? session.getProfileId()
                    : (session != null ? session.getUid() : UNSET);
            binding.tvStudentProfileId.setText(valueOrDefault(staffId, UNSET));

            binding.tvProfileStatusBadge.setText(formatRoleLabel(role));
            binding.tvProfileStatusBadge.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.status_info_bg)));
            binding.tvProfileStatusBadge.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.status_info_text));

            String email = session != null ? session.getEmail() : null;
            binding.tvStudentSubtitle.setText(valueOrDefault(email, formatRoleLabel(role)));
            binding.tvRoomLocation.setVisibility(View.GONE);
            return;
        }

        // Luong hien thi danh rieng cho Sinh vien (khong dung du lieu phong gia)
        binding.tvProfileTitle.setText(R.string.title_profile);
        binding.tvProfileIdLabel.setText("MSSV: ");

        Student student = detail != null ? detail.getStudent() : null;
        Room room = detail != null ? detail.getRoom() : null;

        String mssv = student != null && !TextUtils.isEmpty(student.getStudentId())
                ? student.getStudentId()
                : (session != null ? session.getProfileId() : null);
        binding.tvStudentProfileId.setText(valueOrDefault(mssv, UNSET));

        String cohortPart = student != null
                ? student.getCohortDisplay()
                : (session != null && !TextUtils.isEmpty(session.getAcademicYear())
                ? "Khóa " + session.getAcademicYear() : "");
        String majorPart = student != null && !TextUtils.isEmpty(student.getProgram())
                ? student.getProgram()
                : (session != null ? session.getMajor() : "");
        if (!TextUtils.isEmpty(cohortPart) && !TextUtils.isEmpty(majorPart)) {
            binding.tvStudentSubtitle.setText(cohortPart + " • " + majorPart);
        } else if (!TextUtils.isEmpty(cohortPart)) {
            binding.tvStudentSubtitle.setText(cohortPart);
        } else if (!TextUtils.isEmpty(majorPart)) {
            binding.tvStudentSubtitle.setText(majorPart);
        } else {
            binding.tvStudentSubtitle.setText("Sinh viên KTX");
        }

        binding.tvRoomLocation.setVisibility(View.VISIBLE);
        String assignedRoomId = student != null ? student.getRoomId() : null;
        if (room != null || !TextUtils.isEmpty(assignedRoomId)) {
            binding.tvProfileStatusBadge.setText("Đang nội trú");
            binding.tvProfileStatusBadge.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.status_paid_bg)));
            binding.tvProfileStatusBadge.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.status_paid_text));

            String roomDisplay = room != null
                    ? "Dãy " + valueOrDefault(room.getWing(), "—") + " • Phòng " + room.getRoomId()
                    : "Phòng " + assignedRoomId;
            binding.tvRoomLocation.setText(roomDisplay);
            binding.tvRoomLocation.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.primary_blue));
        } else {
            binding.tvProfileStatusBadge.setText(R.string.res_no_room_assigned);
            binding.tvProfileStatusBadge.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.status_closed_bg)));
            binding.tvProfileStatusBadge.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.status_closed_text));

            binding.tvRoomLocation.setText("Chưa đặt phòng • Nhấn để xem phòng");
            binding.tvRoomLocation.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.text_muted));
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        tabViews = null;
        binding = null;
    }

    private void showQuickMenu(View anchor) {
        PopupMenu popup = new PopupMenu(requireContext(), anchor);
        if (isStudentRole) {
            popup.getMenu().add(0, 0, 0, "Chi tiết hồ sơ (Firestore)");
            popup.getMenu().add(0, 1, 1, "Cập nhật thông tin liên hệ");
            popup.getMenu().add(0, 2, 2, "Phương tiện của tôi");
        } else {
            popup.getMenu().add(0, 4, 0, "Danh bạ nhân sự & HMC");
        }
        popup.getMenu().add(0, 3, 3, "Đăng xuất");

        popup.setOnMenuItemClickListener(item -> {
            UserSession session = authViewModel.getCurrentSession();
            String studentKey = session != null && !TextUtils.isEmpty(session.getUid())
                    ? session.getUid() : "";
            if (item.getItemId() == 0 && !studentKey.isEmpty()) {
                Intent intent = new Intent(requireContext(), StudentDetailActivity.class);
                intent.putExtra(StudentDetailActivity.EXTRA_STUDENT_ID, studentKey);
                startActivity(intent);
            } else if (item.getItemId() == 1 && !studentKey.isEmpty()) {
                Intent intent = new Intent(requireContext(), AddEditStudentActivity.class);
                intent.putExtra(AddEditStudentActivity.EXTRA_STUDENT_ID, studentKey);
                startActivity(intent);
            } else if (item.getItemId() == 2 && !studentKey.isEmpty()) {
                Intent intent = new Intent(requireContext(), MyVehicleActivity.class);
                intent.putExtra(MyVehicleActivity.EXTRA_STUDENT_ID, studentKey);
                startActivity(intent);
            } else if (item.getItemId() == 4 && getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openStaffDirectory();
            } else if (item.getItemId() == 3) {
                confirmLogout();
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
        if (!isStudentRole && selectedIndex > 1) {
            selectedIndex = 0;
        }
        currentTabIndex = selectedIndex;

        int activeColor = ContextCompat.getColor(requireContext(), R.color.primary_blue);
        int inactiveColor = ContextCompat.getColor(requireContext(), R.color.text_muted);

        for (int i = 0; i < tabViews.length; i++) {
            boolean active = (i == selectedIndex);
            tabViews[i].setBackgroundResource(active ? R.drawable.bg_tab_active : R.drawable.bg_tab_inactive);
            tabViews[i].setTextColor(active ? activeColor : inactiveColor);
            tabViews[i].setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
        }

        UserSession session = authViewModel.getCurrentSession();
        if (!isStudentRole) {
            renderStaffTab(selectedIndex, session);
            return;
        }

        renderStudentTab(selectedIndex, session, currentStudentDetail);
    }

    private void renderStaffTab(int selectedIndex, @Nullable UserSession session) {
        binding.idCardSection.setVisibility(View.GONE);
        String name = valueOrDefault(session != null ? session.getName() : null, UNSET);
        String role = session != null ? formatRoleLabel(session.getRole()) : UNSET;
        String staffId = valueOrDefault(session != null ? session.getProfileId() : null, UNSET);
        String email = valueOrDefault(session != null ? session.getEmail() : null, UNSET);
        String phone = valueOrDefault(session != null ? session.getPhone() : null, UNSET);
        String address = valueOrDefault(session != null ? session.getAddress() : null, UNSET);

        List<InfoRow> rows;
        if (selectedIndex == 1) {
            rows = Arrays.asList(
                    new InfoRow("Email công vụ", email),
                    new InfoRow("Số điện thoại", phone),
                    new InfoRow("Địa chỉ", address)
            );
        } else {
            rows = Arrays.asList(
                    new InfoRow("Họ và tên", name),
                    new InfoRow("Mã nhân sự", staffId),
                    new InfoRow("Vai trò", role),
                    new InfoRow("Email đăng nhập", email)
            );
        }
        renderInfoRows(rows);
    }

    private void renderStudentTab(int selectedIndex,
                                  @Nullable UserSession session,
                                  @Nullable StudentDetail detail) {
        Student st = detail != null ? detail.getStudent() : null;
        Room room = detail != null ? detail.getRoom() : null;
        Vehicle vehicle = detail != null ? detail.getVehicle() : null;

        String name = firstNonEmpty(st != null ? st.getName() : null,
                session != null ? session.getName() : null);
        String dob = firstNonEmpty(st != null ? st.getDob() : null,
                session != null ? session.getDob() : null);
        String gender = firstNonEmpty(st != null ? st.getGender() : null,
                session != null ? session.getGender() : null);
        String cccd = firstNonEmpty(st != null ? st.getCccd() : null,
                session != null ? session.getCccd() : null);
        String school = firstNonEmpty(st != null ? st.getSchool() : null,
                session != null ? session.getSchool() : null);
        String major = firstNonEmpty(st != null ? st.getProgram() : null,
                session != null ? session.getMajor() : null);
        String cohort = st != null
                ? st.getCohortDisplay()
                : valueOrDefault(session != null ? session.getAcademicYear() : null, UNSET);
        String email = firstNonEmpty(st != null ? st.getEmail() : null,
                session != null ? session.getEmail() : null);
        String phone = firstNonEmpty(st != null ? st.getContact() : null,
                session != null ? session.getPhone() : null);
        String address = firstNonEmpty(st != null ? st.getAddress() : null,
                session != null ? session.getAddress() : null);

        List<InfoRow> rows = new ArrayList<>();
        switch (selectedIndex) {
            case 1:
                rows.add(new InfoRow("Số điện thoại", phone));
                rows.add(new InfoRow("Email sinh viên", email));
                rows.add(new InfoRow("Địa chỉ trên CCCD", address));
                binding.idCardSection.setVisibility(View.GONE);
                break;
            case 2:
                rows.add(new InfoRow("Khóa / Năm học", cohort));
                String roomSummary = room != null
                        ? "Phòng " + room.getRoomId() + " (Dãy " + valueOrDefault(room.getWing(), "—") + ")"
                        : (st != null && !TextUtils.isEmpty(st.getRoomId())
                        ? "Phòng " + st.getRoomId() : "Chưa đặt phòng");
                rows.add(new InfoRow("Phòng nội trú", roomSummary));
                rows.add(new InfoRow("Phương tiện",
                        vehicle != null ? vehicle.getRegistrationNo() : "Chưa đăng ký"));
                rows.add(new InfoRow("Thành viên HMC",
                        session != null && session.isHmcMember() ? "Có" : "Không"));
                binding.idCardSection.setVisibility(View.GONE);
                break;
            case 3:
                rows.add(new InfoRow("Bảo hiểm y tế", UNSET));
                binding.idCardSection.setVisibility(View.GONE);
                break;
            case 4:
                rows.add(new InfoRow("Hóa đơn & Khoản phạt", "Xem chi tiết tại mục Tài chính"));
                binding.idCardSection.setVisibility(View.GONE);
                break;
            case 0:
            default:
                rows.add(new InfoRow("Họ và tên", name));
                rows.add(new InfoRow("Ngày sinh", dob));
                rows.add(new InfoRow("Giới tính", gender));
                rows.add(new InfoRow("Số CCCD", cccd));
                rows.add(new InfoRow("Trường học", school));
                rows.add(new InfoRow("Khoa / Ngành", major));
                rows.add(new InfoRow("Khóa / Năm học", cohort));

                if (!UNSET.equals(cccd)) {
                    binding.idCardSection.setVisibility(View.VISIBLE);
                    binding.tvCccdFrontName.setText(cccd + "_F.jpg");
                    binding.tvCccdBackName.setText(cccd + "_B.jpg");

                    String frontUrl = firstNonEmptyOrNull(
                            st != null ? st.getCccdFrontUrl() : null,
                            session != null ? session.getCccdFrontUrl() : null);
                    String backUrl = firstNonEmptyOrNull(
                            st != null ? st.getCccdBackUrl() : null,
                            session != null ? session.getCccdBackUrl() : null);

                    bindCccdPreview(frontUrl, binding.ivProfileCccdFront, binding.placeholderCccdFront,
                            binding.boxCccdFront, "Ảnh CCCD mặt trước", "Chưa tải ảnh CCCD mặt trước");
                    bindCccdPreview(backUrl, binding.ivProfileCccdBack, binding.placeholderCccdBack,
                            binding.boxCccdBack, "Ảnh CCCD mặt sau", "Chưa tải ảnh CCCD mặt sau");
                } else {
                    binding.idCardSection.setVisibility(View.GONE);
                }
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

    @NonNull
    private String formatRoleLabel(@Nullable String role) {
        if (Constants.ROLE_ADMIN.equals(role)) {
            return "Quản trị viên";
        }
        if (Constants.ROLE_SUPERVISOR.equals(role)) {
            return "Giám sát KTX";
        }
        if (Constants.ROLE_WARDEN.equals(role)) {
            return "Quản lý tòa";
        }
        if (Constants.ROLE_MAINTENANCE.equals(role)) {
            return "Nhân viên bảo trì";
        }
        return "Nhân sự KTX";
    }

    private void bindCccdPreview(@Nullable String imageUrl, @NonNull ImageView preview,
                                 @NonNull View placeholder, @NonNull View container,
                                 @NonNull String dialogTitle, @NonNull String emptyMessage) {
        if (!TextUtils.isEmpty(imageUrl)) {
            placeholder.setVisibility(View.GONE);
            preview.setVisibility(View.VISIBLE);
            Glide.with(this).load(imageUrl).centerCrop().into(preview);
            container.setOnClickListener(v -> showFullPhotoDialog(dialogTitle, imageUrl));
        } else {
            preview.setImageDrawable(null);
            preview.setVisibility(View.GONE);
            placeholder.setVisibility(View.VISIBLE);
            container.setOnClickListener(v -> Toast.makeText(
                    requireContext(), emptyMessage, Toast.LENGTH_SHORT).show());
        }
    }

    private void showFullPhotoDialog(@NonNull String title, @NonNull String imageUrl) {
        ImageView imageView = new ImageView(requireContext());
        imageView.setAdjustViewBounds(true);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int pad = Math.round(12 * getResources().getDisplayMetrics().density);
        imageView.setPadding(pad, pad, pad, pad);
        Glide.with(this).load(imageUrl).fitCenter().into(imageView);

        new AlertDialog.Builder(requireContext())
                .setTitle(title)
                .setView(imageView)
                .setPositiveButton("Đóng", null)
                .show();
    }

    @Nullable
    private String firstNonEmptyOrNull(@Nullable String first, @Nullable String second) {
        if (!TextUtils.isEmpty(first)) {
            return first;
        }
        return !TextUtils.isEmpty(second) ? second : null;
    }

    @NonNull
    private String firstNonEmpty(@Nullable String first, @Nullable String second) {
        if (!TextUtils.isEmpty(first)) {
            return first;
        }
        if (!TextUtils.isEmpty(second)) {
            return second;
        }
        return UNSET;
    }

    @NonNull
    private String valueOrDefault(@Nullable String value, @NonNull String fallback) {
        return TextUtils.isEmpty(value) ? fallback : value;
    }
}
