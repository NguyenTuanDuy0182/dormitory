package com.app.dormitory.feature.finance.ui;

import android.app.Dialog;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.FormatUtils;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.ResultCallback;
import com.app.dormitory.core.VietQrGenerator;
import com.app.dormitory.databinding.FinDialogFeePayBinding;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;

public class FeePayDialogFragment extends DialogFragment {

    public static final String REQUEST_KEY = "fee_pay_result";
    public static final String RESULT_EXPIRED = "result_expired";
    public static final String RESULT_PAID = "result_paid";
    public static final String MODE_FEE = "FEE";
    public static final String MODE_PENALTY = "PENALTY";

    private static final String ARG_ITEM_TYPE = "arg_item_type";
    private static final String ARG_FEE_ID = "arg_fee_id";
    private static final String ARG_ITEM_TITLE = "arg_item_title";
    private static final String ARG_AMOUNT = "arg_amount";
    private static final String ARG_STUDENT_ID = "arg_student_id";
    private static final String ARG_HOLD_EXPIRES_AT = "arg_hold_expires_at";
    private static final String KEY_EXPIRES_AT = "key_expires_at";
    private static final int FALLBACK_QR_PX = 520;
    private static final long URGENT_THRESHOLD_MILLIS = 3L * 60L * 1000L;

    private FinDialogFeePayBinding binding;
    private FinanceViewModel viewModel;
    @Nullable
    private AlertDialog alertDialog;
    @Nullable
    private CountDownTimer qrTimer;
    private double itemAmount = 0;
    private String transferContent = "";
    private long expiresAtMillis = 0L;
    private boolean hasRoomHoldLimit;
    private boolean expiredHandled;

    public static FeePayDialogFragment newInstance(@NonNull String feeId) {
        return newInstanceForFee(feeId, 0, null, null);
    }

    public static FeePayDialogFragment newInstance(@NonNull String feeId,
                                                   double amount,
                                                   @Nullable String studentId) {
        return newInstanceForFee(feeId, amount, studentId, null);
    }

    public static FeePayDialogFragment newInstanceForFee(@NonNull String feeId,
                                                         double amount,
                                                         @Nullable String studentId,
                                                         @Nullable String title) {
        return createInstance(MODE_FEE, feeId, amount, studentId, title, 0L);
    }

    public static FeePayDialogFragment newInstanceForFee(@NonNull String feeId,
                                                         double amount,
                                                         @Nullable String studentId,
                                                         @Nullable String title,
                                                         long holdExpiresAtMillis) {
        return createInstance(MODE_FEE, feeId, amount, studentId, title, holdExpiresAtMillis);
    }

    public static FeePayDialogFragment newInstanceForFee(@NonNull String feeId,
                                                         double amount,
                                                         @Nullable String studentId,
                                                         @Nullable String title,
                                                         @Nullable String subtitle) {
        return createInstance(MODE_FEE, feeId, amount, studentId, title, 0L);
    }

    public static FeePayDialogFragment newInstanceForPenalty(@NonNull String penaltyId,
                                                             double amount,
                                                             @Nullable String studentId,
                                                             @Nullable String title) {
        return createInstance(MODE_PENALTY, penaltyId, amount, studentId, title, 0L);
    }

    private static FeePayDialogFragment createInstance(@NonNull String mode,
                                                       @NonNull String itemId,
                                                       double amount,
                                                       @Nullable String studentId,
                                                       @Nullable String title,
                                                       long holdExpiresAtMillis) {
        FeePayDialogFragment fragment = new FeePayDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_ITEM_TYPE, mode);
        args.putString(ARG_FEE_ID, itemId);
        args.putDouble(ARG_AMOUNT, amount);
        args.putString(ARG_STUDENT_ID, studentId);
        args.putString(ARG_ITEM_TITLE, title);
        args.putLong(ARG_HOLD_EXPIRES_AT, holdExpiresAtMillis);
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        binding = FinDialogFeePayBinding.inflate(getLayoutInflater());
        viewModel = new ViewModelProvider(this).get(FinanceViewModel.class);

        Bundle args = getArguments() != null ? getArguments() : new Bundle();
        String itemType = args.getString(ARG_ITEM_TYPE, MODE_FEE);
        String itemId = args.getString(ARG_FEE_ID, "");
        itemAmount = args.getDouble(ARG_AMOUNT, 0);
        String studentId = args.getString(ARG_STUDENT_ID, "");
        String rawTitle = args.getString(ARG_ITEM_TITLE, "");
        boolean isPenalty = MODE_PENALTY.equals(itemType);

