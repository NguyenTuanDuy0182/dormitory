package com.app.dormitory.feature.finance.ui;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Pair;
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

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.FormatUtils;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.FinActivityFeeDetailBinding;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.model.Fee;

import java.util.ArrayList;
import java.util.List;

public class FeeDetailActivity extends AppCompatActivity {

    public static final String EXTRA_FEE_ID = "extra_fee_id";

    private FinActivityFeeDetailBinding binding;
    private FinanceViewModel viewModel;
    private String feeId;
    @Nullable
    private Fee currentFee;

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

        binding.btnOpenPayFee.setOnClickListener(v -> {
            double amount = currentFee != null ? currentFee.getAmount() : 0;
            String stuId = currentFee != null ? currentFee.getStudentId() : null;
            FeePayDialogFragment.newInstance(feeId, amount, stuId)
                    .show(getSupportFragmentManager(), "fee_pay");
        });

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
                        FormatUtils.mapError(resource.getMessage(), "Lỗi xử lý hóa đơn."),
                        Toast.LENGTH_LONG
                ).show();
            }
        });

        viewModel.getCollectFeeEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setCollectLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setCollectLoading(false);
                viewModel.consumeCollectFeeEvent();
                Toast.makeText(this, "Đã xác nhận thu tiền thành công", Toast.LENGTH_SHORT).show();
                viewModel.loadFeeDetail(feeId);
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setCollectLoading(false);
                viewModel.consumeCollectFeeEvent();
                binding.tvCollectFeeError.setText(
                        FormatUtils.mapError(resource.getMessage(), "Xác nhận thu tiền thất bại."));
                binding.tvCollectFeeError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void renderFee(@NonNull Fee fee) {
        currentFee = fee;
        binding.tvFeeDetailAmount.setText(FormatUtils.formatCurrency(fee.getAmount()));
        FormatUtils.applyOverdueBadge(binding.tvFeeDetailOverdue, fee.isOverdue());
        FormatUtils.applyStatusBadge(binding.tvFeeDetailStatus, fee.getStatus());

        List<Pair<String, String>> rows = new ArrayList<>();
        rows.add(Pair.create("Mã hóa đơn", nonEmpty(fee.getFeeId())));
        rows.add(Pair.create("Sinh viên", formatStudent(fee.getStudentName(), fee.getStudentId())));
        rows.add(Pair.create("Hạn thanh toán", FormatUtils.formatDate(fee.getDueTimeMillis())));
        rows.add(Pair.create("Trạng thái", FormatUtils.formatStatusLabel(this, fee.getStatus())));

        if (!TextUtils.isEmpty(fee.getPaymentMethod())) {
            rows.add(Pair.create("Phương thức", FormatUtils.formatPaymentMethod(fee.getPaymentMethod())));
        }
        if (!TextUtils.isEmpty(fee.getTxRef())) {
            rows.add(Pair.create("Mã giao dịch", fee.getTxRef()));
        }
        if (!TextUtils.isEmpty(fee.getAdminId())) {
            String collector = !TextUtils.isEmpty(fee.getAdminName())
                    ? fee.getAdminName() + " (" + fee.getAdminId() + ")"
                    : fee.getAdminId();
            rows.add(Pair.create("Người thu", collector));
        }
        if (fee.getCollectedTimeMillis() > 0) {
            rows.add(Pair.create("Thời gian thu", FormatUtils.formatDateTime(fee.getCollectedTimeMillis())));
        }
        if (!TextUtils.isEmpty(fee.getCollectedNote())) {
            rows.add(Pair.create("Ghi chú đối soát", fee.getCollectedNote()));
        }

        FormatUtils.populateInfoRows(
                getLayoutInflater(),
                binding.containerFeeRows,
                R.layout.fin_item_info_row,
                R.id.tv_fin_row_label,
                R.id.tv_fin_row_value,
                R.id.fin_row_divider,
                rows
        );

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

    private void setCollectLoading(boolean loading) {
        binding.btnConfirmCollect.setClickable(!loading);
        binding.btnConfirmCollect.setFocusable(!loading);
        binding.btnConfirmCollect.setAlpha(loading ? 0.85f : 1f);
        binding.btnConfirmCollect.setText(loading ? "" : getString(R.string.fin_btn_confirm_collect));
        binding.pbConfirmCollect.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    @NonNull
    private String nonEmpty(@Nullable String val) {
        return !TextUtils.isEmpty(val) ? val : "—";
    }
}
