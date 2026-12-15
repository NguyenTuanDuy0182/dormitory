package com.app.dormitory.feature.ops.ui.adapter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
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

    static class StaffViewHolder extends RecyclerView.ViewHolder {

        private final OpsItemStaffBinding binding;

        StaffViewHolder(@NonNull OpsItemStaffBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull StaffMember item) {
            Context ctx = binding.getRoot().getContext();
            binding.tvStaffName.setText(TextUtils.isEmpty(item.getName()) ? "(Chưa có tên)" : item.getName());
            binding.tvStaffRole.setText(item.getRole());

            int bgColor = Constants.ROLE_HMC.equals(item.getRole())
                    ? R.color.badge_green_bg
                    : R.color.badge_blue_bg;
            int textColor = Constants.ROLE_HMC.equals(item.getRole())
                    ? R.color.badge_green_text
                    : R.color.primary_blue;
            binding.tvStaffRole.setTextColor(ContextCompat.getColor(ctx, textColor));
            ViewCompat.setBackgroundTintList(
                    binding.tvStaffRole,
                    ColorStateList.valueOf(ContextCompat.getColor(ctx, bgColor))
            );

            StringBuilder primary = new StringBuilder();
            if (!TextUtils.isEmpty(item.getContact())) {
                primary.append("SĐT: ").append(item.getContact());
            }
            if (!TextUtils.isEmpty(item.getEmail())) {
                if (primary.length() > 0) primary.append(" • ");
                primary.append(item.getEmail());
            }
            binding.tvStaffPrimaryInfo.setText(primary.toString());

            StringBuilder secondary = new StringBuilder();
            if (Constants.ROLE_HMC.equals(item.getRole())) {
                secondary.append("Cánh/Tòa: ").append(nullSafe(item.getWing()))
                        .append(" • Tầng: ").append(nullSafe(item.getFloor()));
            } else if (Constants.ROLE_MAINTENANCE.equals(item.getRole())) {
                secondary.append("Ca: ").append(nullSafe(item.getShift()));
                if (!TextUtils.isEmpty(item.getSpecialty())) {
                    secondary.append(" • Chuyên môn: ").append(item.getSpecialty());
                }
            } else if (!TextUtils.isEmpty(item.getDormitoryAssigned())) {
                secondary.append("Phụ trách: ").append(item.getDormitoryAssigned());
            }
            if (!TextUtils.isEmpty(item.getManagerId())) {
                if (secondary.length() > 0) secondary.append(" • ");
                secondary.append("QL: ").append(item.getManagerId());
            }

            if (secondary.length() > 0) {
                binding.tvStaffSecondaryInfo.setVisibility(View.VISIBLE);
                binding.tvStaffSecondaryInfo.setText(secondary.toString());
            } else {
                binding.tvStaffSecondaryInfo.setVisibility(View.GONE);
            }

            binding.tvStaffId.setText("ID: " + nullSafe(item.getId()));
        }

        private String nullSafe(String v) {
            return TextUtils.isEmpty(v) ? "-" : v;
        }
    }
}
