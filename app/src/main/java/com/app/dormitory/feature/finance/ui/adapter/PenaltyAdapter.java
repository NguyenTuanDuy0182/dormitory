package com.app.dormitory.feature.finance.ui.adapter;

import android.content.Context;
import android.content.res.ColorStateList;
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
import com.app.dormitory.databinding.FinItemPenaltyBinding;
import com.app.dormitory.model.Penalty;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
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

        private static final SimpleDateFormat DATE_FORMAT =
                new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        private static final NumberFormat CURRENCY_FORMAT =
                NumberFormat.getInstance(new Locale("vi", "VN"));

        private final FinItemPenaltyBinding binding;

        PenaltyViewHolder(@NonNull FinItemPenaltyBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Penalty item, @NonNull OnPenaltyClickListener listener) {
            Context ctx = binding.getRoot().getContext();
            binding.tvPenaltyAmount.setText(CURRENCY_FORMAT.format(Math.round(item.getAmount())) + " đ");
            binding.tvPenaltyDesc.setText(!TextUtils.isEmpty(item.getDescription())
                    ? item.getDescription() : "—");

            String student = !TextUtils.isEmpty(item.getStudentName())
                    ? item.getStudentName() + " (" + item.getStudentId() + ")"
                    : item.getStudentId();
            long dateMillis = item.getDateTimeMillis();
            String dateStr = dateMillis > 0 ? DATE_FORMAT.format(new Date(dateMillis)) : "";
            binding.tvPenaltyMeta.setText(dateStr.isEmpty() ? student : student + " • " + dateStr);

            String status = item.getStatus();
            int bgColor;
            int textColor;
            int labelRes;
            if (Constants.STATUS_PAID.equals(status)) {
                bgColor = R.color.status_paid_bg;
                textColor = R.color.status_paid_text;
                labelRes = R.string.fin_status_paid;
            } else if (Constants.STATUS_WAIVED.equals(status)) {
                bgColor = R.color.status_closed_bg;
                textColor = R.color.status_closed_text;
                labelRes = R.string.fin_status_waived;
            } else {
                bgColor = R.color.status_unpaid_bg;
                textColor = R.color.status_unpaid_text;
                labelRes = R.string.fin_status_unpaid;
            }

            binding.tvPenaltyStatus.setText(labelRes);
            binding.tvPenaltyStatus.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(ctx, bgColor)));
            binding.tvPenaltyStatus.setTextColor(ContextCompat.getColor(ctx, textColor));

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
                            && oldItem.getDateTimeMillis() == newItem.getDateTimeMillis();
                }
            };
}
