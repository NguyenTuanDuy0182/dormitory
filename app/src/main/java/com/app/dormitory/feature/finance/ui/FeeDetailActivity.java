package com.app.dormitory.feature.finance.ui;

import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.TextUtils;
import android.util.Pair;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.FormatUtils;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.FinActivityFeeDetailBinding;
import com.app.dormitory.databinding.FinItemFeeLineBinding;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.model.Fee;
import com.app.dormitory.model.FeeLineItem;

import java.util.ArrayList;
import java.util.List;

public class FeeDetailActivity extends AppCompatActivity {

    public static final String EXTRA_FEE_ID = "extra_fee_id";
    public static final String EXTRA_AUTO_OPEN_PAY = "extra_auto_open_pay";
    private static final String KEY_AUTO_OPEN_PAY = "key_auto_open_pay";
    private static final long URGENT_THRESHOLD_MILLIS = 3L * 60L * 1000L;

    private FinActivityFeeDetailBinding binding;
    private FinanceViewModel viewModel;
    private String feeId;
    @Nullable
    private Fee currentFee;
    private boolean autoOpenPayPending;
    private boolean openedFromBooking;
    @Nullable
    private CountDownTimer holdTimer;
    private long activeHoldExpiresAtMillis = 0L;
    private boolean holdExpiredHandled;
    private boolean holdCancelledByUser;
    private boolean paymentCompleted;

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
        openedFromBooking = getIntent().getBooleanExtra(EXTRA_AUTO_OPEN_PAY, false);
        autoOpenPayPending = savedInstanceState != null
                ? savedInstanceState.getBoolean(KEY_AUTO_OPEN_PAY, false)
                : openedFromBooking;

