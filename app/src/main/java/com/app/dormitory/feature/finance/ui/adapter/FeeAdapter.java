package com.app.dormitory.feature.finance.ui.adapter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.databinding.FinItemFeeBinding;
import com.app.dormitory.model.Fee;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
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

        private static final SimpleDateFormat DATE_FORMAT =
                new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        private static final NumberFormat CURRENCY_FORMAT =
                NumberFormat.getInstance(new Locale("vi", "VN"));

        private final FinItemFeeBinding binding;

        FeeViewHolder(@NonNull FinItemFeeBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Fee item, @NonNull OnFeeClickListener listener) {
            Context ctx = binding.getRoot().getContext();
            binding.tvFeeAmount.setText(CURRENCY_FORMAT.format(Math.round(item.getAmount())) + " đ");

            String studentLine = !TextUtils.isEmpty(item.getStudentName())
                    ? item.getStudentName() + " (" + item.getStudentId() + ")"
                    : item.getStudentId();
            binding.tvFeeStudent.setText(studentLine != null ? studentLine : "—");

            long dueMillis = item.getDueTimeMillis();
            String dueStr = dueMillis > 0 ? DATE_FORMAT.format(new Date(dueMillis)) : "Chưa rõ";
            String txPart = !TextUtils.isEmpty(item.getTxRef()) ? " • GD: " + item.getTxRef() : "";
            binding.tvFeeDue.setText("Hạn nộp: " + dueStr + txPart);

            if (item.isOverdue()) {
                binding.tvFeeOverdue.setVisibility(View.VISIBLE);
                binding.tvFeeOverdue.setBackgroundTintList(
                        ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.status_unpaid_bg)));
                binding.tvFeeOverdue.setTextColor(ContextCompat.getColor(ctx, R.color.status_unpaid_text));
            } else {
                binding.tvFeeOverdue.setVisibility(View.GONE);
            }

            String status = item.getStatus();
            int bgColor;
            int textColor;
            int labelRes;
            if (Constants.STATUS_PAID.equals(status)) {
                bgColor = R.color.status_paid_bg;
                textColor = R.color.status_paid_text;
                labelRes = R.string.fin_status_paid;
            } else if (Constants.STATUS_PENDING_VERIFY.equals(status)) {
                bgColor = R.color.status_pending_bg;
                textColor = R.color.status_pending_text;
                labelRes = R.string.fin_status_pending_verify;
            } else {
                bgColor = R.color.status_unpaid_bg;
                textColor = R.color.status_unpaid_text;
                labelRes = R.string.fin_status_unpaid;
            }

            binding.tvFeeStatus.setText(labelRes);
            binding.tvFeeStatus.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(ctx, bgColor)));
            binding.tvFeeStatus.setTextColor(ContextCompat.getColor(ctx, textColor));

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
                            && Objects.equals(oldItem.getTxRef(), newItem.getTxRef())
                            && oldItem.getDueTimeMillis() == newItem.getDueTimeMillis()
                            && Objects.equals(oldItem.getStudentName(), newItem.getStudentName());
                }
            };
}
