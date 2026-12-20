package com.app.dormitory.feature.residence.ui;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.ResActivityMyVehicleBinding;
import com.app.dormitory.databinding.ResDialogAddVehicleBinding;
import com.app.dormitory.feature.residence.ui.adapter.VehicleAdapter;
import com.app.dormitory.feature.residence.viewmodel.ResidenceViewModel;
import com.app.dormitory.model.Vehicle;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MyVehicleActivity extends AppCompatActivity {

    public static final String EXTRA_STUDENT_ID = "extra_student_id";

    private ResActivityMyVehicleBinding binding;
    private ResidenceViewModel viewModel;
    private VehicleAdapter adapter;
    private String studentId;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ResActivityMyVehicleBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootMyVehicle, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        studentId = getIntent().getStringExtra(EXTRA_STUDENT_ID);
        if (TextUtils.isEmpty(studentId)) {
            studentId = SessionManager.getInstance().getUid();
        }
        if (TextUtils.isEmpty(studentId)) {
            finish();
            return;
        }

        viewModel = new ViewModelProvider(this).get(ResidenceViewModel.class);

        binding.btnBackMyVehicle.setOnClickListener(v -> finish());
        binding.fabAddVehicle.setOnClickListener(v -> showAddVehicleDialog());

        adapter = new VehicleAdapter(false, new VehicleAdapter.OnVehicleActionListener() {
            @Override
            public void onItemClick(@NonNull Vehicle vehicle) {
                showVehicleDetail(vehicle);
            }

            @Override
            public void onApprove(@NonNull Vehicle vehicle) {
                viewModel.reviewVehicle(vehicle.getVehicleId(), Constants.STATUS_APPROVED, null);
            }

            @Override
            public void onReject(@NonNull Vehicle vehicle) {
                confirmReject(vehicle);
            }

            @Override
            public void onDelete(@NonNull Vehicle vehicle) {
                confirmDelete(vehicle);
            }
        });

        binding.rvMyVehicles.setLayoutManager(new LinearLayoutManager(this));
        binding.rvMyVehicles.setAdapter(adapter);

        observeViewModel();
        viewModel.loadVehicles(buildStudentQueryIds(), null);
    }

    @NonNull
    private List<String> buildStudentQueryIds() {
        Set<String> ids = new LinkedHashSet<>();
        if (!TextUtils.isEmpty(studentId)) {
            ids.add(studentId.trim());
        }
        SessionManager session = SessionManager.getInstance();
        if (Constants.ROLE_STUDENT.equals(session.getRole())) {
            if (!TextUtils.isEmpty(session.getUid())) {
                ids.add(session.getUid().trim());
            }
            if (!TextUtils.isEmpty(session.getProfileId())) {
                ids.add(session.getProfileId().trim());
            }
        }
        return new ArrayList<>(ids);
    }

    private void observeViewModel() {
        viewModel.getVehiclesState().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbMyVehicles.setVisibility(View.VISIBLE);
                binding.tvMyVehiclesEmpty.setVisibility(View.GONE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbMyVehicles.setVisibility(View.GONE);
                List<Vehicle> list = resource.getData() != null
                        ? resource.getData() : Collections.emptyList();
                adapter.submitList(list);
                binding.tvMyVehiclesEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbMyVehicles.setVisibility(View.GONE);
                binding.tvMyVehiclesEmpty.setVisibility(View.VISIBLE);
                Toast.makeText(this, mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });

        viewModel.getVehicleSaveEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS) {
                viewModel.consumeVehicleSaveEvent();
                boolean isStudent = Constants.ROLE_STUDENT.equals(SessionManager.getInstance().getRole());
                Toast.makeText(this,
                        isStudent ? "Đã gửi đăng ký xe, chờ Ban quản lý duyệt" : "Đã thêm phương tiện",
                        Toast.LENGTH_LONG).show();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                viewModel.consumeVehicleSaveEvent();
                Toast.makeText(this, mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });

        viewModel.getReviewVehicleEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS) {
                viewModel.consumeReviewVehicleEvent();
                Toast.makeText(this, "Đã cập nhật trạng thái duyệt xe", Toast.LENGTH_SHORT).show();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                viewModel.consumeReviewVehicleEvent();
                Toast.makeText(this, mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });

        viewModel.getDeleteVehicleEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS) {
                viewModel.consumeDeleteVehicleEvent();
                Toast.makeText(this, "Đã hủy đăng ký xe", Toast.LENGTH_SHORT).show();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                viewModel.consumeDeleteVehicleEvent();
                Toast.makeText(this, mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showAddVehicleDialog() {
        ResDialogAddVehicleBinding dialogBinding = ResDialogAddVehicleBinding.inflate(getLayoutInflater());
        dialogBinding.etDialogVehicleRegDate.setText(LocalDate.now().toString());
        dialogBinding.etDialogVehicleRegDate.setOnClickListener(v -> openDatePicker(dialogBinding.etDialogVehicleRegDate));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.res_title_add_vehicle)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.res_btn_save_vehicle, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Vehicle vehicle = new Vehicle();
            vehicle.setRegistrationNo(textOf(dialogBinding.etDialogVehiclePlate));
            vehicle.setLicense(textOf(dialogBinding.etDialogVehicleLicense));
            vehicle.setInsurance(textOf(dialogBinding.etDialogVehicleInsurance));
            vehicle.setPuc(textOf(dialogBinding.etDialogVehiclePuc));
            vehicle.setRegistrationDate(textOf(dialogBinding.etDialogVehicleRegDate));

            if (TextUtils.isEmpty(vehicle.getRegistrationNo())
                    || TextUtils.isEmpty(vehicle.getLicense())
                    || TextUtils.isEmpty(vehicle.getInsurance())
                    || TextUtils.isEmpty(vehicle.getPuc())
                    || TextUtils.isEmpty(vehicle.getRegistrationDate())) {
                Toast.makeText(this, "Vui lòng nhập đầy đủ thông tin xe.", Toast.LENGTH_SHORT).show();
                return;
            }
            viewModel.addVehicle(studentId, vehicle);
            dialog.dismiss();
        }));
        dialog.show();
    }

    private void showVehicleDetail(@NonNull Vehicle v) {
        StringBuilder msg = new StringBuilder();
        msg.append("Biển số: ").append(nonEmpty(v.getRegistrationNo())).append("\n");
        msg.append("GPLX: ").append(nonEmpty(v.getLicense())).append("\n");
        msg.append("Bảo hiểm: ").append(nonEmpty(v.getInsurance())).append("\n");
        msg.append("Mã kiểm định: ").append(nonEmpty(v.getPuc())).append("\n");
        msg.append("Ngày đăng ký: ").append(nonEmpty(v.getRegistrationDate())).append("\n");
        msg.append("Trạng thái: ").append(VehicleAdapter.formatStatus(this, v.getStatus()));
        if (!TextUtils.isEmpty(v.getReviewNote())) {
            msg.append("\nGhi chú: ").append(v.getReviewNote());
        }
        new AlertDialog.Builder(this)
                .setTitle(nonEmpty(v.getRegistrationNo()))
                .setMessage(msg.toString())
                .setPositiveButton("Đóng", null)
                .show();
    }

    private void confirmReject(@NonNull Vehicle vehicle) {
        EditText input = new EditText(this);
        input.setHint("Lý do từ chối (tùy chọn)");
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad / 2, pad, pad / 2);
        new AlertDialog.Builder(this)
                .setTitle("Từ chối đăng ký xe")
                .setView(input)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.res_btn_reject_vehicle, (d, w) ->
                        viewModel.reviewVehicle(vehicle.getVehicleId(), Constants.STATUS_REJECTED,
                                input.getText() != null ? input.getText().toString().trim() : null))
                .show();
    }

    private void confirmDelete(@NonNull Vehicle vehicle) {
        new AlertDialog.Builder(this)
                .setTitle("Hủy đăng ký xe")
                .setMessage("Bạn có chắc muốn hủy đăng ký xe " + nonEmpty(vehicle.getRegistrationNo()) + "?")
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.res_btn_delete_vehicle, (d, w) ->
                        viewModel.deleteVehicle(vehicle.getVehicleId()))
                .show();
    }

    private void openDatePicker(@NonNull EditText target) {
        LocalDate now = LocalDate.now();
        new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            String formatted = String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, dayOfMonth);
            target.setText(formatted);
        }, now.getYear(), now.getMonthValue() - 1, now.getDayOfMonth()).show();
    }

    @NonNull
    private String textOf(@NonNull EditText editText) {
        return editText.getText() != null ? editText.getText().toString().trim() : "";
    }

    @NonNull
    private String nonEmpty(@Nullable String value) {
        return !TextUtils.isEmpty(value) ? value : "—";
    }

    @NonNull
    private String mapError(@Nullable String code) {
        if (Constants.ERR_DUPLICATE_PLATE.equals(code)) {
            return "Biển số xe này đã được đăng ký.";
        }
        if (Constants.ERR_VALIDATION.equals(code)) {
            return "Vui lòng nhập đủ biển số, GPLX, bảo hiểm, mã kiểm định và ngày (YYYY-MM-DD).";
        }
        if (Constants.ERR_CANNOT_CANCEL_APPROVED.equals(code)) {
            return "Xe đã được duyệt, không thể tự hủy.";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Bạn không có quyền thực hiện thao tác này.";
        }
        return code != null ? code : "Không thể xử lý yêu cầu phương tiện.";
    }
}
