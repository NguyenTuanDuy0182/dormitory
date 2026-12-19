package com.app.dormitory.feature.booking.ui;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.TextUtils;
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

import com.app.dormitory.R;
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

    private static final int DEFAULT_STAY_DAYS = 1;
    private static final int MIN_STAY_DAYS = 1;
    private static final int MAX_STAY_DAYS = 14;

    private static final String KEY_DATE = "key_date";
    private static final String KEY_REQUESTED_ROOM_ID = "key_requested_room_id";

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

        if (savedInstanceState != null) {
            String savedDate = savedInstanceState.getString(KEY_DATE);
            if (!TextUtils.isEmpty(savedDate)) {
                try {
                    selectedDate = LocalDate.parse(savedDate);
                } catch (Exception ignored) {
                    selectedDate = LocalDate.now();
                }
            }
            selectedRequestedRoomId = savedInstanceState.getString(KEY_REQUESTED_ROOM_ID);
        }

        viewModel = new ViewModelProvider(this).get(BookingViewModel.class);
        binding.btnBackBookGuest.setOnClickListener(v -> finish());

        binding.etGuestBookingDate.setText(selectedDate.toString());
        if (savedInstanceState == null) {
            binding.etGuestDuration.setText(String.valueOf(DEFAULT_STAY_DAYS));
            binding.actvRequestedGuestRoom.setText(getString(R.string.bkg_option_room_any), false);
        }

        binding.etGuestBookingDate.setOnClickListener(v -> openDatePicker());
        binding.actvRequestedGuestRoom.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < roomIds.size()) {
                selectedRequestedRoomId = roomIds.get(position);
                clearErrors();
            }
        });
        binding.btnSubmitGuest.setOnClickListener(v -> submit());

        observeViewModel();
        viewModel.loadVacantGuestRooms();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_DATE, selectedDate.toString());
        outState.putString(KEY_REQUESTED_ROOM_ID, selectedRequestedRoomId);
    }

    private void openDatePicker() {
        DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            selectedDate = LocalDate.of(year, month + 1, dayOfMonth);
            binding.etGuestBookingDate.setText(
                    String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, dayOfMonth));
            clearErrors();
        }, selectedDate.getYear(), selectedDate.getMonthValue() - 1, selectedDate.getDayOfMonth());
        dialog.getDatePicker().setMinDate(BookingUiHelper.startOfTodayMillis());
        dialog.show();
    }

    private void observeViewModel() {
        viewModel.getVacantGuestRoomsState().observe(this, resource -> {
            if (resource != null && resource.getStatus() == Resource.Status.SUCCESS
                    && resource.getData() != null) {
                roomIds.clear();
                List<String> labels = new ArrayList<>();
                roomIds.add(null);
                labels.add(getString(R.string.bkg_option_room_any));

                String dash = getString(R.string.bkg_placeholder_dash);
                int selectedIndex = 0;
                for (Room room : resource.getData()) {
                    roomIds.add(room.getRoomId());
                    String wing = !TextUtils.isEmpty(room.getWing()) ? room.getWing() : dash;
                    labels.add(getString(R.string.bkg_fmt_room_option, room.getRoomId(), wing));
                    if (selectedRequestedRoomId != null
                            && selectedRequestedRoomId.equals(room.getRoomId())) {
                        selectedIndex = roomIds.size() - 1;
                    }
                }
                if (selectedRequestedRoomId != null && selectedIndex == 0) {
                    selectedRequestedRoomId = null;
                }
                ArrayAdapter<String> adapter = new ArrayAdapter<>(
                        this, android.R.layout.simple_dropdown_item_1line, labels);
                binding.actvRequestedGuestRoom.setAdapter(adapter);
                binding.actvRequestedGuestRoom.setText(labels.get(selectedIndex), false);
            }
        });

        viewModel.getBookGuestRoomEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                clearErrors();
                setLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setLoading(false);
                viewModel.consumeBookGuestRoomEvent();
                Toast.makeText(this, R.string.bkg_msg_guest_booked, Toast.LENGTH_SHORT).show();
                finish();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setLoading(false);
                viewModel.consumeBookGuestRoomEvent();
                showError(BookingUiHelper.mapErrorMessage(this, resource.getMessage(), true));
            }
        });
    }

    private void submit() {
        clearErrors();

        String date = binding.etGuestBookingDate.getText() != null
                ? binding.etGuestBookingDate.getText().toString().trim() : "";
        String durStr = binding.etGuestDuration.getText() != null
                ? binding.etGuestDuration.getText().toString().trim() : "";

        if (TextUtils.isEmpty(date)) {
            showError(getString(R.string.bkg_err_validation));
            return;
        }

        int duration;
        try {
            duration = Integer.parseInt(durStr);
        } catch (NumberFormatException ex) {
            duration = 0;
        }
        if (duration < MIN_STAY_DAYS || duration > MAX_STAY_DAYS) {
            binding.tilGuestDuration.setError(
                    getString(R.string.bkg_err_invalid_duration_guest));
            return;
        }

        GuestRoomBooking booking = new GuestRoomBooking();
        booking.setBookingDate(date);
        booking.setDuration(duration);
        booking.setRequestedRoomId(selectedRequestedRoomId);
        viewModel.requestGuestRoom(booking);
    }

    private void clearErrors() {
        binding.tilGuestDuration.setError(null);
        binding.tvBookGuestError.setVisibility(View.GONE);
    }

    private void showError(@NonNull String message) {
        binding.tvBookGuestError.setText(message);
        binding.tvBookGuestError.setVisibility(View.VISIBLE);
    }

    private void setLoading(boolean loading) {
        binding.pbBookGuest.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnSubmitGuest.setEnabled(!loading);
        binding.etGuestBookingDate.setEnabled(!loading);
        binding.etGuestDuration.setEnabled(!loading);
        binding.actvRequestedGuestRoom.setEnabled(!loading);
    }
}
