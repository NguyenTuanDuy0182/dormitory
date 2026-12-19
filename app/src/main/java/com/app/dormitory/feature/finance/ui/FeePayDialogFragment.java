package com.app.dormitory.feature.finance.ui;

import android.app.Dialog;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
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
    private static final String ARG_FEE_ID = "arg_fee_id";
    private static final String ARG_AMOUNT = "arg_amount";
    private static final String ARG_STUDENT_ID = "arg_student_id";
    private static final String[] METHOD_CODES = {
            Constants.PAYMENT_BANK_TRANSFER,
            Constants.PAYMENT_MOMO,
            Constants.PAYMENT_CASH
    };

    private FinDialogFeePayBinding binding;
    private FinanceViewModel viewModel;
    private int selectedMethodIndex = 0;
    private double feeAmount = 0;
    private String transferContent = "";
    private boolean qrLoaded = false;

    public static FeePayDialogFragment newInstance(@NonNull String feeId) {
        return newInstance(feeId, 0, null);
    }

    public static FeePayDialogFragment newInstance(@NonNull String feeId,
                                                   double amount,
                                                   @Nullable String studentId) {
        FeePayDialogFragment fragment = new FeePayDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_FEE_ID, feeId);
        args.putDouble(ARG_AMOUNT, amount);
        args.putString(ARG_STUDENT_ID, studentId);
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        binding = FinDialogFeePayBinding.inflate(getLayoutInflater());
        viewModel = new ViewModelProvider(this).get(FinanceViewModel.class);

        Bundle args = getArguments() != null ? getArguments() : new Bundle();
        String feeId = args.getString(ARG_FEE_ID, "");
        feeAmount = args.getDouble(ARG_AMOUNT, 0);
        String studentId = args.getString(ARG_STUDENT_ID, "");
        transferContent = VietQrGenerator.buildTransferContent(feeId, studentId);

        String[] methodLabels = {
                FormatUtils.formatPaymentMethod(Constants.PAYMENT_BANK_TRANSFER),
                FormatUtils.formatPaymentMethod(Constants.PAYMENT_MOMO),
                FormatUtils.formatPaymentMethod(Constants.PAYMENT_CASH)
        };

        ArrayAdapter<String> methodAdapter = new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_dropdown_item_1line, methodLabels);
        binding.actvPaymentMethod.setAdapter(methodAdapter);
        binding.actvPaymentMethod.setText(methodLabels[0], false);
        binding.actvPaymentMethod.setOnItemClickListener((parent, view, position, id) -> {
            selectedMethodIndex = position;
            updatePaymentModeUi();
        });

        binding.btnCopyAccount.setOnClickListener(v -> {
            String target = METHOD_CODES[selectedMethodIndex].equals(Constants.PAYMENT_MOMO)
                    ? Constants.MOMO_RECEIVER_PHONE
                    : Constants.VIETQR_ACCOUNT_NO;
            FormatUtils.copyToClipboard(requireContext(), "account", target, "Đã sao chép " + target);
        });

        binding.btnCopyContent.setOnClickListener(v ->
                FormatUtils.copyToClipboard(
                        requireContext(), "transfer_content", transferContent, "Đã sao chép nội dung CK"));

        binding.btnFillSampleRef.setOnClickListener(v -> {
            binding.etTxRef.setText(transferContent.replace(" ", ""));
            binding.tilTxRef.setError(null);
        });

        updatePaymentModeUi();

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.fin_title_pay_fee)
                .setView(binding.getRoot())
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.fin_btn_submit_payment, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    binding.tvFeePayError.setVisibility(View.GONE);
                    binding.tilTxRef.setError(null);

                    String txRef = binding.etTxRef.getText() != null
                            ? binding.etTxRef.getText().toString().trim() : "";
                    if (txRef.length() < 4) {
                        binding.tilTxRef.setError("Mã giao dịch tối thiểu 4 ký tự");
                        return;
                    }
                    viewModel.submitPayment(feeId, METHOD_CODES[selectedMethodIndex], txRef);
                }));

        viewModel.getPayFeeEvent().observe(this, resource -> {
            if (resource == null || binding == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbFeePay.setVisibility(View.VISIBLE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbFeePay.setVisibility(View.GONE);
                viewModel.consumePayFeeEvent();
                Toast.makeText(requireContext(), "Đã gửi xác nhận thanh toán", Toast.LENGTH_SHORT).show();
                getParentFragmentManager().setFragmentResult(REQUEST_KEY, new Bundle());
                dismiss();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbFeePay.setVisibility(View.GONE);
                viewModel.consumePayFeeEvent();
                binding.tvFeePayError.setText(
                        FormatUtils.mapError(resource.getMessage(), "Không thể gửi thanh toán."));
                binding.tvFeePayError.setVisibility(View.VISIBLE);
            }
        });

        return dialog;
    }

    private void updatePaymentModeUi() {
        if (binding == null) {
            return;
        }
        String method = METHOD_CODES[selectedMethodIndex];
        String amountText = feeAmount > 0 ? FormatUtils.formatCurrency(feeAmount) : "Theo hóa đơn";

        if (Constants.PAYMENT_BANK_TRANSFER.equals(method)) {
            binding.tvQrTitle.setVisibility(View.VISIBLE);
            binding.tvQrTitle.setText(R.string.fin_vietqr_title);
            binding.layoutQrPreview.setVisibility(View.VISIBLE);
            binding.layoutCopyActions.setVisibility(View.VISIBLE);
            binding.btnCopyAccount.setText(R.string.fin_btn_copy_account);
            binding.btnFillSampleRef.setVisibility(View.VISIBLE);
            binding.tvPaymentDetails.setText(
                    "Ngân hàng: " + Constants.VIETQR_BANK_NAME
                            + "\nSố tài khoản: " + Constants.VIETQR_ACCOUNT_NO
                            + "\nChủ tài khoản: " + Constants.VIETQR_ACCOUNT_NAME
                            + "\nSố tiền: " + amountText
                            + "\nNội dung CK: " + transferContent
            );
            loadVietQrOnce();
        } else if (Constants.PAYMENT_MOMO.equals(method)) {
            binding.tvQrTitle.setVisibility(View.VISIBLE);
            binding.tvQrTitle.setText(R.string.fin_momo_title);
            binding.layoutQrPreview.setVisibility(View.GONE);
            binding.tvVietqrError.setVisibility(View.GONE);
            binding.layoutCopyActions.setVisibility(View.VISIBLE);
            binding.btnCopyAccount.setText(R.string.fin_btn_copy_phone);
            binding.btnFillSampleRef.setVisibility(View.VISIBLE);
            binding.tvPaymentDetails.setText(
                    "Ví MoMo KTX: " + Constants.MOMO_RECEIVER_PHONE
                            + "\nChủ ví: " + Constants.VIETQR_ACCOUNT_NAME
                            + "\nSố tiền: " + amountText
                            + "\nNội dung chuyển: " + transferContent
            );
        } else {
            binding.tvQrTitle.setVisibility(View.GONE);
            binding.layoutQrPreview.setVisibility(View.GONE);
            binding.tvVietqrError.setVisibility(View.GONE);
            binding.layoutCopyActions.setVisibility(View.GONE);
            binding.btnFillSampleRef.setVisibility(View.GONE);
            binding.tvPaymentDetails.setText(R.string.fin_cash_instruction);
        }
    }

    private void loadVietQrOnce() {
        if (qrLoaded || binding == null) {
            return;
        }
        binding.pbVietqrLoading.setVisibility(View.VISIBLE);
        binding.tvVietqrError.setVisibility(View.GONE);

        VietQrGenerator.fetchVietQrPng(feeAmount, transferContent, new ResultCallback<byte[]>() {
            @Override
            public void onSuccess(@Nullable byte[] pngBytes) {
                if (binding == null || !isAdded()) {
                    return;
                }
                binding.pbVietqrLoading.setVisibility(View.GONE);
                if (pngBytes != null && pngBytes.length > 0) {
                    qrLoaded = true;
                    Glide.with(FeePayDialogFragment.this)
                            .load(pngBytes)
                            .into(binding.ivVietqrCode);
                } else {
                    loadFallbackQr();
                }
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                loadFallbackQr();
            }
        });
    }

    private void loadFallbackQr() {
        if (binding == null || !isAdded()) {
            return;
        }
        String fallbackUrl = VietQrGenerator.buildFallbackQrUrl(feeAmount, transferContent);
        Glide.with(this)
                .load(fallbackUrl)
                .listener(new RequestListener<Drawable>() {
                    @Override
                    public boolean onLoadFailed(@Nullable GlideException e, Object model,
                                                @NonNull Target<Drawable> target, boolean isFirstResource) {
                        if (binding != null) {
                            binding.pbVietqrLoading.setVisibility(View.GONE);
                            binding.tvVietqrError.setVisibility(View.VISIBLE);
                        }
                        return false;
                    }

                    @Override
                    public boolean onResourceReady(@NonNull Drawable resource, @NonNull Object model,
                                                   Target<Drawable> target, @NonNull DataSource dataSource,
                                                   boolean isFirstResource) {
                        qrLoaded = true;
                        if (binding != null) {
                            binding.pbVietqrLoading.setVisibility(View.GONE);
                            binding.tvVietqrError.setVisibility(View.GONE);
                        }
                        return false;
                    }
                })
                .into(binding.ivVietqrCode);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
