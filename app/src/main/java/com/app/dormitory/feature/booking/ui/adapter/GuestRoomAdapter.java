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
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.BkgItemGuestRoomBinding;
import com.app.dormitory.feature.booking.ui.BookingUiHelper;
import com.app.dormitory.model.GuestRoomBooking;

import java.util.Objects;

public class GuestRoomAdapter extends ListAdapter<GuestRoomBooking, GuestRoomAdapter.GuestViewHolder> {

    public interface OnGuestBookingActionListener {
        void onItemClick(@NonNull GuestRoomBooking booking);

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

    public static class GuestViewHolder extends RecyclerView.ViewHolder {
        public static class GuestViewHolder extends RecyclerView.ViewHolder {

            private final BkgItemGuestRoomBinding binding;

        public GuestViewHolder(@NonNull BkgItemGuestRoomBinding binding) {

            public GuestViewHolder(@NonNull BkgItemGuestRoomBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }

            public void bind(@NonNull GuestRoomBooking item, @Nullable OnGuestBookingActionListener listener) {
                Context ctx = binding.getRoot().getContext();
                String dash = ctx.getString(R.string.bkg_placeholder_dash);

                binding.tvGuestDate.setText(ctx.getString(
                        R.string.bkg_fmt_guest_date,
                        !TextUtils.isEmpty(item.getBookingDate()) ? item.getBookingDate() : dash,
                        item.getDuration()));

                String requesterId = !TextUtils.isEmpty(item.getRequesterId()) ? item.getRequesterId() : dash;
                String requesterDisplay = !TextUtils.isEmpty(item.getRequesterName())
                        ? ctx.getString(R.string.bkg_fmt_student_meta, item.getRequesterName(), requesterId)
                        : requesterId;
                binding.tvGuestRequester.setText(
                        ctx.getString(R.string.bkg_fmt_guest_requester, requesterDisplay));

                if (!TextUtils.isEmpty(item.getAllocatedRoomId())) {
                    binding.tvGuestRoomMeta.setText(
                            ctx.getString(R.string.bkg_fmt_allocated_room, item.getAllocatedRoomId()));
                } else if (!TextUtils.isEmpty(item.getRequestedRoomId())) {
                    binding.tvGuestRoomMeta.setText(
                            ctx.getString(R.string.bkg_fmt_requested_room, item.getRequestedRoomId()));
                } else {
                    binding.tvGuestRoomMeta.setText(R.string.bkg_guest_room_unspecified);
                }

                String status = item.getApprovalStatus();
                BookingUiHelper.bindGuestStatusBadge(binding.tvGuestStatus, status);

                String role = SessionManager.getInstance().getRole();
                boolean isWardenOrAdmin = Constants.ROLE_WARDEN.equals(role) || Constants.ROLE_ADMIN.equals(role);
                boolean showReview = isWardenOrAdmin && Constants.STATUS_PENDING.equals(status);
                boolean showAllocate = isWardenOrAdmin && Constants.STATUS_APPROVED.equals(status);

                binding.btnReviewGuest.setVisibility(showReview ? View.VISIBLE : View.GONE);
                binding.btnAllocateGuest.setVisibility(showAllocate ? View.VISIBLE : View.GONE);
                binding.layoutGuestActions.setVisibility((showReview || showAllocate) ? View.VISIBLE : View.GONE);

                binding.getRoot().setOnClickListener(v -> {
                    if (listener != null) {
                        listener.onItemClick(item);
                    }
                });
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
                    return oldItem.equals(newItem);
                }
            };
}
