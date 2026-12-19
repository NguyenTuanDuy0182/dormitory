package com.app.dormitory.feature.finance.ui;

import android.app.Dialog;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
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
    public static final String MODE_FEE = "FEE";
    public static final String MODE_PENALTY = "PENALTY";

    private static final String ARG_ITEM_TYPE = "arg_item_type";
    private static final String ARG_FEE_ID = "arg_fee_id";
    private static final String ARG_ITEM_TITLE = "arg_item_title";
    private static final String ARG_AMOUNT = "arg_amount";
    private static final String ARG_STUDENT_ID = "arg_student_id";
    private static final int FALLBACK_QR_PX = 520;

    private FinDialogFeePayBinding binding;
    private FinanceViewModel viewModel;
    @Nullable
    private AlertDialog alertDialog;
    private double itemAmount = 0;
    private String transferContent = "";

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
        return createInstance(MODE_FEE, feeId, amount, studentId, title);
    }

    public static FeePayDialogFragment newInstanceForFee(@NonNull String feeId,
                                                         double amount,
                                                         @Nullable String studentId,
                                                         @Nullable String title,
                                                         @Nullable String subtitle) {
        return createInstance(MODE_FEE, feeId, amount, studentId, title);
    }

    public static FeePayDialogFragment newInstanceForPenalty(@NonNull String penaltyId,
                                                             double amount,
                                                             @Nullable String studentId,
                                                             @Nullable String title) {
        return createInstance(MODE_PENALTY, penaltyId, amount, studentId, title);
    }

    private static FeePayDialogFragment createInstance(@NonNull String mode,
                                                       @NonNull String itemId,
                                                       double amount,
                                                       @Nullable String studentId,
                                                       @Nullable String title) {
        FeePayDialogFragment fragment = new FeePayDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_ITEM_TYPE, mode);
        args.putString(ARG_FEE_ID, itemId);
        args.putDouble(ARG_AMOUNT, amount);
        args.putString(ARG_STUDENT_ID, studentId);
        args.putString(ARG_ITEM_TITLE, title);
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
            if (positiveBtn == null) {
                return;
            }
            positiveBtn.setOnClickListener(v -> {
                binding.tvFeePayError.setVisibility(View.GONE);
                if (isPenalty) {
                    viewModel.completePenaltyPayment(
                            itemId, Constants.PAYMENT_BANK_TRANSFER, resolvedTxRef);
                } else {
                    viewModel.completeFeePayment(
                            itemId, Constants.PAYMENT_BANK_TRANSFER, resolvedTxRef);
                }
            });
        });

        viewModel.getPayFeeEvent().observe(this, resource -> handlePayEvent(resource, false));
        viewModel.getPayPenaltyEvent().observe(this, resource -> handlePayEvent(resource, true));

        return alertDialog;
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
            getParentFragmentManager().setFragmentResult(REQUEST_KEY, new Bundle());
            dismiss();
        } else if (resource.getStatus() == Resource.Status.ERROR) {
            setConfirmLoading(false);
            if (isPenaltyEvent) {
                viewModel.consumePayPenaltyEvent();
            } else {
                viewModel.consumePayFeeEvent();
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
        super.onDestroyView();
        alertDialog = null;
        binding = null;
    }
}
