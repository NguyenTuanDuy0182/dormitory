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
import com.app.dormitory.databinding.FinDialogEditPenaltyBinding;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;

public class EditPenaltyDialogFragment extends DialogFragment {

    public static final String REQUEST_KEY = "edit_penalty_result";
    private static final String ARG_PENALTY_ID = "arg_penalty_id";
    private static final String ARG_AMOUNT = "arg_amount";
    private static final String ARG_STATUS = "arg_status";
    private static final String ARG_DESC = "arg_desc";
    private static final String[] EDIT_STATUSES = {
            Constants.STATUS_UNPAID,
            Constants.STATUS_WAIVED
    };

    private FinDialogEditPenaltyBinding binding;
    private FinanceViewModel viewModel;

    public static EditPenaltyDialogFragment newInstance(@NonNull String penaltyId,
                                                        double amount,
                                                        @Nullable String status,
                                                        @Nullable String desc) {
        EditPenaltyDialogFragment fragment = new EditPenaltyDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_PENALTY_ID, penaltyId);
        args.putDouble(ARG_AMOUNT, amount);
        args.putString(ARG_STATUS, status);
        args.putString(ARG_DESC, desc);
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        binding = FinDialogEditPenaltyBinding.inflate(getLayoutInflater());
        viewModel = new ViewModelProvider(this).get(FinanceViewModel.class);

        Bundle args = getArguments() != null ? getArguments() : new Bundle();
        String penaltyId = args.getString(ARG_PENALTY_ID, "");
        double amount = args.getDouble(ARG_AMOUNT, 0);
        String status = args.getString(ARG_STATUS, Constants.STATUS_UNPAID);
        String desc = args.getString(ARG_DESC, "");

        ArrayAdapter<String> statusAdapter = new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_dropdown_item_1line, EDIT_STATUSES);
        binding.actvEditPenaltyStatus.setAdapter(statusAdapter);
        binding.actvEditPenaltyStatus.setText(
                Constants.STATUS_WAIVED.equals(status) ? Constants.STATUS_WAIVED : Constants.STATUS_UNPAID,
                false);
        binding.etEditPenaltyAmount.setText(String.valueOf(Math.round(amount)));
        binding.etEditPenaltyDesc.setText(desc);

        binding.actvEditPenaltyStatus.setOnItemClickListener((parent, view, position, id) -> {
            if (Constants.STATUS_WAIVED.equals(EDIT_STATUSES[position])) {
                binding.etEditPenaltyAmount.setText("0");
                binding.etEditPenaltyAmount.setEnabled(false);
            } else {
                binding.etEditPenaltyAmount.setEnabled(true);
            }
        });

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.fin_title_edit_penalty)
                .setView(binding.getRoot())
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.fin_btn_save_penalty, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String chosenStatus = binding.actvEditPenaltyStatus.getText() != null
                            ? binding.actvEditPenaltyStatus.getText().toString().trim() : "";
                    String amountText = binding.etEditPenaltyAmount.getText() != null
                            ? binding.etEditPenaltyAmount.getText().toString().trim() : "0";
                    String newDesc = binding.etEditPenaltyDesc.getText() != null
                            ? binding.etEditPenaltyDesc.getText().toString().trim() : "";

                    double newAmount;
                    try {
                        newAmount = Double.parseDouble(amountText);
                    } catch (NumberFormatException ex) {
                        newAmount = 0;
                    }
                    viewModel.updatePenalty(penaltyId, newAmount, chosenStatus, newDesc);
                }));

        viewModel.getUpdatePenaltyEvent().observe(this, resource -> {
            if (resource == null || binding == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbEditPenalty.setVisibility(View.VISIBLE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbEditPenalty.setVisibility(View.GONE);
                viewModel.consumeUpdatePenaltyEvent();
                Toast.makeText(requireContext(), "Đã cập nhật khoản phạt", Toast.LENGTH_SHORT).show();
                getParentFragmentManager().setFragmentResult(REQUEST_KEY, new Bundle());
                dismiss();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbEditPenalty.setVisibility(View.GONE);
                viewModel.consumeUpdatePenaltyEvent();
                Toast.makeText(requireContext(), mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });

        return dialog;
    }

    @NonNull
    private String mapError(@Nullable String code) {
        if (Constants.ERR_CANNOT_EDIT_PAID_PENALTY.equals(code)) {
            return "Không thể sửa khoản phạt đã thu tiền.";
        }
        if (Constants.ERR_INVALID_STATUS.equals(code)) {
            return "Trạng thái chỉ được là UNPAID hoặc WAIVED.";
        }
        if (Constants.ERR_VALIDATION.equals(code)) {
            return "Kiểm tra lại số tiền và lý do (>= 5 ký tự).";
        }
        return code != null ? code : "Không thể cập nhật khoản phạt.";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
