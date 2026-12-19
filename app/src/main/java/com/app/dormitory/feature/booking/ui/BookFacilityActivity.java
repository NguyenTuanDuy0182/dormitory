package com.app.dormitory.feature.booking.ui;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.R;
import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.BkgActivityBookFacilityBinding;
import com.app.dormitory.feature.booking.data.BookingFacilityCatalog;
import com.app.dormitory.feature.booking.viewmodel.BookingViewModel;
import com.app.dormitory.model.FacilityAppointment;
import com.app.dormitory.model.GuestRoomBooking;
import com.app.dormitory.model.Room;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Locale;

public class BookFacilityActivity extends AppCompatActivity {

    private static final int DEFAULT_DURATION_MINUTES = 60;
    private static final int MIN_DURATION_MINUTES = 30;
    private static final int MAX_DURATION_MINUTES = 240;

    private static final String KEY_TYPE_CODE = "key_type_code";
    private static final String KEY_DATE = "key_date";
    private static final String KEY_HOUR = "key_hour";
    private static final String KEY_MINUTE = "key_minute";

    private BkgActivityBookFacilityBinding binding;
    private BookingViewModel viewModel;
    private String selectedTypeCode = Constants.FACILITY_GYM;
    private LocalDate selectedDate;
    private int selectedHour;
    private int selectedMinute;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = BkgActivityBookFacilityBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootBookFacility, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        initDefaultOrRestoredState(savedInstanceState);

        viewModel = new ViewModelProvider(this).get(BookingViewModel.class);
        binding.btnBackBookFacility.setOnClickListener(v -> finish());

