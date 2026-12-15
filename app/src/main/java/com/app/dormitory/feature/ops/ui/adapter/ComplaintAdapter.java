package com.app.dormitory.feature.ops.ui.adapter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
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
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault());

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

    static class ComplaintViewHolder extends RecyclerView.ViewHolder {

        private final OpsItemComplaintBinding binding;

        ComplaintViewHolder(@NonNull OpsItemComplaintBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Complaint item, @NonNull OnComplaintClickListener listener) {
            Context ctx = binding.getRoot().getContext();
            binding.tvComplaintType.setText(formatType(item.getType()));

            String roomText = TextUtils.isEmpty(item.getRoomId()) ? "Chưa xếp phòng" : "Phòng " + item.getRoomId();
            String studentText = TextUtils.isEmpty(item.getStudentName()) ? item.getStudentId() : item.getStudentName();
            binding.tvComplaintMeta.setText(roomText + " • " + studentText);
            binding.tvComplaintDesc.setText(item.getDescription());

            String staffText = TextUtils.isEmpty(item.getStaffName())
                    ? "Chưa phân công"
                    : "Xử lý: " + item.getStaffName();
            binding.tvComplaintStaff.setText(staffText);

            long millis = item.getComplaintTimeMillis();
            binding.tvComplaintDate.setText(millis > 0 ? DATE_FORMATTER.format(Instant.ofEpochMilli(millis)) : "");

            applyStatusBadge(ctx, item.getStatus());
            binding.getRoot().setOnClickListener(v -> listener.onComplaintClick(item));
        }

        private void applyStatusBadge(@NonNull Context ctx, String status) {
            int bgRes;
            int textRes;
            String label;
            if (Constants.COMPLAINT_STATUS_RESOLVED.equals(status)) {
                bgRes = R.color.status_approved_bg;
                textRes = R.color.status_approved_text;
                label = ctx.getString(R.string.ops_status_resolved);
            } else if (Constants.COMPLAINT_STATUS_CLOSED.equals(status)) {
                bgRes = R.color.status_closed_bg;
                textRes = R.color.status_closed_text;
                label = ctx.getString(R.string.ops_status_closed);
            } else if (Constants.COMPLAINT_STATUS_IN_PROGRESS.equals(status)) {
                bgRes = R.color.status_info_bg;
                textRes = R.color.status_info_text;
                label = ctx.getString(R.string.ops_status_in_progress);
            } else if (Constants.COMPLAINT_STATUS_ASSIGNED.equals(status)) {
                bgRes = R.color.status_info_bg;
                textRes = R.color.status_info_text;
                label = ctx.getString(R.string.ops_status_assigned);
            } else {
                bgRes = R.color.status_pending_bg;
                textRes = R.color.status_pending_text;
                label = ctx.getString(R.string.ops_status_open);
            }
            binding.tvComplaintStatus.setText(label);
            binding.tvComplaintStatus.setTextColor(ContextCompat.getColor(ctx, textRes));
            ViewCompat.setBackgroundTintList(
                    binding.tvComplaintStatus,
                    ColorStateList.valueOf(ContextCompat.getColor(ctx, bgRes))
            );
        }

        private String formatType(String type) {
            if (type == null) {
                return "Sự cố khác";
            }
            switch (type) {
                case Constants.COMPLAINT_TYPE_ELECTRICAL:
                    return "Điện (ELECTRICAL)";
                case Constants.COMPLAINT_TYPE_PLUMBING:
                    return "Nước (PLUMBING)";
                case Constants.COMPLAINT_TYPE_FURNITURE:
                    return "Nội thất (FURNITURE)";
                case Constants.COMPLAINT_TYPE_CLEANING:
                    return "Vệ sinh (CLEANING)";
                case Constants.COMPLAINT_TYPE_WIFI:
                    return "Mạng / Wifi (WIFI)";
                default:
                    return "Khác (OTHER)";
            }
        }
    }
}
