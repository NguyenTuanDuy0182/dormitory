package com.app.dormitory.feature.finance.ui;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.FinActivityPenaltyDetailBinding;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.model.Penalty;

public class PenaltyDetailActivity extends AppCompatActivity {

    public static final String EXTRA_PENALTY_ID = "extra_penalty_id";

    private static final String[] STATUS_CODES = {
            Constants.STATUS_UNPAID,
            Constants.STATUS_WAIVED
    };

    private static final String[] STATUS_LABELS = {
            "Chưa nộp (UNPAID)",
            "Miễn phạt (WAIVED)"
    };

    private FinActivityPenaltyDetailBinding binding;
    private FinanceViewModel financeViewModel;

    private String penaltyId;
    private String selectedEditStatus = Constants.STATUS_UNPAID;
    private boolean isActionLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = FinActivityPenaltyDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.penaltyDetailRoot, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        penaltyId = getIntent().getStringExtra(EXTRA_PENALTY_ID);
        if (TextUtils.isEmpty(penaltyId)) {
            finish();
            return;
        }

        financeViewModel = new ViewModelProvider(this).get(FinanceViewModel.class);

        binding.btnBackPenaltyDetail.setOnClickListener(v -> finish());
        binding.etEditPenaltyStatus.setOnClickListener(v -> showStatusPicker());
        binding.tilEditPenaltyStatus.setEndIconOnClickListener(v -> showStatusPicker());

        binding.btnCollectPenalty.setOnClickListener(v -> {
            if (!isActionLoading) {
                handleCollectPenalty();
            }
        });
        binding.btnUpdatePenalty.setOnClickListener(v -> {
            if (!isActionLoading) {
                handleUpdatePenalty();
            }
        });

