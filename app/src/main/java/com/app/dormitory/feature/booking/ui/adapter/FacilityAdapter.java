package com.app.dormitory.feature.booking.ui.adapter;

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
import com.app.dormitory.databinding.BkgItemFacilityBinding;
import com.app.dormitory.model.FacilityAppointment;

import java.util.Objects;

public class FacilityAdapter extends ListAdapter<FacilityAppointment, FacilityAdapter.FacilityViewHolder> {

    public interface OnFacilityActionListener {
        void onCancel(@NonNull FacilityAppointment appointment);

        void onApprove(@NonNull FacilityAppointment appointment);

        void onReject(@NonNull FacilityAppointment appointment);
    }

    private final boolean approvalMode;
    @Nullable
    private final OnFacilityActionListener listener;

    public FacilityAdapter(boolean approvalMode, @Nullable OnFacilityActionListener listener) {
        super(DIFF_CALLBACK);
        this.approvalMode = approvalMode;
        this.listener = listener;
    }

    @NonNull
    @Override
    public FacilityViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        BkgItemFacilityBinding binding = BkgItemFacilityBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new FacilityViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull FacilityViewHolder holder, int position) {
        holder.bind(getItem(position), approvalMode, listener);
    }

    static class FacilityViewHolder extends RecyclerView.ViewHolder {

        private final BkgItemFacilityBinding binding;

        FacilityViewHolder(@NonNull BkgItemFacilityBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull FacilityAppointment item, boolean approvalMode,
                  @Nullable OnFacilityActionListener listener) {
            Context ctx = binding.getRoot().getContext();
            binding.tvFacilityType.setText(formatType(ctx, item.getType()));
            binding.tvFacilitySchedule.setText(
                    item.getDate() + " • " + item.getTime() + " (" + item.getDuration() + " phút)");

            String student = !TextUtils.isEmpty(item.getStudentName())
                    ? item.getStudentName() + " (" + item.getStudentId() + ")"
                    : item.getStudentId();
            String reason = !TextUtils.isEmpty(item.getReviewReason())
                    ? "\nLý do: " + item.getReviewReason() : "";
            binding.tvFacilityMeta.setText((student != null ? student : "—") + reason);

            String status = item.getStatus();
            int bgColor;
            int textColor;
            int labelRes;
            if (Constants.STATUS_APPROVED.equals(status)) {
                bgColor = R.color.status_approved_bg;
                textColor = R.color.status_approved_text;
                labelRes = R.string.bkg_status_approved;
            } else if (Constants.STATUS_REJECTED.equals(status)) {
                bgColor = R.color.status_rejected_bg;
                textColor = R.color.status_rejected_text;
                labelRes = R.string.bkg_status_rejected;
            } else {
                bgColor = R.color.status_pending_bg;
                textColor = R.color.status_pending_text;
                labelRes = R.string.bkg_status_pending;
            }

            binding.tvFacilityStatus.setText(labelRes);
            binding.tvFacilityStatus.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(ctx, bgColor)));
            binding.tvFacilityStatus.setTextColor(ContextCompat.getColor(ctx, textColor));

            SessionManager session = SessionManager.getInstance();
            boolean isPending = Constants.STATUS_PENDING.equals(status);
            boolean isOwner = !TextUtils.isEmpty(item.getStudentId())
                    && (item.getStudentId().equals(session.getProfileId())
                    || item.getStudentId().equals(session.getUid()));

            boolean showCancel = !approvalMode && isPending
                    && (isOwner || Constants.ROLE_ADMIN.equals(session.getRole()));
            boolean showReview = approvalMode && isPending
                    && (Constants.ROLE_SUPERVISOR.equals(session.getRole())
                    || Constants.ROLE_ADMIN.equals(session.getRole()));

            binding.btnCancelFacility.setVisibility(showCancel ? View.VISIBLE : View.GONE);
            binding.btnApproveFacility.setVisibility(showReview ? View.VISIBLE : View.GONE);
            binding.btnRejectFacility.setVisibility(showReview ? View.VISIBLE : View.GONE);
            binding.layoutFacilityActions.setVisibility(
                    (showCancel || showReview) ? View.VISIBLE : View.GONE);

            binding.btnCancelFacility.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onCancel(item);
                }
            });
            binding.btnApproveFacility.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onApprove(item);
                }
            });
            binding.btnRejectFacility.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onReject(item);
                }
            });
        }

        @NonNull
        private String formatType(@NonNull Context ctx, @Nullable String type) {
            if (Constants.FACILITY_GYM.equals(type)) {
                return ctx.getString(R.string.bkg_type_gym);
            }
            if (Constants.FACILITY_LAUNDRY.equals(type)) {
                return ctx.getString(R.string.bkg_type_laundry);
            }
            if (Constants.FACILITY_STUDY_HALL.equals(type)) {
                return ctx.getString(R.string.bkg_type_study_hall);
            }
            if (Constants.FACILITY_SPORTS.equals(type)) {
                return ctx.getString(R.string.bkg_type_sports);
            }
            return type != null ? type : "—";
        }
    }

    private static final DiffUtil.ItemCallback<FacilityAppointment> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<FacilityAppointment>() {
                @Override
                public boolean areItemsTheSame(@NonNull FacilityAppointment oldItem,
                                               @NonNull FacilityAppointment newItem) {
                    return Objects.equals(oldItem.getAppointmentId(), newItem.getAppointmentId());
                }

                @Override
                public boolean areContentsTheSame(@NonNull FacilityAppointment oldItem,
                                                  @NonNull FacilityAppointment newItem) {
                    return Objects.equals(oldItem.getType(), newItem.getType())
                            && Objects.equals(oldItem.getDate(), newItem.getDate())
                            && Objects.equals(oldItem.getTime(), newItem.getTime())
                            && oldItem.getDuration() == newItem.getDuration()
                            && Objects.equals(oldItem.getStatus(), newItem.getStatus())
                            && Objects.equals(oldItem.getReviewReason(), newItem.getReviewReason());
                }
            };
}
