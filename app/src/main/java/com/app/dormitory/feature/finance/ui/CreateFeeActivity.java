package com.app.dormitory.feature.finance.ui;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.core.FormatUtils;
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
        binding.tilFeeDueDate.setEndIconOnClickListener(v -> openDatePicker());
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
                binding.tvCreateFeeError.setText(
                        FormatUtils.mapError(resource.getMessage(), "Không thể tạo hóa đơn."));
                binding.tvCreateFeeError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void openDatePicker() {
        DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            selectedDueDate = LocalDate.of(year, month + 1, dayOfMonth);
            binding.etFeeDueDate.setText(
                    String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, dayOfMonth));
            binding.tilFeeDueDate.setError(null);
        }, selectedDueDate.getYear(), selectedDueDate.getMonthValue() - 1, selectedDueDate.getDayOfMonth());
        dialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000L);
        dialog.show();
    }

    private void submitFee() {
        binding.tvCreateFeeError.setVisibility(View.GONE);
        binding.tilFeeStudentId.setError(null);
        binding.tilFeeAmount.setError(null);

        String studentId = binding.etFeeStudentId.getText() != null
                ? binding.etFeeStudentId.getText().toString().trim() : "";
        String amountStr = binding.etFeeAmount.getText() != null
                ? binding.etFeeAmount.getText().toString().trim() : "";

        boolean valid = true;
        if (TextUtils.isEmpty(studentId)) {
            binding.tilFeeStudentId.setError("Vui lòng nhập MSSV hoặc UID sinh viên");
            valid = false;
        }
        double amount = 0;
        if (TextUtils.isEmpty(amountStr)) {
            binding.tilFeeAmount.setError("Vui lòng nhập số tiền");
            valid = false;
        } else {
            try {
                amount = Double.parseDouble(amountStr);
                if (amount <= 0) {
                    binding.tilFeeAmount.setError("Số tiền phải lớn hơn 0");
                    valid = false;
                }
            } catch (NumberFormatException ex) {
                binding.tilFeeAmount.setError("Số tiền không hợp lệ");
                valid = false;
            }
        }
        if (!valid) {
            return;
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
        binding.tvSubmitCreateFee.setVisibility(loading ? View.INVISIBLE : View.VISIBLE);
        binding.btnSubmitCreateFee.setEnabled(!loading);
    }
}
