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

import com.app.dormitory.core.Resource;
import com.app.dormitory.databinding.FinActivityCreateFeeBinding;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.model.Fee;
import com.google.firebase.Timestamp;

import java.util.Calendar;
import java.util.Date;

public class CreateFeeActivity extends AppCompatActivity {

    private FinActivityCreateFeeBinding binding;
    private FinanceViewModel financeViewModel;

    @Nullable
    private Timestamp selectedDueDate;
    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = FinActivityCreateFeeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.createFeeRoot, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        financeViewModel = new ViewModelProvider(this).get(FinanceViewModel.class);

        binding.btnBackCreateFee.setOnClickListener(v -> finish());
        binding.etFeeDueDate.setOnClickListener(v -> showDatePicker());
        binding.tilFeeDueDate.setEndIconOnClickListener(v -> showDatePicker());
        binding.btnSubmitCreateFee.setOnClickListener(v -> {
            if (!isLoading) {
                handleSubmit();
            }
        });

        observeCreateFeeEvent();
    }

    private void showDatePicker() {
        Calendar cal = Calendar.getInstance();
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    Calendar picked = Calendar.getInstance();
                    picked.set(year, month, dayOfMonth, 23, 59, 59);
                    picked.set(Calendar.MILLISECOND, 0);
                    selectedDueDate = new Timestamp(new Date(picked.getTimeInMillis()));
                    binding.etFeeDueDate.setText(FinanceFormatHelper.formatDate(picked.getTimeInMillis()));
                    binding.tilFeeDueDate.setError(null);
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        );
        dialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000L);
        dialog.show();
    }

    private void handleSubmit() {
        binding.tvCreateFeeError.setVisibility(View.GONE);
        binding.tilFeeStudentId.setError(null);
        binding.tilFeeAmount.setError(null);
        binding.tilFeeDueDate.setError(null);

        String studentKey = binding.etFeeStudentId.getText() == null
                ? ""
                : binding.etFeeStudentId.getText().toString().trim();
        String amountStr = binding.etFeeAmount.getText() == null
                ? ""
                : binding.etFeeAmount.getText().toString().trim();

        boolean valid = true;
        if (TextUtils.isEmpty(studentKey)) {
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
        if (selectedDueDate == null) {
            binding.tilFeeDueDate.setError("Vui lòng chọn hạn thanh toán");
            valid = false;
        }
        if (!valid) {
            return;
        }

        Fee fee = new Fee();
        fee.setStudentId(studentKey);
        fee.setAmount(amount);
        fee.setDueDate(selectedDueDate);
        financeViewModel.createFee(fee);
    }

    private void observeCreateFeeEvent() {
        financeViewModel.getCreateFeeEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setLoading(false);
                Toast.makeText(this, "Đã tạo hóa đơn mới", Toast.LENGTH_SHORT).show();
                finish();
            } else {
                setLoading(false);
                binding.tvCreateFeeError.setText(
                        FinanceFormatHelper.mapFinanceError(resource.getMessage(), "Tạo hóa đơn thất bại."));
                binding.tvCreateFeeError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void setLoading(boolean loading) {
        isLoading = loading;
        binding.btnSubmitCreateFee.setEnabled(!loading);
        binding.tvSubmitCreateFee.setVisibility(loading ? View.INVISIBLE : View.VISIBLE);
        binding.pbSubmitCreateFee.setVisibility(loading ? View.VISIBLE : View.GONE);
    }
}
