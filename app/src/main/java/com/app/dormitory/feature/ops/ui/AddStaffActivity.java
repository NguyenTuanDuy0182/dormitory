package com.app.dormitory.feature.ops.ui;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.databinding.OpsActivityAddStaffBinding;
import com.app.dormitory.feature.ops.ui.adapter.StaffAdapter;
import com.app.dormitory.feature.ops.viewmodel.OpsViewModel;
import com.app.dormitory.model.StaffMember;
import com.google.android.material.textfield.TextInputEditText;

public class AddStaffActivity extends AppCompatActivity {

    public static final String EXTRA_INITIAL_ROLE = "extra_initial_role";

    private static final String[] TARGET_ROLES = {
            Constants.ROLE_ADMIN,
            Constants.ROLE_SUPERVISOR,
            Constants.ROLE_WARDEN,
            Constants.ROLE_MAINTENANCE,
            Constants.ROLE_HMC
    };

    private static final String[] SHIFTS = {
            Constants.SHIFT_MORNING,
            Constants.SHIFT_AFTERNOON,
            Constants.SHIFT_NIGHT
    };

    private OpsActivityAddStaffBinding binding;
    private OpsViewModel opsViewModel;

    private String selectedRole = Constants.ROLE_ADMIN;
    private String selectedShift = "";
    private boolean isSaving = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = OpsActivityAddStaffBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.addStaffRoot, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        opsViewModel = new ViewModelProvider(this).get(OpsViewModel.class);

        String initialRole = getIntent().getStringExtra(EXTRA_INITIAL_ROLE);
        if (!TextUtils.isEmpty(initialRole)) {
            selectedRole = initialRole;
        }

        binding.btnBackAddStaff.setOnClickListener(v -> finish());
        binding.etTargetRole.setOnClickListener(v -> showRolePicker());
        binding.tilTargetRole.setEndIconOnClickListener(v -> showRolePicker());
        binding.etShift.setOnClickListener(v -> showShiftPicker());
        binding.tilShift.setEndIconOnClickListener(v -> showShiftPicker());

        binding.btnSaveStaff.setOnClickListener(v -> {
            if (!isSaving) {
                handleSave();
            }
        });

