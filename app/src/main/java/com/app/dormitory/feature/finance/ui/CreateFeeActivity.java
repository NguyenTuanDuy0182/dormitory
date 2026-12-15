package com.app.dormitory.feature.finance.ui;

import android.app.DatePickerDialog;
import android.os.Bundle;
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
import com.app.dormitory.databinding.FinActivityCreateFeeBinding;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.model.Fee;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;

public class CreateFeeActivity extends AppCompatActivity {

    private FinActivityCreateFeeBinding binding;
    private FinanceViewModel viewModel;
    private LocalDate selectedDueDate = LocalDate.now().plusDays(7);

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = FinActivityCreateFeeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootCreateFee, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        viewModel = new ViewModelProvider(this).get(FinanceViewModel.class);

        binding.btnBackCreateFee.setOnClickListener(v -> finish());
        binding.etFeeDueDate.setText(selectedDueDate.toString());
        binding.etFeeDueDate.setOnClickListener(v -> openDatePicker());
        binding.btnSubmitCreateFee.setOnClickListener(v -> submitFee());

        viewModel.getCreateFeeEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setLoading(false);
                viewModel.consumeCreateFeeEvent();
                Toast.makeText(this, "Đã tạo hóa đơn mới", Toast.LENGTH_SHORT).show();
                finish();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setLoading(false);
                viewModel.consumeCreateFeeEvent();
                Toast.makeText(this, mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void openDatePicker() {
        DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            selectedDueDate = LocalDate.of(year, month + 1, dayOfMonth);
            binding.etFeeDueDate.setText(
                    String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, dayOfMonth));
        }, selectedDueDate.getYear(), selectedDueDate.getMonthValue() - 1, selectedDueDate.getDayOfMonth());
        dialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000L);
        dialog.show();
    }

    private void submitFee() {
        String studentId = binding.etFeeStudentId.getText() != null
                ? binding.etFeeStudentId.getText().toString().trim() : "";
        String amountStr = binding.etFeeAmount.getText() != null
                ? binding.etFeeAmount.getText().toString().trim() : "";

        double amount;
        try {
            amount = Double.parseDouble(amountStr);
        } catch (NumberFormatException ex) {
            amount = 0;
        }

        Fee fee = new Fee();
        fee.setStudentId(studentId);
        fee.setAmount(amount);
        long dueMillis = selectedDueDate.atTime(23, 59)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        fee.setDueTimeMillis(dueMillis);

        viewModel.createFee(fee);
    }

    private void setLoading(boolean loading) {
        binding.pbCreateFee.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnSubmitCreateFee.setEnabled(!loading);
    }

    @NonNull
    private String mapError(@Nullable String code) {
        if (Constants.ERR_STUDENT_NOT_FOUND.equals(code)) {
            return "Không tìm thấy sinh viên với mã này.";
        }
        if (Constants.ERR_INVALID_AMOUNT.equals(code)) {
            return "Số tiền phải lớn hơn 0.";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Chỉ Admin được phép tạo hóa đơn.";
        }
        if (Constants.ERR_VALIDATION.equals(code)) {
            return "Vui lòng nhập đầy đủ mã SV và hạn nộp hợp lệ (>= hôm nay).";
        }
        return code != null ? code : "Không thể tạo hóa đơn.";
    }
}
