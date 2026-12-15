package com.app.dormitory.feature.finance.ui;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.core.Resource;
import com.app.dormitory.databinding.FinActivityCreatePenaltyBinding;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.model.Penalty;
import com.google.firebase.Timestamp;

public class CreatePenaltyActivity extends AppCompatActivity {

    private FinActivityCreatePenaltyBinding binding;
    private FinanceViewModel financeViewModel;
    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = FinActivityCreatePenaltyBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.createPenaltyRoot, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        financeViewModel = new ViewModelProvider(this).get(FinanceViewModel.class);

        binding.btnBackCreatePenalty.setOnClickListener(v -> finish());
        binding.btnSubmitCreatePenalty.setOnClickListener(v -> {
            if (!isLoading) {
                handleSubmit();
            }
        });

        observeImposeEvent();
    }

    private void handleSubmit() {
        binding.tvCreatePenaltyError.setVisibility(View.GONE);
        binding.tilPenaltyStudentId.setError(null);
        binding.tilPenaltyAmount.setError(null);
        binding.tilPenaltyDesc.setError(null);

        String studentKey = binding.etPenaltyStudentId.getText() == null
                ? ""
                : binding.etPenaltyStudentId.getText().toString().trim();
        String amountStr = binding.etPenaltyAmount.getText() == null
                ? ""
                : binding.etPenaltyAmount.getText().toString().trim();
        String desc = binding.etPenaltyDesc.getText() == null
                ? ""
                : binding.etPenaltyDesc.getText().toString().trim();

        boolean valid = true;
        if (TextUtils.isEmpty(studentKey)) {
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
        penalty.setStudentId(studentKey);
        penalty.setAmount(amount);
        penalty.setDescription(desc);
        penalty.setDate(Timestamp.now());
        financeViewModel.imposePenalty(penalty);
    }

    private void observeImposeEvent() {
        financeViewModel.getImposePenaltyEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setLoading(false);
                Toast.makeText(this, "Đã lập biên bản phạt", Toast.LENGTH_SHORT).show();
                finish();
            } else {
                setLoading(false);
                binding.tvCreatePenaltyError.setText(
                        FinanceFormatHelper.mapFinanceError(resource.getMessage(), "Lập phạt thất bại."));
                binding.tvCreatePenaltyError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void setLoading(boolean loading) {
        isLoading = loading;
        binding.btnSubmitCreatePenalty.setEnabled(!loading);
        binding.tvSubmitCreatePenalty.setVisibility(loading ? View.INVISIBLE : View.VISIBLE);
        binding.pbSubmitCreatePenalty.setVisibility(loading ? View.VISIBLE : View.GONE);
    }
}
