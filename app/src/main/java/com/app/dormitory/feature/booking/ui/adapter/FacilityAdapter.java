package com.app.dormitory.feature.booking.ui.adapter;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.app.dormitory.core.Constants;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.BkgItemFacilityBinding;
import com.app.dormitory.feature.booking.ui.BookingUiHelper;
import com.app.dormitory.model.FacilityAppointment;

import java.util.Objects;

public class FacilityAdapter extends ListAdapter<FacilityAppointment, FacilityAdapter.FacilityViewHolder> {

    public interface OnFacilityActionListener {
        void onItemClick(@NonNull FacilityAppointment appointment);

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

    public static class FacilityViewHolder extends RecyclerView.ViewHolder {
        public static class FacilityViewHolder extends RecyclerView.ViewHolder {

            private final BkgItemFacilityBinding binding;

        public FacilityViewHolder(@NonNull BkgItemFacilityBinding binding) {

            public FacilityViewHolder(@NonNull BkgItemFacilityBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }

        public void bind(@NonNull FacilityAppointment item, boolean approvalMode,
                         @Nullable OnFacilityActionListener listener) {

            public void bind(@NonNull FacilityAppointment item, boolean approvalMode,
                    @Nullable OnFacilityActionListener listener) {
                Context ctx = binding.getRoot().getContext();
                String dash = ctx.getString(R.string.bkg_placeholder_dash);

                binding.tvFacilityType.setText(BookingUiHelper.getFacilityTypeLabel(ctx, item.getType()));
                binding.tvFacilitySchedule.setText(ctx.getString(
                        R.string.bkg_fmt_facility_schedule,
                        !TextUtils.isEmpty(item.getDate()) ? item.getDate() : dash,
                        !TextUtils.isEmpty(item.getTime()) ? item.getTime() : dash,
                        item.getDuration()));

                String studentId = !TextUtils.isEmpty(item.getStudentId()) ? item.getStudentId() : dash;
                String studentMeta = !TextUtils.isEmpty(item.getStudentName())
                        ? ctx.getString(R.string.bkg_fmt_student_meta, item.getStudentName(), studentId)
                        : studentId;
                binding.tvFacilityMeta.setText(studentMeta);

                if (!TextUtils.isEmpty(item.getReviewReason())) {
                    binding.tvFacilityReason.setVisibility(View.VISIBLE);
                    binding.tvFacilityReason.setText(
                            ctx.getString(R.string.bkg_fmt_review_reason, item.getReviewReason()));
                } else {
                    binding.tvFacilityReason.setVisibility(View.GONE);
                }

                String status = item.getStatus();
                BookingUiHelper.bindFacilityStatusBadge(binding.tvFacilityStatus, status);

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

                binding.getRoot().setOnClickListener(v -> {
                    if (listener != null) {
                        listener.onItemClick(item);
                    }
                });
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
                    return oldItem.equals(newItem);
                }
            };
}
