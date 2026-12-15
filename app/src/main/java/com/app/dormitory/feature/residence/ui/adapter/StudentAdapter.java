package com.app.dormitory.feature.residence.ui.adapter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.app.dormitory.R;
import com.app.dormitory.databinding.ResItemStudentBinding;
import com.app.dormitory.model.Student;

import java.util.Objects;

public class StudentAdapter extends ListAdapter<Student, StudentAdapter.StudentViewHolder> {

    public interface OnStudentClickListener {
        void onStudentClick(@NonNull Student student);
    }

    private final OnStudentClickListener listener;

    public StudentAdapter(@NonNull OnStudentClickListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    @NonNull
    @Override
    public StudentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ResItemStudentBinding binding = ResItemStudentBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new StudentViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull StudentViewHolder holder, int position) {
        holder.bind(getItem(position), listener);
    }

    static class StudentViewHolder extends RecyclerView.ViewHolder {

        private final ResItemStudentBinding binding;

        StudentViewHolder(@NonNull ResItemStudentBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull Student item, @NonNull OnStudentClickListener listener) {
            Context ctx = binding.getRoot().getContext();
            binding.tvStudentName.setText(!TextUtils.isEmpty(item.getName()) ? item.getName() : "—");

            String room = item.getRoomId();
            if (!TextUtils.isEmpty(room)) {
                binding.tvStudentRoomBadge.setText("Phòng " + room);
                binding.tvStudentRoomBadge.setBackgroundTintList(
                        ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.status_paid_bg)));
                binding.tvStudentRoomBadge.setTextColor(ContextCompat.getColor(ctx, R.color.status_paid_text));
            } else {
                binding.tvStudentRoomBadge.setText(R.string.res_no_room_assigned);
                binding.tvStudentRoomBadge.setBackgroundTintList(
                        ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.status_closed_bg)));
                binding.tvStudentRoomBadge.setTextColor(ContextCompat.getColor(ctx, R.color.status_closed_text));
            }

            String id = !TextUtils.isEmpty(item.getStudentId()) ? item.getStudentId() : item.getEffectiveId();
            String program = !TextUtils.isEmpty(item.getProgram()) ? item.getProgram() : "Chưa rõ ngành";
            binding.tvStudentMeta.setText(id + " • " + program + " • " + item.getCohortDisplay());

            String contact = !TextUtils.isEmpty(item.getContact()) ? item.getContact() : "Chưa có SĐT";
            String gender = !TextUtils.isEmpty(item.getGender()) ? item.getGender() : "";
            binding.tvStudentContact.setText(gender.isEmpty() ? contact : gender + " • " + contact);

            binding.getRoot().setOnClickListener(v -> listener.onStudentClick(item));
        }
    }

    private static final DiffUtil.ItemCallback<Student> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<Student>() {
                @Override
                public boolean areItemsTheSame(@NonNull Student oldItem, @NonNull Student newItem) {
                    return Objects.equals(oldItem.getEffectiveId(), newItem.getEffectiveId());
                }

                @Override
                public boolean areContentsTheSame(@NonNull Student oldItem, @NonNull Student newItem) {
                    return Objects.equals(oldItem.getStudentId(), newItem.getStudentId())
                            && Objects.equals(oldItem.getName(), newItem.getName())
                            && Objects.equals(oldItem.getProgram(), newItem.getProgram())
                            && oldItem.getYear() == newItem.getYear()
                            && Objects.equals(oldItem.getAcademicYear(), newItem.getAcademicYear())
                            && Objects.equals(oldItem.getRoomId(), newItem.getRoomId())
                            && Objects.equals(oldItem.getContact(), newItem.getContact());
                }
            };
}
