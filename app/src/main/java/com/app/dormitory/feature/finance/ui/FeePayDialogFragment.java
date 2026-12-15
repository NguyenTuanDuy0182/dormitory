package com.app.dormitory.feature.finance.ui;

import android.app.Dialog;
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
import com.app.dormitory.core.Resource;
import com.app.dormitory.databinding.FinDialogFeePayBinding;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;

public class FeePayDialogFragment extends DialogFragment {

    public static final String REQUEST_KEY = "fee_pay_result";
    private static final String ARG_FEE_ID = "arg_fee_id";
    private static final String[] PAYMENT_METHODS = {
            Constants.PAYMENT_BANK_TRANSFER,
            Constants.PAYMENT_MOMO,
            Constants.PAYMENT_CASH
    };

    private FinDialogFeePayBinding binding;
    private FinanceViewModel viewModel;

    public static FeePayDialogFragment newInstance(@NonNull String feeId) {
        FeePayDialogFragment fragment = new FeePayDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_FEE_ID, feeId);
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        binding = FinDialogFeePayBinding.inflate(getLayoutInflater());
        viewModel = new ViewModelProvider(this).get(FinanceViewModel.class);

        String feeId = getArguments() != null ? getArguments().getString(ARG_FEE_ID) : "";

        ArrayAdapter<String> methodAdapter = new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_dropdown_item_1line, PAYMENT_METHODS);
        binding.actvPaymentMethod.setAdapter(methodAdapter);
        binding.actvPaymentMethod.setText(PAYMENT_METHODS[0], false);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.fin_title_pay_fee)
                .setView(binding.getRoot())
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.fin_btn_submit_payment, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String method = binding.actvPaymentMethod.getText() != null
                            ? binding.actvPaymentMethod.getText().toString().trim() : "";
                    String txRef = binding.etTxRef.getText() != null
                            ? binding.etTxRef.getText().toString().trim() : "";
                    viewModel.submitPayment(feeId, method, txRef);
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
                Toast.makeText(requireContext(), mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });

        return dialog;
    }

    @NonNull
    private String mapError(@Nullable String code) {
        if (Constants.ERR_ALREADY_PAID.equals(code)) {
            return "Hóa đơn đã được xác nhận thanh toán trước đó.";
        }
        if (Constants.ERR_VALIDATION.equals(code)) {
            return "Mã giao dịch cần tối thiểu 4 ký tự.";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Bạn chỉ có thể thanh toán hóa đơn của chính mình.";
        }
        return code != null ? code : "Không thể gửi thanh toán.";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
