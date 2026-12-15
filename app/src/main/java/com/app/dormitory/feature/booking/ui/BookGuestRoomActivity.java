package com.app.dormitory.feature.booking.ui;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.databinding.BkgActivityBookGuestRoomBinding;
import com.app.dormitory.feature.booking.viewmodel.BookingViewModel;
import com.app.dormitory.model.GuestRoomBooking;
import com.app.dormitory.model.Room;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class BookGuestRoomActivity extends AppCompatActivity {

    private BkgActivityBookGuestRoomBinding binding;
    private BookingViewModel viewModel;
    private LocalDate selectedDate = LocalDate.now();
    private final List<String> roomIds = new ArrayList<>();
    @Nullable
    private String selectedRequestedRoomId = null;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = BkgActivityBookGuestRoomBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootBookGuest, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        viewModel = new ViewModelProvider(this).get(BookingViewModel.class);
        binding.btnBackBookGuest.setOnClickListener(v -> finish());

        binding.etGuestBookingDate.setText(selectedDate.toString());
        binding.etGuestBookingDate.setOnClickListener(v -> openDatePicker());
        binding.actvRequestedGuestRoom.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < roomIds.size()) {
                selectedRequestedRoomId = roomIds.get(position);
            }
        });
        binding.btnSubmitGuest.setOnClickListener(v -> submit());

        observeViewModel();
        viewModel.loadVacantGuestRooms();
    }

    private void openDatePicker() {
        DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            selectedDate = LocalDate.of(year, month + 1, dayOfMonth);
            binding.etGuestBookingDate.setText(
                    String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, dayOfMonth));
        }, selectedDate.getYear(), selectedDate.getMonthValue() - 1, selectedDate.getDayOfMonth());
        dialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000L);
        dialog.show();
    }

    private void observeViewModel() {
        viewModel.getVacantGuestRoomsState().observe(this, resource -> {
            if (resource != null && resource.getStatus() == Resource.Status.SUCCESS
                    && resource.getData() != null) {
                roomIds.clear();
                List<String> labels = new ArrayList<>();
                roomIds.add(null);
                labels.add("Không chỉ định (Warden sắp xếp)");
                for (Room room : resource.getData()) {
                    roomIds.add(room.getRoomId());
                    labels.add(room.getRoomId() + " (Dãy " + room.getWing() + ")");
                }
                ArrayAdapter<String> adapter = new ArrayAdapter<>(
                        this, android.R.layout.simple_dropdown_item_1line, labels);
                binding.actvRequestedGuestRoom.setAdapter(adapter);
            }
        });

        viewModel.getBookGuestRoomEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setLoading(false);
                viewModel.consumeBookGuestRoomEvent();
                Toast.makeText(this, "Đã gửi đơn đặt phòng khách", Toast.LENGTH_SHORT).show();
                finish();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setLoading(false);
                viewModel.consumeBookGuestRoomEvent();
                Toast.makeText(this, mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void submit() {
        String date = binding.etGuestBookingDate.getText() != null
                ? binding.etGuestBookingDate.getText().toString().trim() : "";
        String durStr = binding.etGuestDuration.getText() != null
                ? binding.etGuestDuration.getText().toString().trim() : "";

        int duration;
        try {
            duration = Integer.parseInt(durStr);
        } catch (NumberFormatException ex) {
            duration = 0;
        }

        GuestRoomBooking booking = new GuestRoomBooking();
        booking.setBookingDate(date);
        booking.setDuration(duration);
        booking.setRequestedRoomId(selectedRequestedRoomId);
        viewModel.requestGuestRoom(booking);
    }

    private void setLoading(boolean loading) {
        binding.pbBookGuest.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnSubmitGuest.setEnabled(!loading);
    }

    @NonNull
    private String mapError(@Nullable String code) {
        if (Constants.ERR_INVALID_DURATION.equals(code)) {
            return "Số ngày lưu trú phải từ 1 đến 14 ngày.";
        }
        if (Constants.ERR_PAST_DATE.equals(code)) {
            return "Ngày nhận phòng không được ở quá khứ.";
        }
        return code != null ? code : "Không thể gửi đơn đặt phòng khách.";
    }
}
