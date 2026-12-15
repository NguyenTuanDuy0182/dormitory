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

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.FinActivityPenaltyDetailBinding;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.model.Penalty;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class PenaltyDetailActivity extends AppCompatActivity {

    public static final String EXTRA_PENALTY_ID = "extra_penalty_id";
    private static final SimpleDateFormat DATE_FORMAT =
            new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
    private static final NumberFormat CURRENCY_FORMAT =
            NumberFormat.getInstance(new Locale("vi", "VN"));

    private FinActivityPenaltyDetailBinding binding;
    private FinanceViewModel viewModel;
    private String penaltyId;
    @Nullable
    private Penalty currentPenalty;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = FinActivityPenaltyDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootPenaltyDetail, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        penaltyId = getIntent().getStringExtra(EXTRA_PENALTY_ID);
        if (TextUtils.isEmpty(penaltyId)) {
            finish();
            return;
        }

        viewModel = new ViewModelProvider(this).get(FinanceViewModel.class);
        binding.btnBackPenaltyDetail.setOnClickListener(v -> finish());

        binding.btnCollectPenalty.setOnClickListener(v -> {
            SessionManager session = SessionManager.getInstance();
            String wardenId = !TextUtils.isEmpty(session.getProfileId())
                    ? session.getProfileId() : session.getUid();
            String receipt = binding.etReceiptNo.getText() != null
                    ? binding.etReceiptNo.getText().toString().trim() : null;
            viewModel.collectPenalty(penaltyId, wardenId != null ? wardenId : "", receipt);
        });

        binding.btnEditWaivePenalty.setOnClickListener(v -> {
            if (currentPenalty == null) {
                return;
            }
            EditPenaltyDialogFragment.newInstance(
                            penaltyId,
                            currentPenalty.getAmount(),
                            currentPenalty.getStatus(),
                            currentPenalty.getDescription())
                    .show(getSupportFragmentManager(), "edit_penalty");
        });

        getSupportFragmentManager().setFragmentResultListener(
                EditPenaltyDialogFragment.REQUEST_KEY, this, (key, bundle) ->
                        viewModel.loadPenaltyDetail(penaltyId));

        observeViewModel();
        viewModel.loadPenaltyDetail(penaltyId);
    }

    private void observeViewModel() {
        viewModel.getPenaltyDetailState().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbPenaltyDetail.setVisibility(View.VISIBLE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS && resource.getData() != null) {
                binding.pbPenaltyDetail.setVisibility(View.GONE);
                binding.scrollPenaltyDetail.setVisibility(View.VISIBLE);
                currentPenalty = resource.getData();
                renderPenalty(currentPenalty);
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbPenaltyDetail.setVisibility(View.GONE);
                Toast.makeText(this, mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });

        viewModel.getCollectPenaltyEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.btnCollectPenalty.setEnabled(false);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.btnCollectPenalty.setEnabled(true);
                viewModel.consumeCollectPenaltyEvent();
                Toast.makeText(this, "Đã xác nhận thu phạt", Toast.LENGTH_SHORT).show();
                viewModel.loadPenaltyDetail(penaltyId);
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.btnCollectPenalty.setEnabled(true);
                viewModel.consumeCollectPenaltyEvent();
                Toast.makeText(this, mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void renderPenalty(@NonNull Penalty p) {
        binding.tvPenaltyDetailAmount.setText(CURRENCY_FORMAT.format(Math.round(p.getAmount())) + " đ");

        String dateStr = p.getDateTimeMillis() > 0
                ? DATE_FORMAT.format(new Date(p.getDateTimeMillis())) : "Chưa rõ";
        StringBuilder sb = new StringBuilder();
        sb.append("Mã phạt: ").append(p.getPenaltyId())
                .append("\nSinh viên: ").append(nonEmpty(p.getStudentName()))
                .append(" (").append(nonEmpty(p.getStudentId())).append(")")
                .append("\nNgày lập: ").append(dateStr)
                .append("\nTrạng thái: ").append(p.getStatus())
                .append("\nNội dung vi phạm: ").append(nonEmpty(p.getDescription()));
        if (!TextUtils.isEmpty(p.getWardenId())) {
            sb.append("\nNgười thu: ").append(
                    !TextUtils.isEmpty(p.getWardenName()) ? p.getWardenName() : p.getWardenId());
        }
        if (!TextUtils.isEmpty(p.getReceiptNo())) {
            sb.append("\nSố biên lai: ").append(p.getReceiptNo());
        }
        binding.tvPenaltyDetailInfo.setText(sb.toString());

        String status = p.getStatus();
        String role = SessionManager.getInstance().getRole();
        boolean isCollector = Constants.ROLE_ADMIN.equals(role) || Constants.ROLE_WARDEN.equals(role);
        boolean isPaid = Constants.STATUS_PAID.equals(status);
        boolean isWaived = Constants.STATUS_WAIVED.equals(status);

        if (isPaid) {
            binding.tvPenaltySettledNotice.setText(R.string.fin_paid_notice);
            binding.tvPenaltySettledNotice.setVisibility(View.VISIBLE);
            binding.groupWardenActions.setVisibility(View.GONE);
        } else if (isWaived) {
            binding.tvPenaltySettledNotice.setText(R.string.fin_waived_notice);
            binding.tvPenaltySettledNotice.setVisibility(View.VISIBLE);
            binding.groupWardenActions.setVisibility(isCollector ? View.VISIBLE : View.GONE);
            binding.btnCollectPenalty.setVisibility(View.GONE);
            binding.etReceiptNo.setVisibility(View.GONE);
        } else {
            binding.tvPenaltySettledNotice.setVisibility(View.GONE);
            binding.groupWardenActions.setVisibility(isCollector ? View.VISIBLE : View.GONE);
            binding.btnCollectPenalty.setVisibility(View.VISIBLE);
            binding.etReceiptNo.setVisibility(View.VISIBLE);
        }
    }

    @NonNull
    private String nonEmpty(@Nullable String val) {
        return !TextUtils.isEmpty(val) ? val : "—";
    }

    @NonNull
    private String mapError(@Nullable String code) {
        if (Constants.ERR_ALREADY_SETTLED.equals(code)) {
            return "Khoản phạt này đã thu hoặc đã được miễn.";
        }
        if (Constants.ERR_CANNOT_EDIT_PAID_PENALTY.equals(code)) {
            return "Không thể sửa khoản phạt đã thu tiền.";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Chỉ Warden hoặc Admin được phép thực hiện thao tác này.";
        }
        return code != null ? code : "Lỗi xử lý khoản phạt.";
    }
}
