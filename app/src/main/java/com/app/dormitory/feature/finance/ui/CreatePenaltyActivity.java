package com.app.dormitory.feature.finance.ui;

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
import com.app.dormitory.databinding.FinActivityCreatePenaltyBinding;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.model.Penalty;

public class CreatePenaltyActivity extends AppCompatActivity {

    private FinActivityCreatePenaltyBinding binding;
    private FinanceViewModel viewModel;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = FinActivityCreatePenaltyBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootCreatePenalty, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        viewModel = new ViewModelProvider(this).get(FinanceViewModel.class);
        binding.btnBackCreatePenalty.setOnClickListener(v -> finish());
        binding.btnSubmitCreatePenalty.setOnClickListener(v -> submitPenalty());

        viewModel.getImposePenaltyEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setLoading(false);
                viewModel.consumeImposePenaltyEvent();
                Toast.makeText(this, "Đã lập biên bản phạt", Toast.LENGTH_SHORT).show();
                finish();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setLoading(false);
                viewModel.consumeImposePenaltyEvent();
                Toast.makeText(this, mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void submitPenalty() {
        String studentId = binding.etPenaltyStudentId.getText() != null
                ? binding.etPenaltyStudentId.getText().toString().trim() : "";
        String amountStr = binding.etPenaltyAmount.getText() != null
                ? binding.etPenaltyAmount.getText().toString().trim() : "";
        String desc = binding.etPenaltyDesc.getText() != null
                ? binding.etPenaltyDesc.getText().toString().trim() : "";

        double amount;
        try {
            amount = Double.parseDouble(amountStr);
        } catch (NumberFormatException ex) {
            amount = 0;
        }

        Penalty penalty = new Penalty();
        penalty.setStudentId(studentId);
        penalty.setAmount(amount);
        penalty.setDescription(desc);
        viewModel.imposePenalty(penalty);
    }

    private void setLoading(boolean loading) {
        binding.pbCreatePenalty.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnSubmitCreatePenalty.setEnabled(!loading);
    }

    @NonNull
    private String mapError(@Nullable String code) {
        if (Constants.ERR_STUDENT_NOT_FOUND.equals(code)) {
            return "Không tìm thấy sinh viên với mã này.";
        }
        if (Constants.ERR_VALIDATION.equals(code)) {
            return "Số tiền phải > 0 và mô tả tối thiểu 5 ký tự.";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Bạn không có quyền lập biên bản phạt.";
        }
        return code != null ? code : "Không thể lập biên bản phạt.";
    }
}
