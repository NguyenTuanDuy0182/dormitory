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
import com.app.dormitory.databinding.FinActivityFeeDetailBinding;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.model.Fee;

public class FeeDetailActivity extends AppCompatActivity {

    public static final String EXTRA_FEE_ID = "extra_fee_id";

    private static final String[] PAYMENT_CODES = {
            Constants.PAYMENT_METHOD_BANK_TRANSFER,
            Constants.PAYMENT_METHOD_MOMO,
            Constants.PAYMENT_METHOD_CASH
    };

    private static final String[] PAYMENT_LABELS = {
            "Chuyển khoản ngân hàng (BANK_TRANSFER)",
            "Ví MoMo (MOMO)",
            "Tiền mặt (CASH)"
    };

    private FinActivityFeeDetailBinding binding;
    private FinanceViewModel financeViewModel;

    private String feeId;
    private String selectedPaymentMethod = Constants.PAYMENT_METHOD_BANK_TRANSFER;
    private boolean isActionLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = FinActivityFeeDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.feeDetailRoot, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        feeId = getIntent().getStringExtra(EXTRA_FEE_ID);
        if (TextUtils.isEmpty(feeId)) {
            finish();
            return;
        }

        financeViewModel = new ViewModelProvider(this).get(FinanceViewModel.class);

        binding.btnBackFeeDetail.setOnClickListener(v -> finish());
        binding.etPaymentMethod.setText(PAYMENT_LABELS[0]);
        binding.etPaymentMethod.setOnClickListener(v -> showPaymentMethodPicker());
        binding.tilPaymentMethod.setEndIconOnClickListener(v -> showPaymentMethodPicker());

        binding.btnSubmitPayment.setOnClickListener(v -> {
            if (!isActionLoading) {
                handleSubmitPayment();
            }
        });

        binding.btnConfirmCollectFee.setOnClickListener(v -> {
            if (!isActionLoading) {
                handleConfirmCollect();
            }
        });

