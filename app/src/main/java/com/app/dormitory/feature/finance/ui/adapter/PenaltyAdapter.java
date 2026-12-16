package com.app.dormitory.feature.finance.ui.adapter;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.app.dormitory.databinding.FinItemPenaltyBinding;
import com.app.dormitory.feature.finance.ui.FinanceUiHelper;
import com.app.dormitory.model.Penalty;

import java.util.Objects;

public class PenaltyAdapter extends ListAdapter<Penalty, PenaltyAdapter.PenaltyViewHolder> {

    public interface OnPenaltyClickListener {
        void onPenaltyClick(@NonNull Penalty penalty);
    }

    private final OnPenaltyClickListener listener;

    public PenaltyAdapter(@NonNull OnPenaltyClickListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    @NonNull
    @Override
    public PenaltyViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        FinItemPenaltyBinding binding = FinItemPenaltyBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new PenaltyViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull PenaltyViewHolder holder, int position) {
        holder.bind(getItem(position), listener);
    }

    static class PenaltyViewHolder extends RecyclerView.ViewHolder {

        private final FinItemPenaltyBinding binding;

        PenaltyViewHolder(@NonNull FinItemPenaltyBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Penalty item, @NonNull OnPenaltyClickListener listener) {
            Context ctx = binding.getRoot().getContext();
            binding.tvPenaltyAmount.setText(FinanceUiHelper.formatCurrency(item.getAmount()));

            String student = !TextUtils.isEmpty(item.getStudentName())
                    ? item.getStudentName() + " • " + item.getStudentId()
                    : item.getStudentId();
            binding.tvPenaltyStudent.setText(!TextUtils.isEmpty(student) ? student : "—");

            binding.tvPenaltyDesc.setText(!TextUtils.isEmpty(item.getDescription())
                    ? item.getDescription() : "—");

            String receiptText = !TextUtils.isEmpty(item.getReceiptNo())
                    ? "Biên lai: " + item.getReceiptNo()
                    : "Chưa có biên lai";
            binding.tvPenaltyReceipt.setText(receiptText);

            long dateMillis = item.getDateTimeMillis();
            binding.tvPenaltyMeta.setText(dateMillis > 0 ? FinanceUiHelper.formatDate(dateMillis) : "");

            FinanceUiHelper.applyPenaltyStatusBadge(ctx, binding.tvPenaltyStatus, item.getStatus());
            binding.getRoot().setOnClickListener(v -> listener.onPenaltyClick(item));
        }
    }

    private static final DiffUtil.ItemCallback<Penalty> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<Penalty>() {
                @Override
                public boolean areItemsTheSame(@NonNull Penalty oldItem, @NonNull Penalty newItem) {
                    return Objects.equals(oldItem.getPenaltyId(), newItem.getPenaltyId());
                }

                @Override
                public boolean areContentsTheSame(@NonNull Penalty oldItem, @NonNull Penalty newItem) {
                    return Double.compare(oldItem.getAmount(), newItem.getAmount()) == 0
                            && Objects.equals(oldItem.getStatus(), newItem.getStatus())
                            && Objects.equals(oldItem.getDescription(), newItem.getDescription())
                            && Objects.equals(oldItem.getReceiptNo(), newItem.getReceiptNo())
                            && Objects.equals(oldItem.getStudentName(), newItem.getStudentName())
                            && oldItem.getDateTimeMillis() == newItem.getDateTimeMillis();
                }
            };
}