        long argExpires = args.getLong(ARG_HOLD_EXPIRES_AT, 0L);
        hasRoomHoldLimit = !isPenalty && argExpires > 0L;
        if (hasRoomHoldLimit) {
            expiresAtMillis = argExpires;
        } else if (savedInstanceState != null && savedInstanceState.getLong(KEY_EXPIRES_AT, 0L) > 0L) {
            expiresAtMillis = savedInstanceState.getLong(KEY_EXPIRES_AT);
        } else {
            expiresAtMillis = System.currentTimeMillis() + Constants.ROOM_HOLD_DURATION_MILLIS;
        }

        String displayTitle = !TextUtils.isEmpty(rawTitle)
                ? rawTitle
                : getString(isPenalty ? R.string.fin_default_penalty_title : R.string.fin_default_fee_title);
        binding.tvPayItemTitle.setText(displayTitle);
        binding.tvPayItemAmount.setText(itemAmount > 0 ? FormatUtils.formatCurrency(itemAmount) : "—");

        transferContent = VietQrGenerator.buildTransferContent(itemId, studentId);
        String paymentCode = transferContent.replace(" ", "");
        if (paymentCode.length() < 4) {
            paymentCode = "KTXQR" + paymentCode;
        }
        final String resolvedTxRef = paymentCode;

        binding.tvPayInvoiceId.setText(!TextUtils.isEmpty(itemId) ? itemId : "—");
        binding.tvPayPaymentCode.setText(resolvedTxRef);
        binding.tvPayBankAccount.setText(
                Constants.VIETQR_BANK_NAME + " • " + Constants.VIETQR_ACCOUNT_NO);
        binding.tvQrCaption.setText("Nội dung CK: " + transferContent);

        binding.tvPayPaymentCode.setOnClickListener(v ->
                FormatUtils.copyToClipboard(
                        requireContext(), "payment_code", resolvedTxRef, "Đã sao chép mã thanh toán"));

        loadVietQr();

