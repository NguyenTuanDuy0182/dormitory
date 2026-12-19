package com.app.dormitory.feature.finance.ui;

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
                binding.tvCreatePenaltyError.setText(
                        FormatUtils.mapError(resource.getMessage(), "Không thể lập biên bản phạt."));
                binding.tvCreatePenaltyError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void submitPenalty() {
        binding.tvCreatePenaltyError.setVisibility(View.GONE);
        binding.tilPenaltyStudentId.setError(null);
        binding.tilPenaltyAmount.setError(null);
        binding.tilPenaltyDesc.setError(null);

        String studentId = binding.etPenaltyStudentId.getText() != null
                ? binding.etPenaltyStudentId.getText().toString().trim() : "";
        String amountStr = binding.etPenaltyAmount.getText() != null
                ? binding.etPenaltyAmount.getText().toString().trim() : "";
        String desc = binding.etPenaltyDesc.getText() != null
                ? binding.etPenaltyDesc.getText().toString().trim() : "";

        boolean valid = true;
        if (TextUtils.isEmpty(studentId)) {
            binding.tilPenaltyStudentId.setError("Vui lòng nhập MSSV hoặc UID sinh viên");
            valid = false;
        }
        double amount = 0;
        if (TextUtils.isEmpty(amountStr)) {
            binding.tilPenaltyAmount.setError("Vui lòng nhập số tiền phạt");
            valid = false;
        } else {
            try {
                amount = Double.parseDouble(amountStr);
                if (amount <= 0) {
                    binding.tilPenaltyAmount.setError("Số tiền phải lớn hơn 0");
                    valid = false;
                }
            } catch (NumberFormatException ex) {
                binding.tilPenaltyAmount.setError("Số tiền không hợp lệ");
                valid = false;
            }
        }
        if (desc.length() < 5) {
            binding.tilPenaltyDesc.setError("Nội dung vi phạm tối thiểu 5 ký tự");
            valid = false;
        }
        if (!valid) {
            return;
        }

        Penalty penalty = new Penalty();
        penalty.setStudentId(studentId);
        penalty.setAmount(amount);
        penalty.setDescription(desc);
        viewModel.imposePenalty(penalty);
    }

    private void setLoading(boolean loading) {
        binding.pbCreatePenalty.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.tvSubmitCreatePenalty.setVisibility(loading ? View.INVISIBLE : View.VISIBLE);
        binding.btnSubmitCreatePenalty.setEnabled(!loading);
    }
}
