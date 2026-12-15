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
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.model.Fee;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class FeeDetailActivity extends AppCompatActivity {

    public static final String EXTRA_FEE_ID = "extra_fee_id";
    private static final SimpleDateFormat DATE_FORMAT =
            new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
    private static final NumberFormat CURRENCY_FORMAT =
            NumberFormat.getInstance(new Locale("vi", "VN"));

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
            SessionManager session = SessionManager.getInstance();
            String adminId = !TextUtils.isEmpty(session.getProfileId())
                    ? session.getProfileId() : session.getUid();
            String note = binding.etCollectNote.getText() != null
                    ? binding.etCollectNote.getText().toString().trim() : null;
            viewModel.confirmFeeCollection(feeId, adminId != null ? adminId : "", note);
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
                Toast.makeText(this, mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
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
                Toast.makeText(this, mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void renderFee(@NonNull Fee fee) {
        binding.tvFeeDetailAmount.setText(CURRENCY_FORMAT.format(Math.round(fee.getAmount())) + " đ");

        String dueStr = fee.getDueTimeMillis() > 0
                ? DATE_FORMAT.format(new Date(fee.getDueTimeMillis())) : "Chưa rõ";
        StringBuilder sb = new StringBuilder();
        sb.append("Mã hóa đơn: ").append(fee.getFeeId())
                .append("\nSinh viên: ").append(nonEmpty(fee.getStudentName()))
                .append(" (").append(nonEmpty(fee.getStudentId())).append(")")
                .append("\nHạn nộp: ").append(dueStr)
                .append("\nTrạng thái: ").append(fee.getStatus());
        if (!TextUtils.isEmpty(fee.getPaymentMethod())) {
            sb.append("\nPhương thức: ").append(fee.getPaymentMethod());
        }
        if (!TextUtils.isEmpty(fee.getTxRef())) {
            sb.append("\nMã giao dịch: ").append(fee.getTxRef());
        }
        if (!TextUtils.isEmpty(fee.getAdminId())) {
            sb.append("\nNgười thu: ").append(
                    !TextUtils.isEmpty(fee.getAdminName()) ? fee.getAdminName() : fee.getAdminId());
        }
        if (!TextUtils.isEmpty(fee.getCollectedNote())) {
            sb.append("\nGhi chú thu: ").append(fee.getCollectedNote());
        }
        binding.tvFeeDetailInfo.setText(sb.toString());

        boolean isPaid = Constants.STATUS_PAID.equals(fee.getStatus());
        String role = SessionManager.getInstance().getRole();
        binding.tvFeePaidNotice.setVisibility(isPaid ? View.VISIBLE : View.GONE);
        binding.btnOpenPayFee.setVisibility(!isPaid && Constants.ROLE_STUDENT.equals(role)
                ? View.VISIBLE : View.GONE);
        binding.groupAdminCollect.setVisibility(!isPaid && Constants.ROLE_ADMIN.equals(role)
                ? View.VISIBLE : View.GONE);
    }

    @NonNull
    private String nonEmpty(@Nullable String val) {
        return !TextUtils.isEmpty(val) ? val : "—";
    }

    @NonNull
    private String mapError(@Nullable String code) {
        if (Constants.ERR_ALREADY_PAID.equals(code)) {
            return "Hóa đơn này đã được thanh toán.";
        }
        if (Constants.ERR_FEE_NOT_FOUND.equals(code)) {
            return "Không tìm thấy hóa đơn.";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Bạn không có quyền thực hiện thao tác này.";
        }
        return code != null ? code : "Lỗi xử lý hóa đơn.";
    }
}