        alertDialog = new AlertDialog.Builder(requireContext())
                .setTitle(isPenalty ? R.string.fin_title_pay_penalty : R.string.fin_title_pay_fee)
                .setView(binding.getRoot())
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.fin_btn_confirm_paid, null)
                .create();

        alertDialog.setOnShowListener(d -> {
            Button positiveBtn = ((AlertDialog) d).getButton(AlertDialog.BUTTON_POSITIVE);
            if (positiveBtn != null) {
                positiveBtn.setOnClickListener(v -> {
                    if (expiresAtMillis <= System.currentTimeMillis()) {
                        handleQrExpired();
                        return;
                    }
                    binding.tvFeePayError.setVisibility(View.GONE);
                    if (isPenalty) {
                        viewModel.completePenaltyPayment(
                                itemId, Constants.PAYMENT_BANK_TRANSFER, resolvedTxRef);
                    } else {
                        viewModel.completeFeePayment(
                                itemId, Constants.PAYMENT_BANK_TRANSFER, resolvedTxRef);
                    }
                });
            }
            startCountdownTimer();
        });

        viewModel.getPayFeeEvent().observe(this, resource -> handlePayEvent(resource, false));
        viewModel.getPayPenaltyEvent().observe(this, resource -> handlePayEvent(resource, true));

        return alertDialog;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(KEY_EXPIRES_AT, expiresAtMillis);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null && !expiredHandled && expiresAtMillis > 0L) {
            startCountdownTimer();
        }
    }

    private void startCountdownTimer() {
        stopCountdownTimer();
        if (binding == null || expiredHandled) {
            return;
        }
        long remaining = expiresAtMillis - System.currentTimeMillis();
        binding.tvPayCountdown.setVisibility(View.VISIBLE);
        if (remaining <= 0L) {
            updateCountdownUi(0L);
            handleQrExpired();
            return;
        }
        updateCountdownUi(remaining);
        qrTimer = new CountDownTimer(remaining, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                updateCountdownUi(millisUntilFinished);
            }

            @Override
            public void onFinish() {
                updateCountdownUi(0L);
                handleQrExpired();
            }
        };
        qrTimer.start();
    }

    private void updateCountdownUi(long remainingMillis) {
        if (binding == null || !isAdded()) {
            return;
        }
        binding.tvPayCountdown.setText(
                getString(R.string.fin_qr_countdown, FormatUtils.formatCountdown(remainingMillis)));
        boolean urgent = remainingMillis < URGENT_THRESHOLD_MILLIS;
        binding.tvPayCountdown.setBackgroundResource(
                urgent ? R.drawable.bg_error_banner : R.drawable.bg_fin_countdown_banner);
        binding.tvPayCountdown.setTextColor(ContextCompat.getColor(
                requireContext(), urgent ? R.color.error_text : R.color.bed_pending));
    }

    private void stopCountdownTimer() {
        if (qrTimer != null) {
            qrTimer.cancel();
            qrTimer = null;
        }
    }

    private void handleQrExpired() {
        if (expiredHandled) {
            return;
        }
        expiredHandled = true;
        stopCountdownTimer();
        setConfirmLoading(false);
        if (alertDialog != null) {
            Button positiveBtn = alertDialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (positiveBtn != null) {
                positiveBtn.setEnabled(false);
            }
        }
        if (isAdded()) {
            if (!hasRoomHoldLimit) {
                Toast.makeText(requireContext(), R.string.fin_qr_expired_toast, Toast.LENGTH_LONG).show();
            }
            Bundle result = new Bundle();
            result.putBoolean(RESULT_EXPIRED, true);
            getParentFragmentManager().setFragmentResult(REQUEST_KEY, result);
        }
        dismissAllowingStateLoss();
    }

    private void loadVietQr() {
        if (binding == null) {
            return;
        }
        binding.pbVietqrLoading.setVisibility(View.VISIBLE);
        VietQrGenerator.fetchVietQrPng(itemAmount, transferContent, new ResultCallback<byte[]>() {
            @Override
            public void onSuccess(@Nullable byte[] pngBytes) {
                if (binding == null || !isAdded()) {
                    return;
                }
                binding.pbVietqrLoading.setVisibility(View.GONE);
                if (pngBytes != null && pngBytes.length > 0) {
                    Glide.with(FeePayDialogFragment.this)
                            .load(pngBytes)
                            .into(binding.ivVietqrCode);
                } else {
                    loadFallbackVietQr();
                }
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                loadFallbackVietQr();
            }
        });
    }

    private void loadFallbackVietQr() {
        if (binding == null || !isAdded()) {
            return;
        }
        String fallbackUrl = VietQrGenerator.buildFallbackQrUrl(itemAmount, transferContent);
        Glide.with(this)
                .load(fallbackUrl)
                .listener(new RequestListener<Drawable>() {
                    @Override
                    public boolean onLoadFailed(@Nullable GlideException e, Object model,
                                                @NonNull Target<Drawable> target, boolean isFirstResource) {
                        if (binding != null) {
                            binding.pbVietqrLoading.setVisibility(View.GONE);
                            binding.ivVietqrCode.setImageBitmap(
                                    VietQrGenerator.createMockQrBitmap(
                                            transferContent + "|" + Math.round(itemAmount),
                                            FALLBACK_QR_PX));
                        }
                        return true;
                    }

                    @Override
                    public boolean onResourceReady(@NonNull Drawable resource, @NonNull Object model,
                                                   Target<Drawable> target, @NonNull DataSource dataSource,
                                                   boolean isFirstResource) {
                        if (binding != null) {
                            binding.pbVietqrLoading.setVisibility(View.GONE);
                        }
                        return false;
                    }
                })
                .into(binding.ivVietqrCode);
    }

    private void handlePayEvent(@Nullable Resource<Void> resource, boolean isPenaltyEvent) {
        if (resource == null || binding == null) {
            return;
        }
        if (resource.getStatus() == Resource.Status.LOADING) {
            setConfirmLoading(true);
        } else if (resource.getStatus() == Resource.Status.SUCCESS) {
            stopCountdownTimer();
            setConfirmLoading(false);
            if (isPenaltyEvent) {
                viewModel.consumePayPenaltyEvent();
            } else {
                viewModel.consumePayFeeEvent();
            }
            Toast.makeText(
                    requireContext(),
                    isPenaltyEvent
                            ? "Đã thanh toán khoản phạt thành công"
                            : "Đã thanh toán hóa đơn thành công",
                    Toast.LENGTH_SHORT
            ).show();
            Bundle result = new Bundle();
            result.putBoolean(RESULT_PAID, true);
            getParentFragmentManager().setFragmentResult(REQUEST_KEY, result);
            dismiss();
        } else if (resource.getStatus() == Resource.Status.ERROR) {
            setConfirmLoading(false);
            if (isPenaltyEvent) {
                viewModel.consumePayPenaltyEvent();
            } else {
                viewModel.consumePayFeeEvent();
            }
            if (!isPenaltyEvent && Constants.ERR_BOOKING_EXPIRED.equals(resource.getMessage())) {
                handleQrExpired();
                return;
            }
            binding.tvFeePayError.setText(
                    FormatUtils.mapError(resource.getMessage(), "Không thể hoàn tất thanh toán."));
            binding.tvFeePayError.setVisibility(View.VISIBLE);
        }
    }

    private void setConfirmLoading(boolean loading) {
        if (binding != null) {
            binding.pbFeePay.setVisibility(loading ? View.VISIBLE : View.GONE);
        }
        if (alertDialog != null) {
            Button positiveBtn = alertDialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (positiveBtn != null) {
                positiveBtn.setEnabled(!loading);
            }
        }
    }

    @Override
    public void onDestroyView() {
        stopCountdownTimer();
        super.onDestroyView();
        alertDialog = null;
        binding = null;
    }
}