        applyRoleForm(selectedRole);
        observeCreateEvent();
    }

    private void showRolePicker() {
        String[] labels = new String[TARGET_ROLES.length];
        for (int i = 0; i < TARGET_ROLES.length; i++) {
            labels[i] = StaffAdapter.formatRole(TARGET_ROLES[i]);
        }
        new AlertDialog.Builder(this)
                .setTitle("Chọn vai trò")
                .setItems(labels, (dialog, which) -> applyRoleForm(TARGET_ROLES[which]))
                .show();
    }

    private void showShiftPicker() {
        String[] labels = new String[SHIFTS.length];
        for (int i = 0; i < SHIFTS.length; i++) {
            labels[i] = StaffAdapter.formatShift(SHIFTS[i]);
        }
        new AlertDialog.Builder(this)
                .setTitle("Chọn ca trực")
                .setItems(labels, (dialog, which) -> {
                    selectedShift = SHIFTS[which];
                    binding.etShift.setText(labels[which]);
                    binding.tilShift.setError(null);
                })
                .show();
    }

    private void applyRoleForm(String role) {
        selectedRole = role;
        binding.etTargetRole.setText(StaffAdapter.formatRole(role));
        clearErrors();

        boolean isHmc = Constants.ROLE_HMC.equals(role);
        boolean isSupervisor = Constants.ROLE_SUPERVISOR.equals(role);
        boolean isWarden = Constants.ROLE_WARDEN.equals(role);
        boolean isMaintenance = Constants.ROLE_MAINTENANCE.equals(role);

        binding.tilStaffName.setVisibility(isHmc ? View.GONE : View.VISIBLE);
        binding.tilStaffSalary.setVisibility(isHmc ? View.GONE : View.VISIBLE);
        binding.tilStaffEmail.setVisibility((isHmc || isMaintenance) ? View.GONE : View.VISIBLE);

        binding.tilHmcStudentId.setVisibility(isHmc ? View.VISIBLE : View.GONE);
        binding.tilHmcWing.setVisibility(isHmc ? View.VISIBLE : View.GONE);
        binding.tilHmcFloor.setVisibility(isHmc ? View.VISIBLE : View.GONE);

        binding.tilManagerId.setVisibility((isSupervisor || isWarden || isHmc) ? View.VISIBLE : View.GONE);
        if (isSupervisor) {
            binding.tilManagerId.setHint("Mã quản trị viên phụ trách");
        } else if (isWarden) {
            binding.tilManagerId.setHint("Mã giám sát viên phụ trách");
        } else if (isHmc) {
            binding.tilManagerId.setHint("Mã quản lý tòa điều phối");
        }

        binding.tilDormitoryAssigned.setVisibility((isSupervisor || isWarden) ? View.VISIBLE : View.GONE);
        binding.tilShift.setVisibility(isMaintenance ? View.VISIBLE : View.GONE);
        binding.tilSpecialty.setVisibility(isMaintenance ? View.VISIBLE : View.GONE);
    }

    private void handleSave() {
        clearErrors();

        String contact = getTrimmed(binding.etStaffContact);
        if (TextUtils.isEmpty(contact)) {
            binding.tilStaffContact.setError("Vui lòng nhập số điện thoại");
            binding.etStaffContact.requestFocus();
            return;
        }

        StaffMember member = new StaffMember();
        member.setContact(contact);

        if (Constants.ROLE_HMC.equals(selectedRole)) {
            String studentId = getTrimmed(binding.etHmcStudentId);
            String wardenId = getTrimmed(binding.etManagerId);
            String wing = getTrimmed(binding.etHmcWing);
            String floor = getTrimmed(binding.etHmcFloor);

            if (TextUtils.isEmpty(studentId)) {
                binding.tilHmcStudentId.setError("Vui lòng nhập MSSV hoặc UID sinh viên");
                return;
            }
            if (TextUtils.isEmpty(wardenId)) {
                binding.tilManagerId.setError("Vui lòng nhập mã quản lý tòa");
                return;
            }
            if (TextUtils.isEmpty(wing)) {
                binding.tilHmcWing.setError("Vui lòng nhập cánh / tòa");
                return;
            }
            if (TextUtils.isEmpty(floor)) {
                binding.tilHmcFloor.setError("Vui lòng nhập tầng phụ trách");
                return;
            }

            member.setStudentId(studentId);
            member.setManagerId(wardenId);
            member.setWing(wing);
            member.setFloor(floor);
        } else {
            String name = getTrimmed(binding.etStaffName);
            if (TextUtils.isEmpty(name)) {
                binding.tilStaffName.setError("Vui lòng nhập họ và tên");
                return;
            }
            member.setName(name);
            member.setEmail(getTrimmed(binding.etStaffEmail));

            String salaryStr = getTrimmed(binding.etStaffSalary);
            if (!TextUtils.isEmpty(salaryStr)) {
                try {
                    member.setSalary(Long.parseLong(salaryStr));
                } catch (NumberFormatException ex) {
                    binding.tilStaffSalary.setError("Mức lương không hợp lệ");
                    return;
                }
            }

            if (Constants.ROLE_SUPERVISOR.equals(selectedRole) || Constants.ROLE_WARDEN.equals(selectedRole)) {
                String managerId = getTrimmed(binding.etManagerId);
                String dorm = getTrimmed(binding.etDormitoryAssigned);
                if (TextUtils.isEmpty(managerId)) {
                    binding.tilManagerId.setError("Vui lòng nhập mã quản lý trực tiếp");
                    return;
                }
                if (TextUtils.isEmpty(dorm)) {
                    binding.tilDormitoryAssigned.setError("Vui lòng nhập khu KTX phụ trách");
                    return;
                }
                member.setManagerId(managerId);
                member.setDormitoryAssigned(dorm);
            } else if (Constants.ROLE_MAINTENANCE.equals(selectedRole)) {
                String specialty = getTrimmed(binding.etSpecialty);
                if (TextUtils.isEmpty(selectedShift)) {
                    binding.tilShift.setError("Vui lòng chọn ca trực");
                    return;
                }
                if (TextUtils.isEmpty(specialty)) {
                    binding.tilSpecialty.setError("Vui lòng nhập chuyên môn");
                    return;
                }
                member.setShift(selectedShift);
                member.setSpecialty(specialty);
            }
        }

        opsViewModel.createStaffOrHmc(selectedRole, member);
    }

    private void observeCreateEvent() {
        opsViewModel.getCreateStaffEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setSaving(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setSaving(false);
                Toast.makeText(this, "Đã lưu thành công", Toast.LENGTH_SHORT).show();
                finish();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setSaving(false);
                binding.tvAddStaffError.setText(mapError(resource.getMessage()));
                binding.tvAddStaffError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void setSaving(boolean saving) {
        isSaving = saving;
        binding.btnSaveStaff.setEnabled(!saving);
        binding.tvSaveStaff.setVisibility(saving ? View.INVISIBLE : View.VISIBLE);
        binding.pbSaveStaff.setVisibility(saving ? View.VISIBLE : View.GONE);
    }

    private void clearErrors() {
        binding.tilStaffName.setError(null);
        binding.tilStaffContact.setError(null);
        binding.tilStaffEmail.setError(null);
        binding.tilStaffSalary.setError(null);
        binding.tilManagerId.setError(null);
        binding.tilDormitoryAssigned.setError(null);
        binding.tilShift.setError(null);
        binding.tilSpecialty.setError(null);
        binding.tilHmcStudentId.setError(null);
        binding.tilHmcWing.setError(null);
        binding.tilHmcFloor.setError(null);
        binding.tvAddStaffError.setVisibility(View.GONE);
    }

    private String mapError(String code) {
        if (Constants.ERR_MANAGER_NOT_FOUND.equals(code)) {
            return "Không tìm thấy mã quản lý trong danh bạ nhân sự.";
        }
        if (Constants.ERR_STUDENT_NOT_FOUND.equals(code)) {
            return "Không tìm thấy sinh viên tương ứng trong bảng students.";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Bạn không có quyền thêm nhân sự / HMC.";
        }
        if (Constants.ERR_VALIDATION.equals(code)) {
            return "Vui lòng điền đầy đủ thông tin bắt buộc theo vai trò.";
        }
        return code != null ? code : "Lưu thất bại. Vui lòng thử lại.";
    }

    private String getTrimmed(TextInputEditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }
}
