package com.app.dormitory.feature.ops.ui.adapter;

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
import com.app.dormitory.databinding.OpsItemComplaintBinding;
import com.app.dormitory.model.Complaint;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

public class ComplaintAdapter extends ListAdapter<Complaint, ComplaintAdapter.ComplaintViewHolder> {

    public interface OnComplaintClickListener {
        void onComplaintClick(@NonNull Complaint complaint);
    }

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("dd/MM").withZone(ZoneId.systemDefault());

    private static final DiffUtil.ItemCallback<Complaint> DIFF_CALLBACK = new DiffUtil.ItemCallback<Complaint>() {
        @Override
        public boolean areItemsTheSame(@NonNull Complaint oldItem, @NonNull Complaint newItem) {
            return Objects.equals(oldItem.getComplaintId(), newItem.getComplaintId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull Complaint oldItem, @NonNull Complaint newItem) {
            return Objects.equals(oldItem.getStatus(), newItem.getStatus())
                    && Objects.equals(oldItem.getDescription(), newItem.getDescription())
                    && Objects.equals(oldItem.getStaffMemberId(), newItem.getStaffMemberId())
                    && Objects.equals(oldItem.getStaffName(), newItem.getStaffName())
                    && Objects.equals(oldItem.getResolutionNote(), newItem.getResolutionNote())
                    && Objects.equals(oldItem.getEvidenceImageUrl(), newItem.getEvidenceImageUrl())
                    && oldItem.getComplaintTimeMillis() == newItem.getComplaintTimeMillis();
        }
    };

    private final OnComplaintClickListener listener;

    public ComplaintAdapter(@NonNull OnComplaintClickListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ComplaintViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        OpsItemComplaintBinding binding = OpsItemComplaintBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ComplaintViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ComplaintViewHolder holder, int position) {
        holder.bind(getItem(position), listener);
    }

    @NonNull
    public static String formatType(String type) {
        if (type == null) {
            return "Sự cố khác";
        }
        switch (type) {
            case Constants.COMPLAINT_TYPE_ELECTRICAL:
                return "Điện";
            case Constants.COMPLAINT_TYPE_PLUMBING:
                return "Nước";
            case Constants.COMPLAINT_TYPE_FURNITURE:
                return "Nội thất";
            case Constants.COMPLAINT_TYPE_CLEANING:
                return "Vệ sinh";
            case Constants.COMPLAINT_TYPE_WIFI:
                return "Mạng / Wifi";
            default:
                return "Khác";
        }
    }

    @NonNull
    public static String formatStatus(@NonNull Context ctx, String status) {
        if (Constants.COMPLAINT_STATUS_RESOLVED.equals(status)) {
            return ctx.getString(R.string.ops_status_resolved);
        }
        if (Constants.COMPLAINT_STATUS_CLOSED.equals(status)) {
            return ctx.getString(R.string.ops_status_closed);
        }
        if (Constants.COMPLAINT_STATUS_IN_PROGRESS.equals(status)) {
            return ctx.getString(R.string.ops_status_in_progress);
        }
        if (Constants.COMPLAINT_STATUS_ASSIGNED.equals(status)) {
            return ctx.getString(R.string.ops_status_assigned);
        }
        return ctx.getString(R.string.ops_status_open);
    }

    static class ComplaintViewHolder extends RecyclerView.ViewHolder {

        private final OpsItemComplaintBinding binding;

        ComplaintViewHolder(@NonNull OpsItemComplaintBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Complaint item, @NonNull OnComplaintClickListener listener) {
            Context ctx = binding.getRoot().getContext();
            String typeLabel = formatType(item.getType());
            String desc = !TextUtils.isEmpty(item.getDescription()) ? item.getDescription().trim() : "";
            binding.tvComplaintType.setText(desc.isEmpty() ? typeLabel : typeLabel + " · " + desc);

            String studentText = TextUtils.isEmpty(item.getStudentName()) ? item.getStudentId() : item.getStudentName();
            String roomText = TextUtils.isEmpty(item.getRoomId()) ? "Chưa xếp phòng" : item.getRoomId();
            binding.tvComplaintMeta.setText(studentText + " · " + roomText);

            long millis = item.getComplaintTimeMillis();
            binding.tvComplaintDate.setText(millis > 0 ? DATE_FORMATTER.format(Instant.ofEpochMilli(millis)) : "—");

            applyStatusInline(ctx, item.getStatus());
            binding.getRoot().setOnClickListener(v -> listener.onComplaintClick(item));
        }

        private void applyStatusInline(@NonNull Context ctx, String status) {
            int colorRes;
            if (Constants.COMPLAINT_STATUS_RESOLVED.equals(status)) {
                colorRes = R.color.status_approved_text;
            } else if (Constants.COMPLAINT_STATUS_CLOSED.equals(status)) {
                colorRes = R.color.status_closed_text;
            } else if (Constants.COMPLAINT_STATUS_IN_PROGRESS.equals(status)
                    || Constants.COMPLAINT_STATUS_ASSIGNED.equals(status)) {
                colorRes = R.color.status_info_text;
            } else {
                colorRes = R.color.status_pending_text;
            }
            int color = ContextCompat.getColor(ctx, colorRes);
            binding.viewComplaintStatusDot.setBackgroundTintList(ColorStateList.valueOf(color));
            binding.tvComplaintStatus.setText(formatStatus(ctx, status));
            binding.tvComplaintStatus.setTextColor(color);
        }
    }
}