        viewModel = new ViewModelProvider(this).get(FinanceViewModel.class);
        binding.btnBackFeeDetail.setOnClickListener(v -> handleExitRequested());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                handleExitRequested();
            }
        });

        binding.btnOpenPayFee.setOnClickListener(v -> openPayDialog());

        binding.btnCancelFee.setOnClickListener(v -> confirmCancelFee());

        getSupportFragmentManager().setFragmentResultListener(
                FeePayDialogFragment.REQUEST_KEY, this, (key, bundle) -> {
                    if (bundle.getBoolean(FeePayDialogFragment.RESULT_EXPIRED, false)) {
                        if (isUnpaidRoomHold(currentFee)) {
                            handleHoldExpired();
                        }
                        return;
                    }
                    if (bundle.getBoolean(FeePayDialogFragment.RESULT_PAID, false)) {
                        paymentCompleted = true;
                        activeHoldExpiresAtMillis = 0L;
                        stopHoldTimer();
                        binding.tvFeeHoldCountdown.setVisibility(View.GONE);
                    }
                    viewModel.loadFeeDetail(feeId);
                });

        observeViewModel();
        viewModel.loadFeeDetail(feeId);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isUnpaidRoomHold(currentFee) && !holdExpiredHandled && activeHoldExpiresAtMillis > 0L) {
            if (activeHoldExpiresAtMillis <= System.currentTimeMillis()) {
                handleHoldExpired();
            } else {
                startOrSyncHoldTimer(activeHoldExpiresAtMillis);
            }
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(KEY_AUTO_OPEN_PAY, autoOpenPayPending);
    }

    @Override
    protected void onDestroy() {
        stopHoldTimer();
        super.onDestroy();
    }

    private void openPayDialog() {
        if (currentFee == null || isFinishing() || isDestroyed() || holdExpiredHandled) {
            return;
        }
        long holdExpiresAt = 0L;
        if (isUnpaidRoomHold(currentFee)) {
            holdExpiresAt = currentFee.getEffectiveHoldExpiresTimeMillis();
            if (holdExpiresAt <= System.currentTimeMillis()) {
                handleHoldExpired();
                return;
            }
        }
        if (getSupportFragmentManager().findFragmentByTag("fee_pay") != null) {
            return;
        }
        double amount = currentFee.getAmount();
        String stuId = currentFee.getStudentId();
        String title = !TextUtils.isEmpty(currentFee.getTitle())
                ? currentFee.getTitle() : getString(R.string.fin_default_fee_title);
        FeePayDialogFragment.newInstanceForFee(feeId, amount, stuId, title, holdExpiresAt)
                .show(getSupportFragmentManager(), "fee_pay");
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
                if (Constants.ERR_FEE_NOT_FOUND.equals(resource.getMessage())
                        || Constants.ERR_NOT_FOUND.equals(resource.getMessage())) {
                    finish();
                }
            }
        });

        viewModel.getCancelFeeEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setCancelLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setCancelLoading(false);
                viewModel.consumeCancelFeeEvent();
                Toast.makeText(this, "Đã hủy hóa đơn", Toast.LENGTH_SHORT).show();
                finish();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setCancelLoading(false);
                viewModel.consumeCancelFeeEvent();
                binding.tvCollectFeeError.setText(
                        FormatUtils.mapError(resource.getMessage(), "Hủy hóa đơn thất bại."));
                binding.tvCollectFeeError.setVisibility(View.VISIBLE);
            }
        });

        viewModel.getExpireHoldEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS
                    || resource.getStatus() == Resource.Status.ERROR) {
                viewModel.consumeExpireHoldEvent();
                int toastMsg = holdCancelledByUser
                        ? R.string.fin_hold_cancelled_toast
                        : R.string.fin_hold_expired_toast;
                Toast.makeText(this, toastMsg, Toast.LENGTH_LONG).show();
                finish();
            }
        });
    }

    private boolean isUnpaidRoomHold(@Nullable Fee fee) {
        return fee != null && fee.hasRoomHoldTimer();
    }

    private boolean isStudentRole() {
        return Constants.ROLE_STUDENT.equals(SessionManager.getInstance().getRole());
    }

    private void handleExitRequested() {
        if (holdExpiredHandled) {
            return;
        }
        boolean shouldReleaseHold = !paymentCompleted
                && isStudentRole()
                && (isUnpaidRoomHold(currentFee) || (currentFee == null && openedFromBooking));
        if (shouldReleaseHold) {
            releaseHoldAndFinish(true);
        } else {
            finish();
        }
    }

    private void startOrSyncHoldTimer(long expiresAtMillis) {
        activeHoldExpiresAtMillis = expiresAtMillis;
        stopHoldTimer();
        long remaining = expiresAtMillis - System.currentTimeMillis();
        binding.tvFeeHoldCountdown.setVisibility(View.VISIBLE);
        if (remaining <= 0L) {
            updateHoldCountdownUi(0L);
            handleHoldExpired();
            return;
        }
        updateHoldCountdownUi(remaining);
        holdTimer = new CountDownTimer(remaining, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                updateHoldCountdownUi(millisUntilFinished);
            }

            @Override
            public void onFinish() {
                updateHoldCountdownUi(0L);
                handleHoldExpired();
            }
        };
        holdTimer.start();
    }

    private void updateHoldCountdownUi(long remainingMillis) {
        binding.tvFeeHoldCountdown.setText(
                getString(R.string.fin_hold_countdown, FormatUtils.formatCountdown(remainingMillis)));
        boolean urgent = remainingMillis < URGENT_THRESHOLD_MILLIS;
        binding.tvFeeHoldCountdown.setBackgroundResource(
                urgent ? R.drawable.bg_error_banner : R.drawable.bg_fin_countdown_banner);
        binding.tvFeeHoldCountdown.setTextColor(ContextCompat.getColor(
                this, urgent ? R.color.error_text : R.color.bed_pending));
    }

    private void stopHoldTimer() {
        if (holdTimer != null) {
            holdTimer.cancel();
            holdTimer = null;
        }
    }

    private void handleHoldExpired() {
        releaseHoldAndFinish(false);
    }

    private void releaseHoldAndFinish(boolean cancelledByUser) {
        if (holdExpiredHandled || paymentCompleted) {
            return;
        }
        holdExpiredHandled = true;
        holdCancelledByUser = cancelledByUser;
        autoOpenPayPending = false;
        stopHoldTimer();
        binding.btnOpenPayFee.setEnabled(false);
        binding.btnBackFeeDetail.setEnabled(false);
        if (!cancelledByUser) {
            binding.tvFeeHoldCountdown.setVisibility(View.VISIBLE);
            updateHoldCountdownUi(0L);
        }

        Fragment payDialog = getSupportFragmentManager().findFragmentByTag("fee_pay");
        if (payDialog instanceof DialogFragment) {
            ((DialogFragment) payDialog).dismissAllowingStateLoss();
        }
        viewModel.expireRoomHold(feeId);
    }

    private void renderFee(@NonNull Fee fee) {
        currentFee = fee;
        String title = !TextUtils.isEmpty(fee.getTitle())
                ? fee.getTitle() : getString(R.string.fin_default_fee_title);
        String resolvedType = FormatUtils.inferFeeType(fee.getFeeType(), title);
        String typeLabel = FormatUtils.formatFeeTypeLabel(fee.getFeeType(), title);
        String period = FormatUtils.resolveBillingPeriod(
                fee.getBillingPeriod(), fee.getTitle(), fee.getDescription());
        String serial = !TextUtils.isEmpty(fee.getInvoiceSerial()) ? fee.getInvoiceSerial() : "KTX/26E";
        String taxCode = !TextUtils.isEmpty(fee.getTaxCode()) ? fee.getTaxCode() : Constants.DEFAULT_TAX_CODE;

        binding.tvFeeDetailType.setText(typeLabel);
        FormatUtils.applyStatusInline(
                binding.viewFeeDetailStatusDot, binding.tvFeeDetailStatus, fee.getStatus());
        binding.tvFeeDetailTitle.setText(title);
        binding.tvFeeDetailAmountTop.setText(FormatUtils.formatCurrency(fee.getAmount()));

        String periodMeta = buildPeriodSubtitle(fee, period);
        if (!TextUtils.isEmpty(periodMeta)) {
            binding.tvFeeDetailPeriodMeta.setText(periodMeta);
            binding.tvFeeDetailPeriodMeta.setVisibility(View.VISIBLE);
        } else {
            binding.tvFeeDetailPeriodMeta.setVisibility(View.GONE);
        }

        renderGeneralRows(fee, resolvedType, period, serial, taxCode);
        renderBreakdownCard(fee, resolvedType, title);
        renderPaymentInfoCard(fee);

        boolean isPaid = Constants.STATUS_PAID.equals(fee.getStatus());
        if (isPaid) {
            paymentCompleted = true;
        }
        String role = SessionManager.getInstance().getRole();
        boolean isStudent = Constants.ROLE_STUDENT.equals(role);
        boolean canCancel = Constants.ROLE_ADMIN.equals(role) || Constants.ROLE_WARDEN.equals(role);
        binding.tvFeePaidNotice.setVisibility(isPaid ? View.VISIBLE : View.GONE);
        binding.btnOpenPayFee.setVisibility(!isPaid && isStudent ? View.VISIBLE : View.GONE);
        binding.btnOpenPayFee.setEnabled(!isPaid && isStudent && !holdExpiredHandled);
        binding.groupAdminCollect.setVisibility(!isPaid && canCancel ? View.VISIBLE : View.GONE);

        if (isUnpaidRoomHold(fee)) {
            long expiresAt = fee.getEffectiveHoldExpiresTimeMillis();
            if (expiresAt <= System.currentTimeMillis()) {
                handleHoldExpired();
                return;
            }
            startOrSyncHoldTimer(expiresAt);
        } else {
            activeHoldExpiresAtMillis = 0L;
            stopHoldTimer();
            binding.tvFeeHoldCountdown.setVisibility(View.GONE);
        }

        if (autoOpenPayPending && !isPaid) {
            autoOpenPayPending = false;
            openPayDialog();
        }
    }

    private void renderGeneralRows(@NonNull Fee fee,
                                   @NonNull String resolvedType,
                                   @NonNull String period,
                                   @NonNull String serial,
                                   @NonNull String taxCode) {
        List<Pair<String, String>> rows = new ArrayList<>();
        rows.add(Pair.create("Mã hóa đơn", serial + " - " + nonEmpty(fee.getFeeId())));
        rows.add(Pair.create("Sinh viên", formatStudent(fee.getStudentName(), fee.getStudentId())));
        rows.add(Pair.create("Phòng", formatRoomDisplay(fee.getBuilding(), fee.getRoomId())));

        Integer days = fee.getBillingDays();
        if (days == null) {
            days = FormatUtils.computeBillingDays(fee.getPeriodStartDate(), fee.getPeriodEndDate());
        }
        if (Constants.FEE_TYPE_ROOM.equals(resolvedType)) {
            String roomPeriod = !TextUtils.isEmpty(period)
                    ? "12 tháng · " + period : "12 tháng";
            rows.add(Pair.create("Kỳ thanh toán", roomPeriod));
        } else if (!TextUtils.isEmpty(period)) {
            String periodVal = period.contains("-")
                    ? period
                    : "Tháng " + period + (days != null && days > 0 ? " (" + days + " ngày)" : "");
            rows.add(Pair.create("Kỳ thanh toán", periodVal));
        }
        if (fee.getCreatedTimeMillis() > 0) {
            rows.add(Pair.create("Ngày lập", FormatUtils.formatDateTime(fee.getCreatedTimeMillis())));
        }
        rows.add(Pair.create("Đơn vị thu",
                !TextUtils.isEmpty(fee.getIssuerUnit())
                        ? fee.getIssuerUnit() : Constants.DEFAULT_ISSUER_UNIT));
        rows.add(Pair.create("Mã số thuế", taxCode));

        boolean isMeterFee = Constants.FEE_TYPE_ELECTRICITY.equals(resolvedType)
                || Constants.FEE_TYPE_WATER.equals(resolvedType);
        if (!isMeterFee && !TextUtils.isEmpty(fee.getDescription())) {
            rows.add(Pair.create("Nội dung", fee.getDescription().trim()));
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
    }

    private void renderBreakdownCard(@NonNull Fee fee,
                                     @NonNull String resolvedType,
                                     @NonNull String title) {
        boolean hasElectricMeter = fee.getElectricOldIndex() != null && fee.getElectricNewIndex() != null;
        boolean hasWaterMeter = fee.getWaterOldIndex() != null && fee.getWaterNewIndex() != null;
        boolean showBothMeters = hasElectricMeter && hasWaterMeter;

        if (hasElectricMeter) {
            binding.groupElectricDetails.setVisibility(View.VISIBLE);
            binding.tvElectricSectionTitle.setVisibility(showBothMeters ? View.VISIBLE : View.GONE);
            binding.tvElectricSectionTitle.setText(R.string.fin_section_electric_meter);
            bindElectricMeterTable(fee);
        } else {
            binding.groupElectricDetails.setVisibility(View.GONE);
        }

        if (hasWaterMeter) {
            binding.groupWaterDetails.setVisibility(View.VISIBLE);
            binding.tvWaterSectionTitle.setVisibility(showBothMeters ? View.VISIBLE : View.GONE);
            binding.tvWaterSectionTitle.setText(R.string.fin_section_water_meter);
            bindWaterMeterTable(fee);
        } else {
            binding.groupWaterDetails.setVisibility(View.GONE);
        }

        List<FeeLineItem> lineItems = resolveLineItems(fee, title);
        populateLineItems(lineItems);

        binding.tvFeeBreakdownTotal.setText(FormatUtils.formatCurrency(fee.getAmount()));

        boolean isMeterCategory = Constants.FEE_TYPE_ELECTRICITY.equals(resolvedType)
                || Constants.FEE_TYPE_WATER.equals(resolvedType);
        binding.tvFeeLegacyNote.setVisibility(
                isMeterCategory && !hasElectricMeter && !hasWaterMeter ? View.VISIBLE : View.GONE);
    }

    private void bindElectricMeterTable(@NonNull Fee fee) {
        if (fee.getElectricOldIndex() == null || fee.getElectricNewIndex() == null) {
            binding.tableElectricMeter.setVisibility(View.GONE);
            return;
        }
        binding.tableElectricMeter.setVisibility(View.VISIBLE);
        binding.tvElecTblCode.setText(!TextUtils.isEmpty(fee.getElectricMeterCode())
                ? fee.getElectricMeterCode() : "CT-Phòng");
        binding.tvElecTblOld.setText(FormatUtils.formatNumber(fee.getElectricOldIndex()));
        binding.tvElecTblNew.setText(FormatUtils.formatNumber(fee.getElectricNewIndex()));
        binding.tvElecTblMult.setText(FormatUtils.formatNumber(fee.getEffectiveElectricMultiplier()));
        Double usage = fee.getElectricUsage();
        binding.tvElecTblUsage.setText(usage != null ? FormatUtils.formatNumber(usage) + " kWh" : "—");
    }

    private void bindWaterMeterTable(@NonNull Fee fee) {
        if (fee.getWaterOldIndex() == null || fee.getWaterNewIndex() == null) {
            binding.tableWaterMeter.setVisibility(View.GONE);
            return;
        }
        binding.tableWaterMeter.setVisibility(View.VISIBLE);
        binding.tvWaterTblCode.setText(!TextUtils.isEmpty(fee.getWaterMeterCode())
                ? fee.getWaterMeterCode() : "ĐH-Phòng");
        binding.tvWaterTblOld.setText(FormatUtils.formatNumber(fee.getWaterOldIndex()));
        binding.tvWaterTblNew.setText(FormatUtils.formatNumber(fee.getWaterNewIndex()));
        Double usage = fee.getWaterUsage();
        binding.tvWaterTblUsage.setText(usage != null ? FormatUtils.formatNumber(usage) + " m³" : "—");
    }

    @NonNull
    private List<FeeLineItem> resolveLineItems(@NonNull Fee fee, @NonNull String fallbackTitle) {
        if (fee.getItems() != null && !fee.getItems().isEmpty()) {
            return fee.getItems();
        }
        List<FeeLineItem> derived = new ArrayList<>();
        Double electricAmt = fee.getEffectiveElectricAmount();
        Double waterAmt = fee.getEffectiveWaterAmount();

        if (electricAmt != null) {
            String detail = buildUtilityLineDetail(
                    fee.getElectricOldIndex(),
                    fee.getElectricNewIndex(),
                    fee.getElectricUsage(),
                    fee.getElectricUnitPrice(),
                    "kWh"
            );
            derived.add(new FeeLineItem("Tiền điện tiêu thụ", detail, electricAmt));
        }
        if (waterAmt != null) {
            String detail = buildUtilityLineDetail(
                    fee.getWaterOldIndex(),
                    fee.getWaterNewIndex(),
                    fee.getWaterUsage(),
                    fee.getWaterUnitPrice(),
                    "m³"
            );
            derived.add(new FeeLineItem("Tiền nước sinh hoạt", detail, waterAmt));
        }
        if (derived.isEmpty()) {
            String detail = !TextUtils.isEmpty(fee.getDescription())
                    ? fee.getDescription()
                    : "Khoản thu theo thông báo KTX";
            derived.add(new FeeLineItem(fallbackTitle, detail, fee.getAmount()));
        }
        return derived;
    }

    @NonNull
    private String buildUtilityLineDetail(@Nullable Double oldIdx,
                                          @Nullable Double newIdx,
                                          @Nullable Double usage,
                                          @Nullable Double unitPrice,
                                          @NonNull String unit) {
        StringBuilder sb = new StringBuilder();
        if (usage != null) {
            sb.append(FormatUtils.formatNumber(usage)).append(" ").append(unit);
            if (oldIdx != null && newIdx != null) {
                sb.append(" (")
                        .append(FormatUtils.formatNumber(oldIdx))
                        .append(" → ")
                        .append(FormatUtils.formatNumber(newIdx))
                        .append(")");
            }
        }
        if (unitPrice != null) {
            if (sb.length() > 0) {
                sb.append(" × ");
            }
            sb.append(FormatUtils.formatCurrency(unitPrice)).append("/").append(unit);
        }
        return sb.toString();
    }

    private void populateLineItems(@NonNull List<FeeLineItem> items) {
        binding.containerFeeLineItems.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();
        for (int i = 0; i < items.size(); i++) {
            FeeLineItem item = items.get(i);
            FinItemFeeLineBinding rowBinding = FinItemFeeLineBinding.inflate(
                    inflater, binding.containerFeeLineItems, false);
            rowBinding.tvFeeLineName.setText(stripParentheses(nonEmpty(item.getName())));
            rowBinding.tvFeeLineAmount.setText(FormatUtils.formatCurrency(item.getAmount()));
            rowBinding.finLineDivider.setVisibility(i == items.size() - 1 ? View.GONE : View.VISIBLE);
            binding.containerFeeLineItems.addView(rowBinding.getRoot());
        }
    }

    @NonNull
    private String stripParentheses(@NonNull String raw) {
        String cleaned = raw.replaceAll("\\s*\\([^)]*\\)", "").trim();
        return cleaned.isEmpty() ? raw : cleaned;
    }

    private void renderPaymentInfoCard(@NonNull Fee fee) {
        List<Pair<String, String>> rows = new ArrayList<>();
        if (!TextUtils.isEmpty(fee.getPaymentMethod())) {
            rows.add(Pair.create("Phương thức", FormatUtils.formatPaymentMethod(fee.getPaymentMethod())));
        }
        if (!TextUtils.isEmpty(fee.getTxRef())) {
            rows.add(Pair.create("Mã thanh toán / GD", fee.getTxRef()));
        }
        if (fee.getSubmittedTimeMillis() > 0) {
            rows.add(Pair.create("Thời gian thanh toán",
                    FormatUtils.formatDateTime(fee.getSubmittedTimeMillis())));
        }
        if (!TextUtils.isEmpty(fee.getAdminId())) {
            String collector = !TextUtils.isEmpty(fee.getAdminName())
                    ? fee.getAdminName() + " (" + fee.getAdminId() + ")"
                    : fee.getAdminId();
            rows.add(Pair.create("Người xác nhận thu", collector));
        }
        if (fee.getCollectedTimeMillis() > 0) {
            rows.add(Pair.create("Thời gian hoàn tất",
                    FormatUtils.formatDateTime(fee.getCollectedTimeMillis())));
        }

        if (rows.isEmpty()) {
            binding.cardFeePaymentInfo.setVisibility(View.GONE);
            return;
        }
        binding.cardFeePaymentInfo.setVisibility(View.VISIBLE);
        FormatUtils.populateInfoRows(
                getLayoutInflater(),
                binding.containerFeePaymentRows,
                R.layout.fin_item_info_row,
                R.id.tv_fin_row_label,
                R.id.tv_fin_row_value,
                R.id.fin_row_divider,
                rows
        );
    }

    @NonNull
    private String buildPeriodSubtitle(@NonNull Fee fee, @NonNull String period) {
        if (!TextUtils.isEmpty(fee.getPeriodStartDate()) && !TextUtils.isEmpty(fee.getPeriodEndDate())) {
            return fee.getPeriodStartDate() + " - " + fee.getPeriodEndDate();
        }
        if (!TextUtils.isEmpty(period)) {
            return "Kỳ tháng " + period;
        }
        return "";
    }

    @NonNull
    private String formatRoomDisplay(@Nullable String building, @Nullable String roomId) {
        if (!TextUtils.isEmpty(roomId)) {
            String trimmedRoom = roomId.trim();
            if (!TextUtils.isEmpty(building)
                    && !trimmedRoom.toUpperCase().startsWith(building.trim().toUpperCase())) {
                return "Tòa " + building.trim() + ", Phòng " + trimmedRoom;
            }
            return "Phòng " + trimmedRoom;
        }
        return "Chưa gắn phòng";
    }

    @NonNull
    private String formatStudent(@Nullable String name, @Nullable String id) {
        if (!TextUtils.isEmpty(name) && !TextUtils.isEmpty(id)) {
            return name + " (" + id + ")";
        }
        return !TextUtils.isEmpty(name) ? name : nonEmpty(id);
    }

    private void confirmCancelFee() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.fin_confirm_cancel_title)
                .setMessage(R.string.fin_confirm_cancel_fee_msg)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.fin_btn_cancel_invoice, (dialog, which) -> {
                    binding.tvCollectFeeError.setVisibility(View.GONE);
                    viewModel.cancelFee(feeId);
                })
                .show();
    }

    private void setCancelLoading(boolean loading) {
        binding.btnCancelFee.setClickable(!loading);
        binding.btnCancelFee.setFocusable(!loading);
        binding.btnCancelFee.setAlpha(loading ? 0.85f : 1f);
        binding.btnCancelFee.setText(loading ? "" : getString(R.string.fin_btn_cancel_invoice));
        binding.pbCancelFee.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    @NonNull
    private String nonEmpty(@Nullable String val) {
        return !TextUtils.isEmpty(val) ? val : "—";
    }
}
