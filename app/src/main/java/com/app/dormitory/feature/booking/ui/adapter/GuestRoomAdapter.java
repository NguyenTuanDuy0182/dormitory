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
import com.app.dormitory.databinding.BkgItemGuestRoomBinding;
import com.app.dormitory.model.GuestRoomBooking;

import java.util.Objects;

public class GuestRoomAdapter extends ListAdapter<GuestRoomBooking, GuestRoomAdapter.GuestViewHolder> {

    public interface OnGuestBookingActionListener {
        void onReview(@NonNull GuestRoomBooking booking);

        void onAllocate(@NonNull GuestRoomBooking booking);
    }

    @Nullable
    private final OnGuestBookingActionListener listener;

    public GuestRoomAdapter(@Nullable OnGuestBookingActionListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    @NonNull
    @Override
    public GuestViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        BkgItemGuestRoomBinding binding = BkgItemGuestRoomBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new GuestViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull GuestViewHolder holder, int position) {
        holder.bind(getItem(position), listener);
    }

    static class GuestViewHolder extends RecyclerView.ViewHolder {

        private final BkgItemGuestRoomBinding binding;

        GuestViewHolder(@NonNull BkgItemGuestRoomBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull GuestRoomBooking item, @Nullable OnGuestBookingActionListener listener) {
            Context ctx = binding.getRoot().getContext();
            binding.tvGuestDate.setText(
                    "Nhận phòng: " + item.getBookingDate() + " (" + item.getDuration() + " ngày)");

            String requester = !TextUtils.isEmpty(item.getRequesterName())
                    ? item.getRequesterName() + " (" + item.getRequesterId() + ")"
                    : item.getRequesterId();
            binding.tvGuestRequester.setText("Người đặt: " + (requester != null ? requester : "—"));

            StringBuilder roomMeta = new StringBuilder();
            if (!TextUtils.isEmpty(item.getAllocatedRoomId())) {
                roomMeta.append("Đã cấp phòng: ").append(item.getAllocatedRoomId());
            } else if (!TextUtils.isEmpty(item.getRequestedRoomId())) {
                roomMeta.append("Phòng đề xuất: ").append(item.getRequestedRoomId());
            } else {
                roomMeta.append("Chưa chỉ định phòng khách");
            }
            binding.tvGuestRoomMeta.setText(roomMeta.toString());

            String status = item.getApprovalStatus();
            int bgColor;
            int textColor;
            int labelRes;
            if (Constants.STATUS_ALLOCATED.equals(status)) {
                bgColor = R.color.status_paid_bg;
                textColor = R.color.status_paid_text;
                labelRes = R.string.bkg_status_allocated;
            } else if (Constants.STATUS_APPROVED.equals(status)) {
                bgColor = R.color.status_info_bg;
                textColor = R.color.status_info_text;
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

            binding.tvGuestStatus.setText(labelRes);
            binding.tvGuestStatus.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(ctx, bgColor)));
            binding.tvGuestStatus.setTextColor(ContextCompat.getColor(ctx, textColor));

            String role = SessionManager.getInstance().getRole();
            boolean isWardenOrAdmin = Constants.ROLE_WARDEN.equals(role) || Constants.ROLE_ADMIN.equals(role);
            boolean showReview = isWardenOrAdmin && Constants.STATUS_PENDING.equals(status);
            boolean showAllocate = isWardenOrAdmin && Constants.STATUS_APPROVED.equals(status);

            binding.btnReviewGuest.setVisibility(showReview ? View.VISIBLE : View.GONE);
            binding.btnAllocateGuest.setVisibility(showAllocate ? View.VISIBLE : View.GONE);
            binding.layoutGuestActions.setVisibility((showReview || showAllocate) ? View.VISIBLE : View.GONE);

            binding.btnReviewGuest.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onReview(item);
                }
            });
            binding.btnAllocateGuest.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onAllocate(item);
                }
            });
        }
    }

    private static final DiffUtil.ItemCallback<GuestRoomBooking> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<GuestRoomBooking>() {
                @Override
                public boolean areItemsTheSame(@NonNull GuestRoomBooking oldItem,
                                               @NonNull GuestRoomBooking newItem) {
                    return Objects.equals(oldItem.getBookingId(), newItem.getBookingId());
                }

                @Override
                public boolean areContentsTheSame(@NonNull GuestRoomBooking oldItem,
                                                  @NonNull GuestRoomBooking newItem) {
                    return Objects.equals(oldItem.getBookingDate(), newItem.getBookingDate())
                            && oldItem.getDuration() == newItem.getDuration()
                            && Objects.equals(oldItem.getApprovalStatus(), newItem.getApprovalStatus())
                            && Objects.equals(oldItem.getAllocatedRoomId(), newItem.getAllocatedRoomId());
                }
            };
}
