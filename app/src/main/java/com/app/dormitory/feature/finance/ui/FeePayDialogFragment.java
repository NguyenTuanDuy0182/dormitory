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
    private static final String[] METHOD_CODES = {
            Constants.PAYMENT_BANK_TRANSFER,
            Constants.PAYMENT_MOMO,
            Constants.PAYMENT_CASH
    };

    private FinDialogFeePayBinding binding;
    private FinanceViewModel viewModel;
    private int selectedMethodIndex = 0;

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

        String feeId = getArguments() != null ? getArguments().getString(ARG_FEE_ID, "") : "";
        String[] methodLabels = {
                FinanceUiHelper.formatPaymentMethod(Constants.PAYMENT_BANK_TRANSFER),
                FinanceUiHelper.formatPaymentMethod(Constants.PAYMENT_MOMO),
                FinanceUiHelper.formatPaymentMethod(Constants.PAYMENT_CASH)
        };

        ArrayAdapter<String> methodAdapter = new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_dropdown_item_1line, methodLabels);
        binding.actvPaymentMethod.setAdapter(methodAdapter);
        binding.actvPaymentMethod.setText(methodLabels[0], false);
        binding.actvPaymentMethod.setOnItemClickListener((parent, view, position, id) ->
                selectedMethodIndex = position);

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
                    String method = METHOD_CODES[selectedMethodIndex];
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
                binding.tvFeePayError.setText(
                        FinanceUiHelper.mapFinanceError(resource.getMessage(), "Không thể gửi thanh toán."));
                binding.tvFeePayError.setVisibility(View.VISIBLE);
            }
        });

        return dialog;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
