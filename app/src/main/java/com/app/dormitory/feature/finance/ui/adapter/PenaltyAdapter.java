package com.app.dormitory.feature.finance.ui.adapter;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.FormatUtils;
import com.app.dormitory.databinding.FinItemPenaltyBinding;
import com.app.dormitory.model.Penalty;

import java.util.Objects;

public class PenaltyAdapter extends ListAdapter<Penalty, PenaltyAdapter.PenaltyViewHolder> {

    public interface OnPenaltyClickListener {
        void onPenaltyClick(@NonNull Penalty penalty);
    }

    private final boolean showStudentInfo;
    private final OnPenaltyClickListener listener;

    public PenaltyAdapter(boolean showStudentInfo, @NonNull OnPenaltyClickListener listener) {
        super(DIFF_CALLBACK);
        this.showStudentInfo = showStudentInfo;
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
        holder.bind(getItem(position), showStudentInfo, listener);
    }

    static class PenaltyViewHolder extends RecyclerView.ViewHolder {

        private final FinItemPenaltyBinding binding;

        PenaltyViewHolder(@NonNull FinItemPenaltyBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Penalty item,
                  boolean showStudentInfo,
                  @NonNull OnPenaltyClickListener listener) {
            binding.tvPenaltyAmount.setText(FormatUtils.formatCurrency(item.getAmount()));
            binding.tvPenaltyDesc.setText(!TextUtils.isEmpty(item.getDescription())
                    ? item.getDescription() : "—");

            boolean isSettled = !Constants.STATUS_UNPAID.equals(item.getStatus());
            int amountColor = ContextCompat.getColor(
                    binding.getRoot().getContext(),
                    isSettled ? R.color.text_secondary : R.color.text_primary
            );
            binding.tvPenaltyAmount.setTextColor(amountColor);

            long dateMillis = item.getDateTimeMillis();
            String dateStr = dateMillis > 0 ? FormatUtils.formatDate(dateMillis) : "";
            String meta;
            if (showStudentInfo) {
                String student = !TextUtils.isEmpty(item.getStudentName())
                        ? item.getStudentName() : item.getStudentId();
                if (!TextUtils.isEmpty(student) && !TextUtils.isEmpty(dateStr)) {
                    meta = student + " · " + dateStr;
                } else {
                    meta = !TextUtils.isEmpty(student) ? student : dateStr;
                }
            } else {
                meta = dateStr;
            }
            binding.tvPenaltyMeta.setText(!TextUtils.isEmpty(meta) ? meta : "—");

            FormatUtils.applyStatusInline(
                    binding.viewPenaltyStatusDot, binding.tvPenaltyStatus, item.getStatus());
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
                            && Objects.equals(oldItem.getPaymentMethod(), newItem.getPaymentMethod())
                            && Objects.equals(oldItem.getReceiptNo(), newItem.getReceiptNo())
                            && Objects.equals(oldItem.getStudentName(), newItem.getStudentName())
                            && oldItem.getDateTimeMillis() == newItem.getDateTimeMillis();
                }
            };
}
