package com.app.dormitory.feature.booking.ui.adapter;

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
import com.app.dormitory.feature.booking.ui.BookingUiFormatter;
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

        private final BkgItemGuestRoomBinding binding;

        public GuestViewHolder(@NonNull BkgItemGuestRoomBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(@NonNull GuestRoomBooking item, @Nullable OnGuestBookingActionListener listener) {
            binding.tvGuestDate.setText(binding.getRoot().getContext().getString(R.string.bkg_tab_guest_rooms));

            String requester = BookingUiFormatter.formatPersonDisplay(
                    item.getRequesterName(), item.getRequesterId());
            binding.tvGuestRequester.setText(requester);

            StringBuilder roomMeta = new StringBuilder();
            roomMeta.append(!TextUtils.isEmpty(item.getBookingDate()) ? item.getBookingDate() : "—");
            if (!TextUtils.isEmpty(item.getAllocatedRoomId())) {
                roomMeta.append(" • Phòng: ").append(item.getAllocatedRoomId());
            } else if (!TextUtils.isEmpty(item.getRequestedRoomId())) {
                roomMeta.append(" • Đề xuất: ").append(item.getRequestedRoomId());
            } else {
                roomMeta.append(" • Chưa chỉ định phòng");
            }
            binding.tvGuestRoomMeta.setText(roomMeta.toString());
            binding.tvGuestDuration.setText(item.getDuration() + " ngày");

            String status = item.getApprovalStatus();
            BookingUiFormatter.applyGuestStatusBadge(binding.tvGuestStatus, status);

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
                    return Objects.equals(oldItem.getBookingDate(), newItem.getBookingDate())
                            && oldItem.getDuration() == newItem.getDuration()
                            && Objects.equals(oldItem.getApprovalStatus(), newItem.getApprovalStatus())
                            && Objects.equals(oldItem.getAllocatedRoomId(), newItem.getAllocatedRoomId());
                }
            };
}
