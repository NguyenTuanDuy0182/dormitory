package com.app.dormitory.feature.finance.ui;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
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
import com.app.dormitory.feature.finance.ui.FinanceUiHelper.InfoRow;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.model.Penalty;

import java.util.ArrayList;
import java.util.List;

public class PenaltyDetailActivity extends AppCompatActivity {

    public static final String EXTRA_PENALTY_ID = "extra_penalty_id";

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
            binding.tvCollectPenaltyError.setVisibility(View.GONE);
            SessionManager session = SessionManager.getInstance();
            String wardenId = !TextUtils.isEmpty(session.getProfileId())
                    ? session.getProfileId() : session.getUid();
            String receipt = binding.etReceiptNo.getText() != null
                    ? binding.etReceiptNo.getText().toString().trim() : null;
            viewModel.collectPenalty(
                    penaltyId,
                    wardenId != null ? wardenId : "",
                    TextUtils.isEmpty(receipt) ? null : receipt
            );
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
                Toast.makeText(
                        this,
                        FinanceUiHelper.mapFinanceError(resource.getMessage(), "Lỗi xử lý khoản phạt."),
                        Toast.LENGTH_LONG
                ).show();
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
                binding.tvCollectPenaltyError.setText(
                        FinanceUiHelper.mapFinanceError(resource.getMessage(), "Thu phạt thất bại."));
                binding.tvCollectPenaltyError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void renderPenalty(@NonNull Penalty p) {
        binding.tvPenaltyDetailAmount.setText(FinanceUiHelper.formatCurrency(p.getAmount()));
        FinanceUiHelper.applyPenaltyStatusBadge(this, binding.tvPenaltyDetailStatus, p.getStatus());

        List<InfoRow> rows = new ArrayList<>();
        rows.add(new InfoRow("Mã phạt", nonEmpty(p.getPenaltyId())));
        rows.add(new InfoRow("Sinh viên", formatStudent(p.getStudentName(), p.getStudentId())));
        rows.add(new InfoRow("Ngày lập", FinanceUiHelper.formatDateTime(p.getDateTimeMillis())));
        rows.add(new InfoRow("Trạng thái", FinanceUiHelper.formatPenaltyStatusLabel(this, p.getStatus())));
        rows.add(new InfoRow("Nội dung vi phạm", nonEmpty(p.getDescription())));

        if (!TextUtils.isEmpty(p.getWardenId())) {
            String collector = !TextUtils.isEmpty(p.getWardenName())
                    ? p.getWardenName() + " (" + p.getWardenId() + ")"
                    : p.getWardenId();
            rows.add(new InfoRow("Người thu", collector));
        }
        if (p.getPaidTimeMillis() > 0) {
            rows.add(new InfoRow("Thời gian thu", FinanceUiHelper.formatDateTime(p.getPaidTimeMillis())));
        }
        if (!TextUtils.isEmpty(p.getReceiptNo())) {
            rows.add(new InfoRow("Số biên lai", p.getReceiptNo()));
        }

        FinanceUiHelper.renderInfoRows(getLayoutInflater(), binding.containerPenaltyRows, rows);

        String status = p.getStatus();
        String role = SessionManager.getInstance().getRole();
        boolean isCollector = Constants.ROLE_ADMIN.equals(role) || Constants.ROLE_WARDEN.equals(role);
        boolean isPaid = Constants.STATUS_PAID.equals(status);
        boolean isWaived = Constants.STATUS_WAIVED.equals(status);

        if (isPaid) {
            binding.tvPenaltySettledNotice.setText(R.string.fin_paid_notice);
            binding.tvPenaltySettledNotice.setBackgroundResource(R.drawable.bg_stat_green);
            binding.tvPenaltySettledNotice.setTextColor(
                    ContextCompat.getColor(this, R.color.status_paid_text));
            binding.tvPenaltySettledNotice.setVisibility(View.VISIBLE);
            binding.groupWardenActions.setVisibility(View.GONE);
        } else if (isWaived) {
            binding.tvPenaltySettledNotice.setText(R.string.fin_waived_notice);
            binding.tvPenaltySettledNotice.setBackgroundResource(R.drawable.bg_card_rounded);
            binding.tvPenaltySettledNotice.setTextColor(
                    ContextCompat.getColor(this, R.color.text_muted));
            binding.tvPenaltySettledNotice.setVisibility(View.VISIBLE);
            binding.groupWardenActions.setVisibility(isCollector ? View.VISIBLE : View.GONE);
            binding.btnCollectPenalty.setVisibility(View.GONE);
            binding.tilReceiptNo.setVisibility(View.GONE);
        } else {
            binding.tvPenaltySettledNotice.setVisibility(View.GONE);
            binding.groupWardenActions.setVisibility(isCollector ? View.VISIBLE : View.GONE);
            binding.btnCollectPenalty.setVisibility(View.VISIBLE);
            binding.tilReceiptNo.setVisibility(View.VISIBLE);
        }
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
