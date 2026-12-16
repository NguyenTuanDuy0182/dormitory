package com.app.dormitory.feature.finance.ui.adapter;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.app.dormitory.databinding.FinItemFeeBinding;
import com.app.dormitory.feature.finance.ui.FinanceUiHelper;
import com.app.dormitory.model.Fee;

import java.util.Objects;

public class FeeAdapter extends ListAdapter<Fee, FeeAdapter.FeeViewHolder> {

    public interface OnFeeClickListener {
        void onFeeClick(@NonNull Fee fee);
    }

    private final OnFeeClickListener listener;

    public FeeAdapter(@NonNull OnFeeClickListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    @NonNull
    @Override
    public FeeViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        FinItemFeeBinding binding = FinItemFeeBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new FeeViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull FeeViewHolder holder, int position) {
        holder.bind(getItem(position), listener);
    }

    static class FeeViewHolder extends RecyclerView.ViewHolder {

        private final FinItemFeeBinding binding;

        FeeViewHolder(@NonNull FinItemFeeBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Fee item, @NonNull OnFeeClickListener listener) {
            Context ctx = binding.getRoot().getContext();
            binding.tvFeeAmount.setText(FinanceUiHelper.formatCurrency(item.getAmount()));

            String studentLine = !TextUtils.isEmpty(item.getStudentName())
                    ? item.getStudentName() + " • " + item.getStudentId()
                    : item.getStudentId();
            binding.tvFeeStudent.setText(!TextUtils.isEmpty(studentLine) ? studentLine : "—");

            String paymentMeta;
            if (!TextUtils.isEmpty(item.getTxRef())) {
                String method = !TextUtils.isEmpty(item.getPaymentMethod())
                        ? FinanceUiHelper.formatPaymentMethod(item.getPaymentMethod()) + " • "
                        : "";
                paymentMeta = method + "GD: " + item.getTxRef();
            } else {
                paymentMeta = "Chưa gửi xác nhận thanh toán";
            }
            binding.tvFeePaymentMeta.setText(paymentMeta);

            long dueMillis = item.getDueTimeMillis();
            binding.tvFeeDue.setText("Hạn: " + FinanceUiHelper.formatDate(dueMillis));

            FinanceUiHelper.applyOverdueBadge(ctx, binding.tvFeeOverdue, item.isOverdue());
            FinanceUiHelper.applyFeeStatusBadge(ctx, binding.tvFeeStatus, item.getStatus());

            binding.getRoot().setOnClickListener(v -> listener.onFeeClick(item));
        }
    }

    private static final DiffUtil.ItemCallback<Fee> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<Fee>() {
                @Override
                public boolean areItemsTheSame(@NonNull Fee oldItem, @NonNull Fee newItem) {
                    return Objects.equals(oldItem.getFeeId(), newItem.getFeeId());
                }

                @Override
                public boolean areContentsTheSame(@NonNull Fee oldItem, @NonNull Fee newItem) {
                    return Double.compare(oldItem.getAmount(), newItem.getAmount()) == 0
                            && Objects.equals(oldItem.getStatus(), newItem.getStatus())
                            && Objects.equals(oldItem.getPaymentMethod(), newItem.getPaymentMethod())
                            && Objects.equals(oldItem.getTxRef(), newItem.getTxRef())
                            && oldItem.getDueTimeMillis() == newItem.getDueTimeMillis()
                            && Objects.equals(oldItem.getStudentName(), newItem.getStudentName());
                }
            };
}