        observeDetail();
        observeCollectEvent();
        observeUpdateEvent();
        financeViewModel.loadPenaltyDetail(penaltyId);
    }

    private void observeDetail() {
        financeViewModel.getPenaltyDetailState().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbPenaltyDetailLoading.setVisibility(View.VISIBLE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS && resource.getData() != null) {
                binding.pbPenaltyDetailLoading.setVisibility(View.GONE);
                bindPenalty(resource.getData());
            } else {
                binding.pbPenaltyDetailLoading.setVisibility(View.GONE);
                Toast.makeText(
                        this,
                        FinanceFormatHelper.mapFinanceError(resource.getMessage(), "Không tải được khoản phạt."),
                        Toast.LENGTH_SHORT
                ).show();
            }
        });
    }

    private void bindPenalty(@NonNull Penalty item) {
        binding.tvPenaltyDetailAmount.setText(FinanceFormatHelper.formatCurrency(item.getAmount()));
        FinanceFormatHelper.applyPenaltyStatusBadge(this, binding.tvPenaltyDetailStatus, item.getStatus());

        String student = TextUtils.isEmpty(item.getStudentName())
                ? item.getStudentId()
                : item.getStudentName() + " (" + item.getStudentId() + ")";
        binding.tvPenaltyDetailStudent.setText("Sinh viên: " + student);
        binding.tvPenaltyDetailDate.setText("Ngày lập: " + FinanceFormatHelper.formatDate(item.getDateMillis()));
        binding.tvPenaltyDetailDesc.setText(item.getDescription());

        if (Constants.STATUS_PAID.equals(item.getStatus())) {
            String collector = !TextUtils.isEmpty(item.getWardenName())
                    ? item.getWardenName()
                    : (!TextUtils.isEmpty(item.getWardenId()) ? item.getWardenId() : "Warden");
            String receipt = TextUtils.isEmpty(item.getReceiptNo()) ? "" : " • Biên lai: " + item.getReceiptNo();
            binding.tvPenaltyDetailCollected.setText("Người thu: " + collector + receipt);
            binding.tvPenaltyDetailCollected.setVisibility(View.VISIBLE);

            binding.tvPenaltyPaidNotice.setVisibility(View.VISIBLE);
            binding.collectPenaltyPanel.setVisibility(View.GONE);
            binding.editPenaltyPanel.setVisibility(View.GONE);
            return;
        }

        binding.tvPenaltyDetailCollected.setVisibility(View.GONE);
        binding.tvPenaltyPaidNotice.setVisibility(View.GONE);

        String role = SessionManager.getInstance().getRole();
        boolean canManage = Constants.ROLE_ADMIN.equals(role) || Constants.ROLE_WARDEN.equals(role);
        if (!canManage) {
            binding.collectPenaltyPanel.setVisibility(View.GONE);
            binding.editPenaltyPanel.setVisibility(View.GONE);
            return;
        }

        binding.collectPenaltyPanel.setVisibility(
                Constants.STATUS_UNPAID.equals(item.getStatus()) ? View.VISIBLE : View.GONE);
        binding.editPenaltyPanel.setVisibility(View.VISIBLE);

        selectedEditStatus = Constants.STATUS_WAIVED.equals(item.getStatus())
                ? Constants.STATUS_WAIVED
                : Constants.STATUS_UNPAID;
        binding.etEditPenaltyStatus.setText(
                Constants.STATUS_WAIVED.equals(selectedEditStatus) ? STATUS_LABELS[1] : STATUS_LABELS[0]);
        binding.etEditPenaltyAmount.setText(String.valueOf((long) item.getAmount()));
        binding.etEditPenaltyDesc.setText(item.getDescription());
    }

    private void showStatusPicker() {
        new AlertDialog.Builder(this)
                .setTitle("Chọn trạng thái điều chỉnh")
                .setItems(STATUS_LABELS, (dialog, which) -> {
                    selectedEditStatus = STATUS_CODES[which];
                    binding.etEditPenaltyStatus.setText(STATUS_LABELS[which]);
                    if (Constants.STATUS_WAIVED.equals(selectedEditStatus)) {
                        binding.etEditPenaltyAmount.setText("0");
                    }
                })
                .show();
    }

    private void handleCollectPenalty() {
        binding.tvCollectPenaltyError.setVisibility(View.GONE);
        SessionManager session = SessionManager.getInstance();
        String wardenId = !TextUtils.isEmpty(session.getProfileId())
                ? session.getProfileId()
                : session.getUid();
        if (TextUtils.isEmpty(wardenId)) {
            binding.tvCollectPenaltyError.setText("Không xác định được tài khoản Warden/Admin.");
            binding.tvCollectPenaltyError.setVisibility(View.VISIBLE);
            return;
        }
        String receiptNo = binding.etReceiptNo.getText() == null
                ? null
                : binding.etReceiptNo.getText().toString().trim();
        financeViewModel.collectPenalty(penaltyId, wardenId, TextUtils.isEmpty(receiptNo) ? null : receiptNo);
    }

    private void handleUpdatePenalty() {
        binding.tvEditPenaltyError.setVisibility(View.GONE);
        binding.tilEditPenaltyAmount.setError(null);
        binding.tilEditPenaltyDesc.setError(null);

        String amountStr = binding.etEditPenaltyAmount.getText() == null
                ? ""
                : binding.etEditPenaltyAmount.getText().toString().trim();
        String desc = binding.etEditPenaltyDesc.getText() == null
                ? ""
                : binding.etEditPenaltyDesc.getText().toString().trim();

        boolean waiving = Constants.STATUS_WAIVED.equals(selectedEditStatus);
        double newAmount = 0;
        if (!waiving) {
            try {
                newAmount = Double.parseDouble(amountStr);
                if (newAmount <= 0) {
                    binding.tilEditPenaltyAmount.setError("Số tiền phải lớn hơn 0");
                    return;
                }
            } catch (NumberFormatException ex) {
                binding.tilEditPenaltyAmount.setError("Số tiền không hợp lệ");
                return;
            }
        }
        if (desc.length() < 5) {
            binding.tilEditPenaltyDesc.setError("Lý do / mô tả tối thiểu 5 ký tự");
            return;
        }

        financeViewModel.updatePenalty(penaltyId, newAmount, selectedEditStatus, desc);
    }

    private void observeCollectEvent() {
        financeViewModel.getCollectPenaltyEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setCollectLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setCollectLoading(false);
                Toast.makeText(this, "Đã xác nhận thu tiền phạt", Toast.LENGTH_SHORT).show();
                finish();
            } else {
                setCollectLoading(false);
                binding.tvCollectPenaltyError.setText(
                        FinanceFormatHelper.mapFinanceError(resource.getMessage(), "Thu phạt thất bại."));
                binding.tvCollectPenaltyError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void observeUpdateEvent() {
        financeViewModel.getUpdatePenaltyEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setUpdateLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setUpdateLoading(false);
                Toast.makeText(this, "Đã cập nhật khoản phạt", Toast.LENGTH_SHORT).show();
                financeViewModel.loadPenaltyDetail(penaltyId);
            } else {
                setUpdateLoading(false);
                binding.tvEditPenaltyError.setText(
                        FinanceFormatHelper.mapFinanceError(resource.getMessage(), "Cập nhật thất bại."));
                binding.tvEditPenaltyError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void setCollectLoading(boolean loading) {
        isActionLoading = loading;
        binding.btnCollectPenalty.setEnabled(!loading);
        binding.tvCollectPenalty.setVisibility(loading ? View.INVISIBLE : View.VISIBLE);
        binding.pbCollectPenalty.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void setUpdateLoading(boolean loading) {
        isActionLoading = loading;
        binding.btnUpdatePenalty.setEnabled(!loading);
        binding.tvUpdatePenalty.setVisibility(loading ? View.INVISIBLE : View.VISIBLE);
        binding.pbUpdatePenalty.setVisibility(loading ? View.VISIBLE : View.GONE);
    }
}
