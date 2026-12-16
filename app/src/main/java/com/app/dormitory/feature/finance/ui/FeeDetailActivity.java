package com.app.dormitory.feature.finance.ui;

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
import com.app.dormitory.databinding.FinActivityFeeDetailBinding;
import com.app.dormitory.feature.finance.ui.FinanceUiHelper.InfoRow;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.model.Fee;

import java.util.ArrayList;
import java.util.List;

public class FeeDetailActivity extends AppCompatActivity {

    public static final String EXTRA_FEE_ID = "extra_fee_id";

    private FinActivityFeeDetailBinding binding;
    private FinanceViewModel viewModel;
    private String feeId;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = FinActivityFeeDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootFeeDetail, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        feeId = getIntent().getStringExtra(EXTRA_FEE_ID);
        if (TextUtils.isEmpty(feeId)) {
            finish();
            return;
        }

        viewModel = new ViewModelProvider(this).get(FinanceViewModel.class);
        binding.btnBackFeeDetail.setOnClickListener(v -> finish());

        binding.btnOpenPayFee.setOnClickListener(v ->
                FeePayDialogFragment.newInstance(feeId)
                        .show(getSupportFragmentManager(), "fee_pay"));

        binding.btnConfirmCollect.setOnClickListener(v -> {
            binding.tvCollectFeeError.setVisibility(View.GONE);
            SessionManager session = SessionManager.getInstance();
            String adminId = !TextUtils.isEmpty(session.getProfileId())
                    ? session.getProfileId() : session.getUid();
            String note = binding.etCollectNote.getText() != null
                    ? binding.etCollectNote.getText().toString().trim() : null;
            viewModel.confirmFeeCollection(
                    feeId,
                    adminId != null ? adminId : "",
                    TextUtils.isEmpty(note) ? null : note
            );
        });

        getSupportFragmentManager().setFragmentResultListener(
                FeePayDialogFragment.REQUEST_KEY, this, (key, bundle) ->
                        viewModel.loadFeeDetail(feeId));

        observeViewModel();
        viewModel.loadFeeDetail(feeId);
    }

    private void observeViewModel() {
        viewModel.getFeeDetailState().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbFeeDetail.setVisibility(View.VISIBLE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS && resource.getData() != null) {
                binding.pbFeeDetail.setVisibility(View.GONE);
                binding.scrollFeeDetail.setVisibility(View.VISIBLE);
                renderFee(resource.getData());
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbFeeDetail.setVisibility(View.GONE);
                Toast.makeText(
                        this,
                        FinanceUiHelper.mapFinanceError(resource.getMessage(), "Lỗi xử lý hóa đơn."),
                        Toast.LENGTH_LONG
                ).show();
            }
        });

        viewModel.getCollectFeeEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.btnConfirmCollect.setEnabled(false);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.btnConfirmCollect.setEnabled(true);
                viewModel.consumeCollectFeeEvent();
                Toast.makeText(this, "Đã xác nhận thu tiền thành công", Toast.LENGTH_SHORT).show();
                viewModel.loadFeeDetail(feeId);
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.btnConfirmCollect.setEnabled(true);
                viewModel.consumeCollectFeeEvent();
                binding.tvCollectFeeError.setText(
                        FinanceUiHelper.mapFinanceError(resource.getMessage(), "Xác nhận thu tiền thất bại."));
                binding.tvCollectFeeError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void renderFee(@NonNull Fee fee) {
        binding.tvFeeDetailAmount.setText(FinanceUiHelper.formatCurrency(fee.getAmount()));
        FinanceUiHelper.applyOverdueBadge(this, binding.tvFeeDetailOverdue, fee.isOverdue());
        FinanceUiHelper.applyFeeStatusBadge(this, binding.tvFeeDetailStatus, fee.getStatus());

        List<InfoRow> rows = new ArrayList<>();
        rows.add(new InfoRow("Mã hóa đơn", nonEmpty(fee.getFeeId())));
        rows.add(new InfoRow("Sinh viên", formatStudent(fee.getStudentName(), fee.getStudentId())));
        rows.add(new InfoRow("Hạn thanh toán", FinanceUiHelper.formatDate(fee.getDueTimeMillis())));
        rows.add(new InfoRow("Trạng thái", FinanceUiHelper.formatFeeStatusLabel(this, fee.getStatus())));

        if (!TextUtils.isEmpty(fee.getPaymentMethod())) {
            rows.add(new InfoRow("Phương thức", FinanceUiHelper.formatPaymentMethod(fee.getPaymentMethod())));
        }
        if (!TextUtils.isEmpty(fee.getTxRef())) {
            rows.add(new InfoRow("Mã giao dịch", fee.getTxRef()));
        }
        if (!TextUtils.isEmpty(fee.getAdminId())) {
            String collector = !TextUtils.isEmpty(fee.getAdminName())
                    ? fee.getAdminName() + " (" + fee.getAdminId() + ")"
                    : fee.getAdminId();
            rows.add(new InfoRow("Người thu", collector));
        }
        if (fee.getCollectedTimeMillis() > 0) {
            rows.add(new InfoRow("Thời gian thu", FinanceUiHelper.formatDateTime(fee.getCollectedTimeMillis())));
        }
        if (!TextUtils.isEmpty(fee.getCollectedNote())) {
            rows.add(new InfoRow("Ghi chú đối soát", fee.getCollectedNote()));
        }

        FinanceUiHelper.renderInfoRows(getLayoutInflater(), binding.containerFeeRows, rows);

        boolean isPaid = Constants.STATUS_PAID.equals(fee.getStatus());
        String role = SessionManager.getInstance().getRole();
        binding.tvFeePaidNotice.setVisibility(isPaid ? View.VISIBLE : View.GONE);
        binding.groupStudentPay.setVisibility(!isPaid && Constants.ROLE_STUDENT.equals(role)
                ? View.VISIBLE : View.GONE);
        binding.groupAdminCollect.setVisibility(!isPaid && Constants.ROLE_ADMIN.equals(role)
                ? View.VISIBLE : View.GONE);
    }

    @NonNull
    private String formatStudent(@Nullable String name, @Nullable String id) {
        if (!TextUtils.isEmpty(name) && !TextUtils.isEmpty(id)) {
            return name + " (" + id + ")";
        }
        return !TextUtils.isEmpty(name) ? name : nonEmpty(id);
    }

    @NonNull
    private String nonEmpty(@Nullable String val) {
        return !TextUtils.isEmpty(val) ? val : "—";
    }
}
