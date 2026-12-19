package com.app.dormitory.feature.finance.ui.adapter;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.FormatUtils;
import com.app.dormitory.databinding.FinItemFeeBinding;
import com.app.dormitory.model.Fee;

import java.util.Objects;

public class FeeAdapter extends ListAdapter<Fee, FeeAdapter.FeeViewHolder> {

    public interface OnFeeClickListener {
        void onFeeClick(@NonNull Fee fee);
    }

    private final boolean showStudentInfo;
    private final OnFeeClickListener listener;

    public FeeAdapter(boolean showStudentInfo, @NonNull OnFeeClickListener listener) {
        super(DIFF_CALLBACK);
        this.showStudentInfo = showStudentInfo;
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
        holder.bind(getItem(position), showStudentInfo, listener);
    }

    static class FeeViewHolder extends RecyclerView.ViewHolder {

        private final FinItemFeeBinding binding;

        FeeViewHolder(@NonNull FinItemFeeBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Fee item,
                  boolean showStudentInfo,
                  @NonNull OnFeeClickListener listener) {
            String title = !TextUtils.isEmpty(item.getTitle())
                    ? item.getTitle()
                    : binding.getRoot().getContext().getString(R.string.fin_default_fee_title);
            binding.tvFeeTitle.setText(title);
            binding.tvFeeAmount.setText(FormatUtils.formatCurrency(item.getAmount()));

            if (showStudentInfo) {
                String studentLine = !TextUtils.isEmpty(item.getStudentName())
                        ? item.getStudentName() + " • " + item.getStudentId()
                        : item.getStudentId();
                if (!TextUtils.isEmpty(item.getRoomId())) {
                    studentLine = !TextUtils.isEmpty(studentLine)
                            ? studentLine + " • P. " + item.getRoomId()
                            : "Phòng " + item.getRoomId();
                }
                binding.tvFeeSubtitle.setText(!TextUtils.isEmpty(studentLine) ? studentLine : "—");
                binding.tvFeeSubtitle.setVisibility(View.VISIBLE);
            } else if (!TextUtils.isEmpty(item.getDescription())) {
                binding.tvFeeSubtitle.setText(item.getDescription());
                binding.tvFeeSubtitle.setVisibility(View.VISIBLE);
            } else if (!TextUtils.isEmpty(item.getRoomId())) {
                binding.tvFeeSubtitle.setText("Phòng " + item.getRoomId());
                binding.tvFeeSubtitle.setVisibility(View.VISIBLE);
            } else {
                binding.tvFeeSubtitle.setVisibility(View.GONE);
            }

            String metaText;
            if (Constants.STATUS_PAID.equals(item.getStatus()) && item.getCollectedTimeMillis() > 0) {
                metaText = "Đã nộp: " + FormatUtils.formatDate(item.getCollectedTimeMillis());
            } else {
                String period = FormatUtils.resolveBillingPeriod(
                        item.getBillingPeriod(), item.getTitle(), item.getDescription());
                if (!TextUtils.isEmpty(period)) {
                    metaText = "Kỳ " + period;
                    if (item.getBillingDays() != null && item.getBillingDays() > 0) {
                        metaText += " (" + item.getBillingDays() + " ngày)";
                    }
                } else if (item.getCreatedTimeMillis() > 0) {
                    metaText = "Lập ngày " + FormatUtils.formatDate(item.getCreatedTimeMillis());
                } else {
                    metaText = FormatUtils.formatFeeTypeLabel(item.getFeeType(), title);
                }
            }
            if (!TextUtils.isEmpty(item.getTxRef())) {
                metaText += " • GD: " + item.getTxRef();
            }
            binding.tvFeeDueMeta.setText(metaText);

            FormatUtils.applyStatusBadge(binding.tvFeeStatus, item.getStatus());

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
                            && Objects.equals(oldItem.getTitle(), newItem.getTitle())
                            && Objects.equals(oldItem.getDescription(), newItem.getDescription())
                            && Objects.equals(oldItem.getFeeType(), newItem.getFeeType())
                            && Objects.equals(oldItem.getBillingPeriod(), newItem.getBillingPeriod())
                            && Objects.equals(oldItem.getPeriodStartDate(), newItem.getPeriodStartDate())
                            && Objects.equals(oldItem.getPeriodEndDate(), newItem.getPeriodEndDate())
                            && Objects.equals(oldItem.getBillingDays(), newItem.getBillingDays())
                            && Objects.equals(oldItem.getTaxCode(), newItem.getTaxCode())
                            && Objects.equals(oldItem.getRoomId(), newItem.getRoomId())
                            && Objects.equals(oldItem.getStatus(), newItem.getStatus())
                            && Objects.equals(oldItem.getPaymentMethod(), newItem.getPaymentMethod())
                            && Objects.equals(oldItem.getTxRef(), newItem.getTxRef())
                            && oldItem.getCreatedTimeMillis() == newItem.getCreatedTimeMillis()
                            && oldItem.getCollectedTimeMillis() == newItem.getCollectedTimeMillis()
                            && Objects.equals(oldItem.getStudentName(), newItem.getStudentName());
                }
            };
}
