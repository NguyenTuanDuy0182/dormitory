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
import com.app.dormitory.core.FormatUtils;
import com.app.dormitory.core.Resource;
import com.app.dormitory.databinding.FinDialogEditPenaltyBinding;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;

public class EditPenaltyDialogFragment extends DialogFragment {

    public static final String REQUEST_KEY = "edit_penalty_result";
    private static final String ARG_PENALTY_ID = "arg_penalty_id";
    private static final String ARG_AMOUNT = "arg_amount";
    private static final String ARG_STATUS = "arg_status";
    private static final String ARG_DESC = "arg_desc";
    private static final String[] STATUS_CODES = {
            Constants.STATUS_UNPAID,
            Constants.STATUS_WAIVED
    };

    private FinDialogEditPenaltyBinding binding;
    private FinanceViewModel viewModel;
    private int selectedStatusIndex = 0;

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

        String[] statusLabels = {
                getString(R.string.fin_status_unpaid),
                getString(R.string.fin_status_waived)
        };

        selectedStatusIndex = Constants.STATUS_WAIVED.equals(status) ? 1 : 0;
        ArrayAdapter<String> statusAdapter = new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_dropdown_item_1line, statusLabels);
        binding.actvEditPenaltyStatus.setAdapter(statusAdapter);
        binding.actvEditPenaltyStatus.setText(statusLabels[selectedStatusIndex], false);
        binding.etEditPenaltyAmount.setText(String.valueOf(Math.round(amount)));
        binding.etEditPenaltyAmount.setEnabled(selectedStatusIndex == 0);
        binding.etEditPenaltyDesc.setText(desc);

        binding.actvEditPenaltyStatus.setOnItemClickListener((parent, view, position, id) -> {
            selectedStatusIndex = position;
            if (Constants.STATUS_WAIVED.equals(STATUS_CODES[position])) {
                binding.etEditPenaltyAmount.setText("0");
                binding.etEditPenaltyAmount.setEnabled(false);
                binding.tilEditPenaltyAmount.setError(null);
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
                    binding.tvEditPenaltyError.setVisibility(View.GONE);
                    binding.tilEditPenaltyAmount.setError(null);
                    binding.tilEditPenaltyDesc.setError(null);

                    String chosenStatus = STATUS_CODES[selectedStatusIndex];
                    boolean waiving = Constants.STATUS_WAIVED.equals(chosenStatus);
                    String amountText = binding.etEditPenaltyAmount.getText() != null
                            ? binding.etEditPenaltyAmount.getText().toString().trim() : "0";
                    String newDesc = binding.etEditPenaltyDesc.getText() != null
                            ? binding.etEditPenaltyDesc.getText().toString().trim() : "";

                    double newAmount = 0;
                    if (!waiving) {
                        try {
                            newAmount = Double.parseDouble(amountText);
                            if (newAmount <= 0) {
                                binding.tilEditPenaltyAmount.setError("Số tiền phải lớn hơn 0");
                                return;
                            }
                        } catch (NumberFormatException ex) {
                            binding.tilEditPenaltyAmount.setError("Số tiền không hợp lệ");
                            return;
                        }
                    }
                    if (newDesc.length() < 5) {
                        binding.tilEditPenaltyDesc.setError("Lý do tối thiểu 5 ký tự");
                        return;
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
                binding.tvEditPenaltyError.setText(
                        FormatUtils.mapError(resource.getMessage(), "Không thể cập nhật khoản phạt."));
                binding.tvEditPenaltyError.setVisibility(View.VISIBLE);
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