        String[] typeLabels = BookingUiHelper.getFacilityTypeLabels(this);
        ArrayAdapter<String> typeAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, typeLabels);
                this, android.R.layout.simple_dropdown_item_1line, typeLabels);
        binding.actvFacilityType.setAdapter(typeAdapter);
        binding.actvFacilityType.setText(
                BookingUiHelper.getFacilityTypeLabel(this, selectedTypeCode), false);
        binding.actvFacilityType.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < BookingUiHelper.FACILITY_TYPE_CODES.length) {
                selectedTypeCode = BookingUiHelper.FACILITY_TYPE_CODES[position];
                clearErrors();
            }
        });

        binding.etFacilityDate.setText(selectedDate.toString());
        binding.etFacilityTime.setText(
                String.format(Locale.ROOT, "%02d:%02d", selectedHour, selectedMinute));
        if (savedInstanceState == null) {
            binding.etFacilityDuration.setText(String.valueOf(DEFAULT_DURATION_MINUTES));
        }

        binding.etFacilityDate.setOnClickListener(v -> openDatePicker());
        binding.etFacilityTime.setOnClickListener(v -> openTimePicker());
        binding.btnSubmitFacility.setOnClickListener(v -> submit());

        observeViewModel();
        applyCategoryModeUi();
        reloadCategoryData();
    }

    private int resolveTypeIndex(@Nullable String type) {
        if (type != null) {
            for (int i = 0; i < availableTypeCodes.size(); i++) {
                if (availableTypeCodes.get(i).equalsIgnoreCase(type.trim())) {
                    return i;
                }
            }
        }
        return 0;
    }

    private void applyCategoryModeUi() {
        boolean isGuest = TYPE_GUEST_ROOM.equals(selectedType);
        binding.groupFacilityFields.setVisibility(isGuest ? View.GONE : View.VISIBLE);
        binding.groupGuestFields.setVisibility(isGuest ? View.VISIBLE : View.GONE);
        binding.tilFacilityDate.setHint(getString(
                isGuest ? R.string.bkg_hint_guest_date : R.string.bkg_hint_date));
        binding.tvBookScreenTitle.setText(getString(
                isGuest ? R.string.bkg_title_book_guest : R.string.bkg_title_book_facility));
        binding.btnSubmitFacility.setText(getString(
                isGuest ? R.string.bkg_btn_submit_guest : R.string.bkg_btn_submit_facility));
        if (!isGuest) {
            refreshAvailabilityUi();
        }
    }

    private void reloadCategoryData() {
        if (TYPE_GUEST_ROOM.equals(selectedType)) {
            viewModel.loadVacantGuestRooms();
        } else {
            viewModel.loadFacilities(selectedType, selectedDate.toString(), null);
        }
    }

    private void observeViewModel() {
        viewModel.getFacilitiesState().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS && resource.getData() != null) {
                loadedAppointments = resource.getData();
                refreshAvailabilityUi();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                loadedAppointments = Collections.emptyList();
                refreshAvailabilityUi();
            }
        });

        viewModel.getVacantGuestRoomsState().observe(this, resource -> {
            if (resource != null && resource.getStatus() == Resource.Status.SUCCESS
                    && resource.getData() != null) {
                guestRoomIds.clear();
                List<String> labels = new ArrayList<>();
                guestRoomIds.add(null);
                labels.add(getString(R.string.bkg_detail_unassigned_room));
                for (Room room : resource.getData()) {
                    guestRoomIds.add(room.getRoomId());
                    labels.add(room.getRoomId() + " • Dãy " + room.getWing());
                }
                ArrayAdapter<String> adapter = new ArrayAdapter<>(
                        this, android.R.layout.simple_dropdown_item_1line, labels);
                binding.actvRequestedGuestRoom.setAdapter(adapter);
                if (TextUtils.isEmpty(binding.actvRequestedGuestRoom.getText())) {
                    binding.actvRequestedGuestRoom.setText(labels.get(0), false);
                }
            }
        });

        viewModel.getBookFacilityEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                clearErrors();
                setLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setLoading(false);
                viewModel.consumeBookFacilityEvent();
                Toast.makeText(this, R.string.bkg_msg_facility_booked, Toast.LENGTH_SHORT).show();
                finish();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setLoading(false);
                viewModel.consumeBookFacilityEvent();
                showError(BookingUiHelper.mapErrorMessage(this, resource.getMessage(), false));
            }
        });
    }

    private void initDefaultOrRestoredState(@Nullable Bundle savedInstanceState) {
        LocalDateTime nextSlot = LocalDateTime.now()
                .plusHours(1)
                .withMinute(0)
                .withSecond(0)
                .withNano(0);
        if (nextSlot.getHour() >= 22) {
            nextSlot = nextSlot.toLocalDate().plusDays(1).atTime(8, 0);
        } else if (nextSlot.getHour() < 6) {
            nextSlot = nextSlot.toLocalDate().atTime(8, 0);
        }

        selectedDate = nextSlot.toLocalDate();
        selectedHour = nextSlot.getHour();
        selectedMinute = nextSlot.getMinute();
        selectedTypeCode = Constants.FACILITY_GYM;

        if (savedInstanceState != null) {
            selectedTypeCode = savedInstanceState.getString(KEY_TYPE_CODE, Constants.FACILITY_GYM);
            String savedDate = savedInstanceState.getString(KEY_DATE);
            if (!TextUtils.isEmpty(savedDate)) {
                try {
                    selectedDate = LocalDate.parse(savedDate);
                } catch (Exception ignored) {
                    // Keep smart default
                }
            }
            selectedHour = savedInstanceState.getInt(KEY_HOUR, selectedHour);
            selectedMinute = savedInstanceState.getInt(KEY_MINUTE, selectedMinute);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_TYPE_CODE, selectedTypeCode);
        outState.putString(KEY_DATE, selectedDate.toString());
        outState.putInt(KEY_HOUR, selectedHour);
        outState.putInt(KEY_MINUTE, selectedMinute);
    }

    private void openDatePicker() {
        DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            selectedDate = LocalDate.of(year, month + 1, dayOfMonth);
            binding.etFacilityDate.setText(
                    String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, dayOfMonth));
            clearErrors();
        }, selectedDate.getYear(), selectedDate.getMonthValue() - 1, selectedDate.getDayOfMonth());
        dialog.getDatePicker().setMinDate(BookingUiHelper.startOfTodayMillis());
        dialog.show();
    }

    private void openTimePicker() {
        new TimePickerDialog(this, (view, hourOfDay, minute) -> {
            selectedHour = hourOfDay;
            selectedMinute = minute;
            binding.etFacilityTime.setText(
                    String.format(Locale.ROOT, "%02d:%02d", hourOfDay, minute));
            clearErrors();
        }, selectedHour, selectedMinute, true).show();
    }

    private void submit() {
        clearErrors();

        String date = binding.etFacilityDate.getText() != null
                ? binding.etFacilityDate.getText().toString().trim()
                : "";

        if (TYPE_GUEST_ROOM.equals(selectedType)) {
            String durStr = binding.etGuestDuration.getText() != null
                    ? binding.etGuestDuration.getText().toString().trim()
                    : "";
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
            return;
        }

        String time = binding.etFacilityTime.getText() != null
                ? binding.etFacilityTime.getText().toString().trim()
                : "";
        String durStr = binding.etFacilityDuration.getText() != null
                ? binding.etFacilityDuration.getText().toString().trim()
                : "";

        if (TextUtils.isEmpty(selectedTypeCode) || TextUtils.isEmpty(date) || TextUtils.isEmpty(time)) {
            showError(getString(R.string.bkg_err_validation));
            return;
        }

        if (LocalDateTime.of(selectedDate, LocalTime.of(selectedHour, selectedMinute))
                .isBefore(LocalDateTime.now())) {
            showError(getString(R.string.bkg_err_past_date));
            return;
        }

        int duration;
        try {
            duration = Integer.parseInt(durStr);
        } catch (NumberFormatException ex) {
            duration = 0;
        }
        if (duration < MIN_DURATION_MINUTES || duration > MAX_DURATION_MINUTES) {
            binding.tilFacilityDuration.setError(
                    getString(R.string.bkg_err_invalid_duration_facility));
            return;
        }

        FacilityAppointment appt = new FacilityAppointment();
        appt.setType(selectedTypeCode);
        appt.setDate(date);
        appt.setTime(time);
        appt.setDuration(duration);
        appt.setResourceLabel(isUnitBased ? selectedResourceUnit : null);
        viewModel.requestFacility(appt);
    }

    private void clearErrors() {
        binding.tilFacilityDuration.setError(null);
        binding.tvBookFacilityError.setVisibility(View.GONE);
    }

    private void showError(@NonNull String message) {
        binding.tvBookFacilityError.setText(message);
        binding.tvBookFacilityError.setVisibility(View.VISIBLE);
    }

    private void setLoading(boolean loading) {
        binding.pbBookFacility.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnSubmitFacility.setEnabled(!loading);
        binding.actvFacilityType.setEnabled(!loading);
        binding.etFacilityDate.setEnabled(!loading);
        binding.etFacilityTime.setEnabled(!loading);
        binding.etFacilityDuration.setEnabled(!loading);
    }

    @NonNull
    private String mapGuestError(@Nullable String code) {
        if (Constants.ERR_INVALID_DURATION.equals(code)) {
            return "Số ngày lưu trú phải từ 1 đến 14 ngày.";
        }
        if (Constants.ERR_PAST_DATE.equals(code)) {
            return "Ngày nhận phòng không được ở quá khứ.";
        }
        return code != null ? code : "Không thể gửi đơn đặt phòng khách.";
    }
}
