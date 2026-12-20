package com.app.dormitory.feature.residence.ui.adapter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.ResItemVehicleBinding;
import com.app.dormitory.model.Vehicle;

import java.util.Objects;

public class VehicleAdapter extends ListAdapter<Vehicle, VehicleAdapter.VehicleViewHolder> {

    public interface OnVehicleActionListener {
        void onItemClick(@NonNull Vehicle vehicle);

        void onApprove(@NonNull Vehicle vehicle);

        void onReject(@NonNull Vehicle vehicle);

        void onDelete(@NonNull Vehicle vehicle);
    }

    private final boolean showOwnerName;
    @Nullable
    private final OnVehicleActionListener listener;

    public VehicleAdapter(boolean showOwnerName, @Nullable OnVehicleActionListener listener) {
        super(DIFF_CALLBACK);
        this.showOwnerName = showOwnerName;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VehicleViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ResItemVehicleBinding binding = ResItemVehicleBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new VehicleViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull VehicleViewHolder holder, int position) {
        holder.bind(getItem(position), showOwnerName, listener);
    }

    @NonNull
    public static String formatStatus(@NonNull Context ctx, @Nullable String status) {
        if (Constants.STATUS_APPROVED.equals(status)) {
            return ctx.getString(R.string.status_approved);
        }
        if (Constants.STATUS_REJECTED.equals(status)) {
            return ctx.getString(R.string.status_rejected);
        }
        return ctx.getString(R.string.status_pending);
    }

    static class VehicleViewHolder extends RecyclerView.ViewHolder {

        private final ResItemVehicleBinding binding;

        VehicleViewHolder(@NonNull ResItemVehicleBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Vehicle item, boolean showOwnerName,
                  @Nullable OnVehicleActionListener listener) {
            Context ctx = binding.getRoot().getContext();
            binding.tvVehiclePlate.setText(!TextUtils.isEmpty(item.getRegistrationNo())
                    ? item.getRegistrationNo() : "—");

            StringBuilder meta = new StringBuilder();
            if (showOwnerName && !TextUtils.isEmpty(item.getStudentName())) {
                meta.append(item.getStudentName().trim());
            }
            if (!TextUtils.isEmpty(item.getLicense())) {
                if (meta.length() > 0) {
                    meta.append(" · ");
                }
                meta.append("GPLX: ").append(item.getLicense().trim());
            }
            if (!TextUtils.isEmpty(item.getInsurance()) && !showOwnerName) {
                if (meta.length() > 0) {
                    meta.append(" · ");
                }
                meta.append("BH: ").append(item.getInsurance().trim());
            }
            binding.tvVehicleMeta.setText(meta.length() > 0 ? meta.toString() : "—");
            binding.tvVehicleDate.setText(!TextUtils.isEmpty(item.getRegistrationDate())
                    ? item.getRegistrationDate() : "—");

            String status = item.getStatus();
            int colorRes;
            if (Constants.STATUS_APPROVED.equals(status)) {
                colorRes = R.color.status_approved_text;
            } else if (Constants.STATUS_REJECTED.equals(status)) {
                colorRes = R.color.status_rejected_text;
            } else {
                colorRes = R.color.status_pending_text;
            }
            int color = ContextCompat.getColor(ctx, colorRes);
            binding.viewVehicleStatusDot.setBackgroundTintList(ColorStateList.valueOf(color));
            binding.tvVehicleStatus.setText(formatStatus(ctx, status));
            binding.tvVehicleStatus.setTextColor(color);

            String role = SessionManager.getInstance().getRole();
            boolean isReviewer = Constants.ROLE_ADMIN.equals(role) || Constants.ROLE_WARDEN.equals(role);
            boolean isPending = Constants.STATUS_PENDING.equals(status);
            boolean isStudent = Constants.ROLE_STUDENT.equals(role);

            boolean showReview = isReviewer && isPending;
            boolean showDelete = isStudent && !Constants.STATUS_APPROVED.equals(status);

            binding.btnApproveVehicle.setVisibility(showReview ? View.VISIBLE : View.GONE);
            binding.btnRejectVehicle.setVisibility(showReview ? View.VISIBLE : View.GONE);
            binding.btnDeleteVehicle.setVisibility(showDelete ? View.VISIBLE : View.GONE);
            binding.layoutVehicleActions.setVisibility(
                    (showReview || showDelete) ? View.VISIBLE : View.GONE);

            binding.getRoot().setOnClickListener(v -> {
                if (listener != null) {
                    listener.onItemClick(item);
                }
            });
            binding.btnApproveVehicle.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onApprove(item);
                }
            });
            binding.btnRejectVehicle.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onReject(item);
                }
            });
            binding.btnDeleteVehicle.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onDelete(item);
                }
            });
        }
    }

    private static final DiffUtil.ItemCallback<Vehicle> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<Vehicle>() {
                @Override
                public boolean areItemsTheSame(@NonNull Vehicle oldItem, @NonNull Vehicle newItem) {
                    return Objects.equals(oldItem.getVehicleId(), newItem.getVehicleId());
                }

                @Override
                public boolean areContentsTheSame(@NonNull Vehicle oldItem, @NonNull Vehicle newItem) {
                    return Objects.equals(oldItem.getRegistrationNo(), newItem.getRegistrationNo())
                            && Objects.equals(oldItem.getLicense(), newItem.getLicense())
                            && Objects.equals(oldItem.getInsurance(), newItem.getInsurance())
                            && Objects.equals(oldItem.getPuc(), newItem.getPuc())
                            && Objects.equals(oldItem.getRegistrationDate(), newItem.getRegistrationDate())
                            && Objects.equals(oldItem.getStatus(), newItem.getStatus())
                            && Objects.equals(oldItem.getReviewNote(), newItem.getReviewNote());
                }
            };
}
