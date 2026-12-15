package com.app.dormitory.feature.residence.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.ResActivityStudentDetailBinding;
import com.app.dormitory.feature.residence.viewmodel.ResidenceViewModel;
import com.app.dormitory.model.Room;
import com.app.dormitory.model.Student;
import com.app.dormitory.model.StudentDetail;
import com.app.dormitory.model.Vehicle;

public class StudentDetailActivity extends AppCompatActivity {

    public static final String EXTRA_STUDENT_ID = "extra_student_id";

    private ResActivityStudentDetailBinding binding;
    private ResidenceViewModel viewModel;
    private String studentId;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ResActivityStudentDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootStudentDetail, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        studentId = getIntent().getStringExtra(EXTRA_STUDENT_ID);
        if (TextUtils.isEmpty(studentId)) {
            finish();
            return;
        }

        viewModel = new ViewModelProvider(this).get(ResidenceViewModel.class);
        binding.btnBackStudentDetail.setOnClickListener(v -> finish());

        String role = SessionManager.getInstance().getRole();
        boolean isAdmin = Constants.ROLE_ADMIN.equals(role);
        boolean canAssign = isAdmin || Constants.ROLE_SUPERVISOR.equals(role)
                || Constants.ROLE_WARDEN.equals(role);
        boolean canManageVehicle = isAdmin || Constants.ROLE_WARDEN.equals(role)
                || Constants.ROLE_STUDENT.equals(role);

        binding.btnEditStudent.setVisibility(isAdmin || Constants.ROLE_STUDENT.equals(role)
                ? View.VISIBLE : View.GONE);
        binding.btnAssignRoom.setVisibility(canAssign ? View.VISIBLE : View.GONE);
        binding.btnManageVehicle.setVisibility(canManageVehicle ? View.VISIBLE : View.GONE);

        binding.btnEditStudent.setOnClickListener(v -> {
            Intent intent = new Intent(this, AddEditStudentActivity.class);
            intent.putExtra(AddEditStudentActivity.EXTRA_STUDENT_ID, studentId);
            startActivity(intent);
        });

        binding.btnAssignRoom.setOnClickListener(v ->
                AssignRoomDialogFragment.newInstance(studentId)
                        .show(getSupportFragmentManager(), "assign_room"));

        binding.btnManageVehicle.setOnClickListener(v -> {
            Intent intent = new Intent(this, MyVehicleActivity.class);
            intent.putExtra(MyVehicleActivity.EXTRA_STUDENT_ID, studentId);
            startActivity(intent);
        });

        getSupportFragmentManager().setFragmentResultListener(
                AssignRoomDialogFragment.REQUEST_KEY, this, (key, bundle) ->
                        viewModel.loadStudentDetail(studentId));

        observeDetail();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!TextUtils.isEmpty(studentId)) {
            viewModel.loadStudentDetail(studentId);
        }
    }

    private void observeDetail() {
        viewModel.getStudentDetailState().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbStudentDetail.setVisibility(View.VISIBLE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS && resource.getData() != null) {
                binding.pbStudentDetail.setVisibility(View.GONE);
                binding.scrollStudentDetail.setVisibility(View.VISIBLE);
                renderDetail(resource.getData());
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbStudentDetail.setVisibility(View.GONE);
                Toast.makeText(this, mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void renderDetail(@NonNull StudentDetail detail) {
        Student s = detail.getStudent();
        binding.tvDetailName.setText(!TextUtils.isEmpty(s.getName()) ? s.getName() : "—");

        StringBuilder sbStudent = new StringBuilder();
        sbStudent.append("MSSV: ").append(nonEmpty(s.getStudentId()))
                .append("\nGiới tính: ").append(nonEmpty(s.getGender()))
                .append("\nNgành: ").append(nonEmpty(s.getProgram()))
                .append("\nKhóa / Năm học: ").append(s.getCohortDisplay())
                .append("\nSĐT: ").append(nonEmpty(s.getContact()))
                .append("\nĐịa chỉ: ").append(nonEmpty(s.getAddress()));
        binding.tvDetailStudentInfo.setText(sbStudent.toString());

        Room room = detail.getRoom();
        if (room != null) {
            String roomText = "Phòng: " + room.getRoomId()
                    + "\nDãy: " + nonEmpty(room.getWing())
                    + "\nLoại phòng: " + Room.formatType(room.getType())
                    + "\nSức chứa: " + room.getCurrentCount() + "/" + room.getCapacity()
                    + " (" + nonEmpty(room.getOccupancyStatus()) + ")";
            binding.tvDetailRoomInfo.setText(roomText);
        } else if (!TextUtils.isEmpty(s.getRoomId())) {
            binding.tvDetailRoomInfo.setText("Mã phòng: " + s.getRoomId());
        } else {
            binding.tvDetailRoomInfo.setText(R.string.res_no_room_assigned);
        }

        Vehicle vehicle = detail.getVehicle();
        if (vehicle != null) {
            String vehText = "Biển số: " + nonEmpty(vehicle.getRegistrationNo())
                    + "\nGPLX: " + nonEmpty(vehicle.getLicense())
                    + "\nBảo hiểm: " + nonEmpty(vehicle.getInsurance())
                    + "\nMã PUC: " + nonEmpty(vehicle.getPuc())
                    + "\nNgày đăng ký: " + nonEmpty(vehicle.getRegistrationDate());
            binding.tvDetailVehicleInfo.setText(vehText);
        } else {
            binding.tvDetailVehicleInfo.setText(R.string.res_no_vehicle_registered);
        }
    }

    @NonNull
    private String nonEmpty(@Nullable String value) {
        return !TextUtils.isEmpty(value) ? value : "Chưa cập nhật";
    }

    @NonNull
    private String mapError(@Nullable String code) {
        if (Constants.ERR_STUDENT_NOT_FOUND.equals(code)) {
            return "Không tìm thấy hồ sơ sinh viên.";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Bạn không có quyền xem hồ sơ sinh viên này.";
        }
        if (Constants.ERR_NETWORK.equals(code)) {
            return getString(R.string.common_error_network);
        }
        return code != null ? code : "Lỗi tải chi tiết sinh viên.";
    }
}
