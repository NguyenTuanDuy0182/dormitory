package com.app.dormitory.feature.residence.ui.adapter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.databinding.ResItemRoomBinding;
import com.app.dormitory.model.Room;

import java.util.Objects;

public class RoomAdapter extends ListAdapter<Room, RoomAdapter.RoomViewHolder> {

    public interface OnRoomClickListener {
        void onRoomClick(@NonNull Room room);
    }

    @Nullable
    private final OnRoomClickListener listener;

    public RoomAdapter(@Nullable OnRoomClickListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    @NonNull
    @Override
    public RoomViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ResItemRoomBinding binding = ResItemRoomBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new RoomViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull RoomViewHolder holder, int position) {
        holder.bind(getItem(position), listener);
    }

    static class RoomViewHolder extends RecyclerView.ViewHolder {

        private final ResItemRoomBinding binding;

        RoomViewHolder(@NonNull ResItemRoomBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Room room, @Nullable OnRoomClickListener listener) {
            Context ctx = binding.getRoot().getContext();
            binding.tvRoomId.setText("Phòng " + room.getRoomId());
            binding.tvRoomMeta.setText("Dãy " + room.getWing() + " • " + Room.formatType(room.getType()));
            binding.tvRoomCapacity.setText(room.getCurrentCount() + "/" + room.getCapacity() + " giường");

            String status = room.getOccupancyStatus();
            int bgColor;
            int textColor;
            int labelRes;
            if (Constants.ROOM_STATUS_VACANT.equals(status)) {
                bgColor = R.color.status_paid_bg;
                textColor = R.color.status_paid_text;
                labelRes = R.string.res_status_vacant;
            } else if (Constants.ROOM_STATUS_PARTIAL.equals(status)) {
                bgColor = R.color.status_pending_bg;
                textColor = R.color.status_pending_text;
                labelRes = R.string.res_status_partial;
            } else if (Constants.ROOM_STATUS_FULL.equals(status)) {
                bgColor = R.color.status_unpaid_bg;
                textColor = R.color.status_unpaid_text;
                labelRes = R.string.res_status_full;
            } else {
                bgColor = R.color.status_closed_bg;
                textColor = R.color.status_closed_text;
                labelRes = R.string.res_status_maintenance;
            }

            binding.tvRoomStatus.setText(labelRes);
            binding.tvRoomStatus.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(ctx, bgColor)));
            binding.tvRoomStatus.setTextColor(ContextCompat.getColor(ctx, textColor));

            binding.getRoot().setOnClickListener(v -> {
                if (listener != null) {
                    listener.onRoomClick(room);
                }
            });
        }
    }

    private static final DiffUtil.ItemCallback<Room> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<Room>() {
                @Override
                public boolean areItemsTheSame(@NonNull Room oldItem, @NonNull Room newItem) {
                    return Objects.equals(oldItem.getRoomId(), newItem.getRoomId());
                }

                @Override
                public boolean areContentsTheSame(@NonNull Room oldItem, @NonNull Room newItem) {
                    return Objects.equals(oldItem.getWing(), newItem.getWing())
                            && Objects.equals(oldItem.getType(), newItem.getType())
                            && oldItem.getCapacity() == newItem.getCapacity()
                            && oldItem.getCurrentCount() == newItem.getCurrentCount()
                            && Objects.equals(oldItem.getOccupancyStatus(), newItem.getOccupancyStatus());
                }
            };
}