        observeDetail();
        observePayEvent();
        observeCollectEvent();
        financeViewModel.loadFeeDetail(feeId);
    }

    private void observeDetail() {
        financeViewModel.getFeeDetailState().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbFeeDetailLoading.setVisibility(View.VISIBLE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS && resource.getData() != null) {
                binding.pbFeeDetailLoading.setVisibility(View.GONE);
                bindFee(resource.getData());
            } else {
                binding.pbFeeDetailLoading.setVisibility(View.GONE);
                Toast.makeText(
                        this,
                        FinanceFormatHelper.mapFinanceError(resource.getMessage(), "Không tải được hóa đơn."),
                        Toast.LENGTH_SHORT
                ).show();
            }
        });
    }

    private void bindFee(@NonNull Fee item) {
        binding.tvFeeDetailAmount.setText(FinanceFormatHelper.formatCurrency(item.getAmount()));
        FinanceFormatHelper.applyFeeStatusBadge(
                this, binding.tvFeeDetailStatus, item.getStatus(), item.isOverdue());

        String student = TextUtils.isEmpty(item.getStudentName())
                ? item.getStudentId()
                : item.getStudentName() + " (" + item.getStudentId() + ")";
        binding.tvFeeDetailStudent.setText("Sinh viên: " + student);
        binding.tvFeeDetailDue.setText("Hạn thanh toán: " + FinanceFormatHelper.formatDate(item.getDueDateMillis()));

        if (!TextUtils.isEmpty(item.getTxRef())) {
            String method = TextUtils.isEmpty(item.getPaymentMethod()) ? "" : item.getPaymentMethod() + " • ";
            binding.tvFeeDetailPayment.setText("Giao dịch: " + method + item.getTxRef());
        } else {
            binding.tvFeeDetailPayment.setText("Giao dịch: Chưa gửi xác nhận thanh toán");
        }

        if (Constants.STATUS_PAID.equals(item.getStatus())) {
            String collector = !TextUtils.isEmpty(item.getAdminName())
                    ? item.getAdminName()
                    : (!TextUtils.isEmpty(item.getAdminId()) ? item.getAdminId() : "Admin");
            String note = TextUtils.isEmpty(item.getCollectedNote()) ? "" : "\nGhi chú: " + item.getCollectedNote();
            binding.tvFeeDetailCollected.setText("Người thu: " + collector + note);
            binding.tvFeeDetailCollected.setVisibility(View.VISIBLE);

            binding.tvFeePaidNotice.setVisibility(View.VISIBLE);
            binding.studentPayPanel.setVisibility(View.GONE);
            binding.adminCollectPanel.setVisibility(View.GONE);
            return;
        }

        binding.tvFeeDetailCollected.setVisibility(View.GONE);
        binding.tvFeePaidNotice.setVisibility(View.GONE);

        String role = SessionManager.getInstance().getRole();
        if (Constants.ROLE_STUDENT.equals(role)) {
            binding.studentPayPanel.setVisibility(View.VISIBLE);
            binding.adminCollectPanel.setVisibility(View.GONE);
            if (!TextUtils.isEmpty(item.getTxRef())) {
                binding.etTxRef.setText(item.getTxRef());
            }
        } else if (Constants.ROLE_ADMIN.equals(role)) {
            binding.studentPayPanel.setVisibility(View.GONE);
            binding.adminCollectPanel.setVisibility(View.VISIBLE);
        } else {
            binding.studentPayPanel.setVisibility(View.GONE);
            binding.adminCollectPanel.setVisibility(View.GONE);
        }
    }

    private void showPaymentMethodPicker() {
        new AlertDialog.Builder(this)
                .setTitle("Chọn phương thức thanh toán")
                .setItems(PAYMENT_LABELS, (dialog, which) -> {
                    selectedPaymentMethod = PAYMENT_CODES[which];
                    binding.etPaymentMethod.setText(PAYMENT_LABELS[which]);
                    binding.tilPaymentMethod.setError(null);
                })
                .show();
    }

    private void handleSubmitPayment() {
        binding.tvPayError.setVisibility(View.GONE);
        binding.tilTxRef.setError(null);

        String txRef = binding.etTxRef.getText() == null
                ? ""
                : binding.etTxRef.getText().toString().trim();
        if (txRef.length() < 4) {
            binding.tilTxRef.setError("Mã giao dịch tối thiểu 4 ký tự");
            return;
        }
        financeViewModel.submitPayment(feeId, selectedPaymentMethod, txRef);
    }

    private void handleConfirmCollect() {
        binding.tvCollectFeeError.setVisibility(View.GONE);
        SessionManager session = SessionManager.getInstance();
        String adminId = !TextUtils.isEmpty(session.getProfileId())
                ? session.getProfileId()
                : session.getUid();
        if (TextUtils.isEmpty(adminId)) {
            binding.tvCollectFeeError.setText("Không xác định được tài khoản Admin.");
            binding.tvCollectFeeError.setVisibility(View.VISIBLE);
            return;
        }
        String note = binding.etCollectNote.getText() == null
                ? null
                : binding.etCollectNote.getText().toString().trim();
        financeViewModel.confirmFeeCollection(feeId, adminId, TextUtils.isEmpty(note) ? null : note);
    }

    private void observePayEvent() {
        financeViewModel.getPayFeeEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setPayLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setPayLoading(false);
                Toast.makeText(this, "Đã gửi xác nhận thanh toán", Toast.LENGTH_SHORT).show();
                financeViewModel.loadFeeDetail(feeId);
            } else {
                setPayLoading(false);
                binding.tvPayError.setText(
                        FinanceFormatHelper.mapFinanceError(resource.getMessage(), "Gửi thanh toán thất bại."));
                binding.tvPayError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void observeCollectEvent() {
        financeViewModel.getCollectFeeEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setCollectLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setCollectLoading(false);
                Toast.makeText(this, "Đã xác nhận thu tiền hóa đơn", Toast.LENGTH_SHORT).show();
                finish();
            } else {
                setCollectLoading(false);
                binding.tvCollectFeeError.setText(
                        FinanceFormatHelper.mapFinanceError(resource.getMessage(), "Xác nhận thu tiền thất bại."));
                binding.tvCollectFeeError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void setPayLoading(boolean loading) {
        isActionLoading = loading;
        binding.btnSubmitPayment.setEnabled(!loading);
        binding.tvSubmitPayment.setVisibility(loading ? View.INVISIBLE : View.VISIBLE);
        binding.pbSubmitPayment.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void setCollectLoading(boolean loading) {
        isActionLoading = loading;
        binding.btnConfirmCollectFee.setEnabled(!loading);
        binding.tvConfirmCollectFee.setVisibility(loading ? View.INVISIBLE : View.VISIBLE);
        binding.pbConfirmCollectFee.setVisibility(loading ? View.VISIBLE : View.GONE);
    }
}
