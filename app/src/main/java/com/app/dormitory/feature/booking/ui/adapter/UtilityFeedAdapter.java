package com.app.dormitory.feature.booking.ui.adapter;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.app.dormitory.databinding.BkgItemFacilityBinding;
import com.app.dormitory.databinding.BkgItemGuestRoomBinding;
import com.app.dormitory.model.FacilityAppointment;
import com.app.dormitory.model.GuestRoomBooking;

import java.util.Objects;

/**
 * Unified adapter rendering both shared-facility appointments and guest-room bookings inside Tiện ích.
 */
public class UtilityFeedAdapter extends ListAdapter<UtilityFeedAdapter.UtilityFeedItem, RecyclerView.ViewHolder> {

    private static final int VIEW_TYPE_FACILITY = 0;
    private static final int VIEW_TYPE_GUEST = 1;

    @Nullable
    private final FacilityAdapter.OnFacilityActionListener facilityListener;
    @Nullable
    private final GuestRoomAdapter.OnGuestBookingActionListener guestListener;

    public UtilityFeedAdapter(@Nullable FacilityAdapter.OnFacilityActionListener facilityListener,
                              @Nullable GuestRoomAdapter.OnGuestBookingActionListener guestListener) {
        super(DIFF_CALLBACK);
        this.facilityListener = facilityListener;
        this.guestListener = guestListener;
    }

    @Override
    public int getItemViewType(int position) {
        return getItem(position).isGuestBooking() ? VIEW_TYPE_GUEST : VIEW_TYPE_FACILITY;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == VIEW_TYPE_GUEST) {
            return new GuestRoomAdapter.GuestViewHolder(
                    BkgItemGuestRoomBinding.inflate(inflater, parent, false));
        }
        return new FacilityAdapter.FacilityViewHolder(
                BkgItemFacilityBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        UtilityFeedItem item = getItem(position);
        if (holder instanceof GuestRoomAdapter.GuestViewHolder && item.guestBooking != null) {
            ((GuestRoomAdapter.GuestViewHolder) holder).bind(item.guestBooking, guestListener);
        } else if (holder instanceof FacilityAdapter.FacilityViewHolder && item.facility != null) {
            ((FacilityAdapter.FacilityViewHolder) holder).bind(item.facility, false, facilityListener);
        }
    }

    public static final class UtilityFeedItem {
        @Nullable
        public final FacilityAppointment facility;
        @Nullable
        public final GuestRoomBooking guestBooking;

        private UtilityFeedItem(@Nullable FacilityAppointment facility,
                                @Nullable GuestRoomBooking guestBooking) {
            this.facility = facility;
            this.guestBooking = guestBooking;
        }

        @NonNull
        public static UtilityFeedItem forFacility(@NonNull FacilityAppointment facility) {
            return new UtilityFeedItem(facility, null);
        }

        @NonNull
        public static UtilityFeedItem forGuestBooking(@NonNull GuestRoomBooking booking) {
            return new UtilityFeedItem(null, booking);
        }

        public boolean isGuestBooking() {
            return guestBooking != null;
        }
    }

    private static final DiffUtil.ItemCallback<UtilityFeedItem> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<UtilityFeedItem>() {
                @Override
                public boolean areItemsTheSame(@NonNull UtilityFeedItem oldItem,
                                               @NonNull UtilityFeedItem newItem) {
                    if (oldItem.isGuestBooking() != newItem.isGuestBooking()) {
                        return false;
                    }
                    if (oldItem.guestBooking != null && newItem.guestBooking != null) {
                        return Objects.equals(oldItem.guestBooking.getBookingId(),
                                newItem.guestBooking.getBookingId());
                    }
                    if (oldItem.facility != null && newItem.facility != null) {
                        return Objects.equals(oldItem.facility.getAppointmentId(),
                                newItem.facility.getAppointmentId());
                    }
                    return false;
                }

                @Override
                public boolean areContentsTheSame(@NonNull UtilityFeedItem oldItem,
                                                  @NonNull UtilityFeedItem newItem) {
                    if (oldItem.guestBooking != null && newItem.guestBooking != null) {
                        GuestRoomBooking a = oldItem.guestBooking;
                        GuestRoomBooking b = newItem.guestBooking;
                        return Objects.equals(a.getBookingDate(), b.getBookingDate())
                                && a.getDuration() == b.getDuration()
                                && Objects.equals(a.getApprovalStatus(), b.getApprovalStatus())
                                && Objects.equals(a.getRequestedRoomId(), b.getRequestedRoomId())
                                && Objects.equals(a.getAllocatedRoomId(), b.getAllocatedRoomId());
                    }
                    if (oldItem.facility != null && newItem.facility != null) {
                        FacilityAppointment a = oldItem.facility;
                        FacilityAppointment b = newItem.facility;
                        return Objects.equals(a.getType(), b.getType())
                                && Objects.equals(a.getDate(), b.getDate())
                                && Objects.equals(a.getTime(), b.getTime())
                                && a.getDuration() == b.getDuration()
                                && Objects.equals(a.getResourceLabel(), b.getResourceLabel())
                                && Objects.equals(a.getStatus(), b.getStatus())
                                && Objects.equals(a.getReviewReason(), b.getReviewReason());
                    }
                    return false;
                }
            };
}

