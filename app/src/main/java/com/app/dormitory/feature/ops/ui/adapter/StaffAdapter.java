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
import com.app.dormitory.databinding.OpsItemStaffBinding;
import com.app.dormitory.model.StaffMember;

import java.util.Objects;

public class StaffAdapter extends ListAdapter<StaffMember, StaffAdapter.StaffViewHolder> {

    private static final DiffUtil.ItemCallback<StaffMember> DIFF_CALLBACK = new DiffUtil.ItemCallback<StaffMember>() {
        @Override
        public boolean areItemsTheSame(@NonNull StaffMember oldItem, @NonNull StaffMember newItem) {
            return Objects.equals(oldItem.getId(), newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull StaffMember oldItem, @NonNull StaffMember newItem) {
            return Objects.equals(oldItem.getRole(), newItem.getRole())
                    && Objects.equals(oldItem.getName(), newItem.getName())
                    && Objects.equals(oldItem.getContact(), newItem.getContact())
                    && Objects.equals(oldItem.getEmail(), newItem.getEmail())
                    && Objects.equals(oldItem.getDormitoryAssigned(), newItem.getDormitoryAssigned())
                    && Objects.equals(oldItem.getShift(), newItem.getShift())
                    && Objects.equals(oldItem.getWing(), newItem.getWing())
                    && Objects.equals(oldItem.getFloor(), newItem.getFloor())
                    && Objects.equals(oldItem.getManagerId(), newItem.getManagerId());
        }
    };

    public StaffAdapter() {
        super(DIFF_CALLBACK);
    }

    @NonNull
    @Override
    public StaffViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        OpsItemStaffBinding binding = OpsItemStaffBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new StaffViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull StaffViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    @NonNull
    public static String formatRole(String role) {
        if (Constants.ROLE_ADMIN.equals(role)) {
            return "Quản trị viên";
        }
        if (Constants.ROLE_SUPERVISOR.equals(role)) {
            return "Giám sát";
        }
        if (Constants.ROLE_WARDEN.equals(role)) {
            return "Quản lý tòa";
        }
        if (Constants.ROLE_MAINTENANCE.equals(role)) {
            return "Bảo trì";
        }
        if (Constants.ROLE_HMC.equals(role)) {
            return "Ban tự quản";
        }
        return TextUtils.isEmpty(role) ? "Nhân sự" : role;
    }

    @NonNull
    public static String formatShift(String shift) {
        if (Constants.SHIFT_MORNING.equals(shift)) {
            return "Ca sáng";
        }
        if (Constants.SHIFT_AFTERNOON.equals(shift)) {
            return "Ca chiều";
        }
        if (Constants.SHIFT_NIGHT.equals(shift)) {
            return "Ca đêm";
        }
        return TextUtils.isEmpty(shift) ? "-" : shift;
    }

    static class StaffViewHolder extends RecyclerView.ViewHolder {

        private final OpsItemStaffBinding binding;

        StaffViewHolder(@NonNull OpsItemStaffBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull StaffMember item) {
            Context ctx = binding.getRoot().getContext();
            binding.tvStaffName.setText(TextUtils.isEmpty(item.getName()) ? "(Chưa có tên)" : item.getName());

            StringBuilder subtitle = new StringBuilder();
            if (!TextUtils.isEmpty(item.getContact())) {
                subtitle.append(item.getContact());
            }
            if (Constants.ROLE_HMC.equals(item.getRole())) {
                appendPart(subtitle, "Tòa " + nullSafe(item.getWing()) + " · Tầng " + nullSafe(item.getFloor()));
            } else if (Constants.ROLE_MAINTENANCE.equals(item.getRole())) {
                appendPart(subtitle, formatShift(item.getShift()));
                if (!TextUtils.isEmpty(item.getSpecialty())) {
                    appendPart(subtitle, item.getSpecialty());
                }
            } else if (!TextUtils.isEmpty(item.getDormitoryAssigned())) {
                appendPart(subtitle, item.getDormitoryAssigned());
            } else if (!TextUtils.isEmpty(item.getEmail())) {
                appendPart(subtitle, item.getEmail());
            }
            binding.tvStaffPrimaryInfo.setText(subtitle.length() > 0 ? subtitle.toString() : "—");

            binding.tvStaffId.setText(nullSafe(item.getId()));

            int roleColorRes = Constants.ROLE_HMC.equals(item.getRole())
                    ? R.color.badge_green_text
                    : R.color.primary_blue;
            int color = ContextCompat.getColor(ctx, roleColorRes);
            binding.viewStaffRoleDot.setBackgroundTintList(ColorStateList.valueOf(color));
            binding.tvStaffRole.setText(formatRole(item.getRole()));
            binding.tvStaffRole.setTextColor(color);
        }

        private void appendPart(@NonNull StringBuilder sb, @NonNull String value) {
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append(value);
        }

        private String nullSafe(String v) {
            return TextUtils.isEmpty(v) ? "—" : v;
        }
    }
}
