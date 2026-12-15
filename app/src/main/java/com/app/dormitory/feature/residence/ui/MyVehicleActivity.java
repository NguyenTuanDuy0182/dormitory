package com.app.dormitory.feature.residence.ui;

import android.app.DatePickerDialog;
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

import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.ResActivityMyVehicleBinding;
import com.app.dormitory.feature.residence.viewmodel.ResidenceViewModel;
import com.app.dormitory.model.Vehicle;

import java.time.LocalDate;
import java.util.Locale;

public class MyVehicleActivity extends AppCompatActivity {

    public static final String EXTRA_STUDENT_ID = "extra_student_id";

    private ResActivityMyVehicleBinding binding;
    private ResidenceViewModel viewModel;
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
        binding.etVehicleRegDate.setText(LocalDate.now().toString());
        binding.etVehicleRegDate.setOnClickListener(v -> openDatePicker());
        binding.btnSaveVehicle.setOnClickListener(v -> saveVehicle());

        observeViewModel();
        viewModel.loadStudentDetail(studentId);
    }

    private void openDatePicker() {
        LocalDate now = LocalDate.now();
        new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            String formatted = String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, dayOfMonth);
            binding.etVehicleRegDate.setText(formatted);
        }, now.getYear(), now.getMonthValue() - 1, now.getDayOfMonth()).show();
    }

    private void observeViewModel() {
        viewModel.getStudentDetailState().observe(this, resource -> {
            if (resource != null && resource.getStatus() == Resource.Status.SUCCESS
                    && resource.getData() != null && resource.getData().getVehicle() != null) {
                Vehicle v = resource.getData().getVehicle();
                binding.etVehiclePlate.setText(v.getRegistrationNo());
                binding.etVehicleLicense.setText(v.getLicense());
                binding.etVehicleInsurance.setText(v.getInsurance());
                binding.etVehiclePuc.setText(v.getPuc());
                if (!TextUtils.isEmpty(v.getRegistrationDate())) {
                    binding.etVehicleRegDate.setText(v.getRegistrationDate());
                }
            }
        });

        viewModel.getVehicleSaveEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setLoading(false);
                viewModel.consumeVehicleSaveEvent();
                Toast.makeText(this, "Đã lưu thông tin phương tiện", Toast.LENGTH_SHORT).show();
                finish();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setLoading(false);
                viewModel.consumeVehicleSaveEvent();
                Toast.makeText(this, mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void saveVehicle() {
        Vehicle vehicle = new Vehicle();
        vehicle.setRegistrationNo(textOf(binding.etVehiclePlate));
        vehicle.setLicense(textOf(binding.etVehicleLicense));
        vehicle.setInsurance(textOf(binding.etVehicleInsurance));
        vehicle.setPuc(textOf(binding.etVehiclePuc));
        vehicle.setRegistrationDate(textOf(binding.etVehicleRegDate));
        viewModel.saveVehicle(studentId, vehicle);
    }

    private void setLoading(boolean loading) {
        binding.pbSaveVehicle.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnSaveVehicle.setEnabled(!loading);
    }

    @NonNull
    private String textOf(@NonNull android.widget.EditText editText) {
        return editText.getText() != null ? editText.getText().toString().trim() : "";
    }

    @NonNull
    private String mapError(@Nullable String code) {
        if (Constants.ERR_DUPLICATE_PLATE.equals(code)) {
            return "Biển số xe này đã được sinh viên khác đăng ký.";
        }
        if (Constants.ERR_VALIDATION.equals(code)) {
            return "Vui lòng nhập đủ biển số, GPLX, bảo hiểm, PUC và ngày (YYYY-MM-DD).";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Bạn không có quyền sửa phương tiện của sinh viên khác.";
        }
        return code != null ? code : "Không thể lưu thông tin phương tiện.";
    }
}
