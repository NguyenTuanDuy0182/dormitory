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

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.databinding.BkgItemFacilityBinding;
import com.app.dormitory.feature.booking.ui.BookingUiHelper;
import com.app.dormitory.model.FacilityAppointment;

import java.util.Objects;

public class FacilityAppointmentAdapter
        extends ListAdapter<FacilityAppointment, FacilityAppointmentAdapter.FacilityViewHolder> {

    public interface OnFacilityActionListener {
        void onApproveClick(@NonNull FacilityAppointment appointment);

        void onRejectClick(@NonNull FacilityAppointment appointment);

        void onCancelClick(@NonNull FacilityAppointment appointment);
    }

    private static final DiffUtil.ItemCallback<FacilityAppointment> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<FacilityAppointment>() {
                @Override
                public boolean areItemsTheSame(
                        @NonNull FacilityAppointment oldItem,
                        @NonNull FacilityAppointment newItem
                ) {
                    return Objects.equals(oldItem.getAppointmentId(), newItem.getAppointmentId());
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull FacilityAppointment oldItem,
                        @NonNull FacilityAppointment newItem
                ) {
                    return oldItem.equals(newItem);
                }
            };

    @NonNull
    private final String currentRole;
    @Nullable
    private final String currentProfileId;
    @NonNull
    private final OnFacilityActionListener actionListener;

    public FacilityAppointmentAdapter(
            @NonNull String currentRole,
            @Nullable String currentProfileId,
            @NonNull OnFacilityActionListener actionListener
    ) {
        super(DIFF_CALLBACK);
        this.currentRole = currentRole;
        this.currentProfileId = currentProfileId;
        this.actionListener = actionListener;
    }

    @NonNull
    @Override
    public FacilityViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        BkgItemFacilityBinding binding = BkgItemFacilityBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new FacilityViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull FacilityViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    public final class FacilityViewHolder extends RecyclerView.ViewHolder {

        private final BkgItemFacilityBinding binding;

        FacilityViewHolder(@NonNull BkgItemFacilityBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull FacilityAppointment item) {
            Context context = binding.getRoot().getContext();

            binding.tvFacilityType.setText(BookingUiHelper.getFacilityTypeLabel(context, item.getType()));
            BookingUiHelper.bindStatusBadge(binding.tvFacilityStatus, item.getStatus());

            String date = item.getDate() != null ? item.getDate() : "";
            String time = item.getTime() != null ? item.getTime() : "";
            binding.tvFacilitySchedule.setText(
                    context.getString(R.string.bkg_label_date_time, date, time, item.getDuration())
            );

            String studentId = item.getStudentId() != null ? item.getStudentId() : "";
            String studentName = item.getStudentName();
            if (!TextUtils.isEmpty(studentName)) {
                binding.tvFacilityStudent.setText(
                        context.getString(R.string.bkg_label_student_info, studentName, studentId)
                );
            } else {
                binding.tvFacilityStudent.setText(studentId);
            }

            if (!TextUtils.isEmpty(item.getReviewReason())) {
                binding.tvFacilityReason.setVisibility(View.VISIBLE);
                binding.tvFacilityReason.setText(
                        context.getString(R.string.bkg_label_review_reason, item.getReviewReason())
                );
            } else {
                binding.tvFacilityReason.setVisibility(View.GONE);
            }

            boolean isPending = Constants.STATUS_PENDING.equals(item.getStatus());
            boolean isAdmin = Constants.ROLE_ADMIN.equals(currentRole);
            boolean isSupervisor = Constants.ROLE_SUPERVISOR.equals(currentRole);
            boolean isStudent = Constants.ROLE_STUDENT.equals(currentRole);
            boolean isOwner = currentProfileId != null && currentProfileId.equals(item.getStudentId());

            boolean showReviewButtons = isPending && (isSupervisor || isAdmin);
            boolean showCancelButton = (isStudent && isOwner && isPending) || isAdmin;

            binding.btnApproveFacility.setVisibility(showReviewButtons ? View.VISIBLE : View.GONE);
            binding.btnRejectFacility.setVisibility(showReviewButtons ? View.VISIBLE : View.GONE);
            binding.btnCancelFacility.setVisibility(showCancelButton ? View.VISIBLE : View.GONE);
            binding.layoutFacilityActions.setVisibility(
                    (showReviewButtons || showCancelButton) ? View.VISIBLE : View.GONE
            );

            binding.btnApproveFacility.setOnClickListener(v -> actionListener.onApproveClick(item));
            binding.btnRejectFacility.setOnClickListener(v -> actionListener.onRejectClick(item));
            binding.btnCancelFacility.setOnClickListener(v -> actionListener.onCancelClick(item));
        }
    }
}
