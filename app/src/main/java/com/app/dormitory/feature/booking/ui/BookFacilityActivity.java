package com.app.dormitory.feature.booking.ui;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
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
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class BookFacilityActivity extends AppCompatActivity {

    public static final String EXTRA_INITIAL_TYPE = "extra_initial_type";
    private static final String TYPE_GUEST_ROOM = FacilityScheduleFragment.FILTER_GUEST_ROOM;
    private static final String KEY_DATE = "key_date";
    private static final String KEY_HOUR = "key_hour";
    private static final String KEY_MINUTE = "key_minute";
    private static final String KEY_SELECTED_TYPE = "key_selected_type";
    private static final String KEY_SELECTED_UNIT = "key_selected_unit";
    private static final int DEFAULT_DURATION_MINUTES = 60;

    private BkgActivityBookFacilityBinding binding;
    private BookingViewModel viewModel;
    private LocalDate selectedDate = LocalDate.now();
    private int selectedHour = 8;
    private int selectedMinute = 0;

    private final List<String> availableTypeCodes = new ArrayList<>();
    private String selectedType = Constants.FACILITY_GYM;
    @Nullable
    private String selectedResourceUnit = null;
    private List<String> currentUnits = Collections.emptyList();
    private List<FacilityAppointment> loadedAppointments = Collections.emptyList();
    private boolean currentSlotFull = false;

    private final List<String> guestRoomIds = new ArrayList<>();
    @Nullable
    private String selectedRequestedRoomId = null;
    private boolean isSubmitting = false;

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

        LocalTime nowTime = LocalTime.now();
        if (nowTime.getHour() >= 22) {
            selectedDate = LocalDate.now().plusDays(1);
            selectedHour = 8;
        } else {
            selectedHour = nowTime.getHour() + 1;
        }
        selectedMinute = 0;

        viewModel = new ViewModelProvider(this).get(BookingViewModel.class);
        binding.btnBackBookFacility.setOnClickListener(v -> finish());

        boolean isStudent = Constants.ROLE_STUDENT.equals(SessionManager.getInstance().getRole());
        availableTypeCodes.clear();
        if (isStudent) {
            availableTypeCodes.add(Constants.FACILITY_GYM);
            availableTypeCodes.add(Constants.FACILITY_LAUNDRY);
            availableTypeCodes.add(Constants.FACILITY_STUDY_HALL);
            availableTypeCodes.add(Constants.FACILITY_SPORTS);
        }
        availableTypeCodes.add(TYPE_GUEST_ROOM);

        String initialType = getIntent().getStringExtra(EXTRA_INITIAL_TYPE);
        if (savedInstanceState != null) {
            String savedDate = savedInstanceState.getString(KEY_DATE);
            if (!TextUtils.isEmpty(savedDate)) {
                try {
                    selectedDate = LocalDate.parse(savedDate);
                } catch (Exception ignored) {
                }
            }
            selectedHour = savedInstanceState.getInt(KEY_HOUR, selectedHour);
            selectedMinute = savedInstanceState.getInt(KEY_MINUTE, selectedMinute);
            String savedType = savedInstanceState.getString(KEY_SELECTED_TYPE);
            if (!TextUtils.isEmpty(savedType)) {
                initialType = savedType;
            }
            selectedResourceUnit = savedInstanceState.getString(KEY_SELECTED_UNIT, null);
        }

        int initialIdx = resolveTypeIndex(initialType);
        selectedType = availableTypeCodes.get(initialIdx);

        List<String> typeLabels = new ArrayList<>(availableTypeCodes.size());
        for (String code : availableTypeCodes) {
            typeLabels.add(TYPE_GUEST_ROOM.equals(code)
                    ? getString(R.string.bkg_tab_guest_rooms)
                    : BookingUiFormatter.formatFacilityType(this, code));
        }

        ArrayAdapter<String> typeAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, typeLabels);
        binding.actvFacilityType.setAdapter(typeAdapter);
        binding.actvFacilityType.setText(typeLabels.get(initialIdx), false);
        binding.actvFacilityType.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < availableTypeCodes.size()) {
                selectedType = availableTypeCodes.get(position);
                selectedResourceUnit = null;
                clearErrors();
                applyCategoryModeUi();
                reloadCategoryData();
            }
        });

        binding.actvFacilityResource.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < currentUnits.size()) {
                selectedResourceUnit = currentUnits.get(position);
                clearErrors();
            }
        });

        binding.actvRequestedGuestRoom.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < guestRoomIds.size()) {
                selectedRequestedRoomId = guestRoomIds.get(position);
                clearErrors();
            }
        });

        binding.etFacilityDate.setText(selectedDate.toString());
        binding.etFacilityTime.setText(String.format(Locale.ROOT, "%02d:%02d", selectedHour, selectedMinute));
        if (savedInstanceState == null) {
            binding.etFacilityDuration.setText(String.valueOf(DEFAULT_DURATION_MINUTES));
        }

        binding.etFacilityDate.setOnClickListener(v -> openDatePicker());
        binding.etFacilityTime.setOnClickListener(v -> openTimePicker());
        binding.btnSubmitFacility.setOnClickListener(v -> {
            if (!isSubmitting) {
                submit();
            }
        });

        observeViewModel();
        applyCategoryModeUi();
        reloadCategoryData();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_DATE, selectedDate.toString());
        outState.putInt(KEY_HOUR, selectedHour);
        outState.putInt(KEY_MINUTE, selectedMinute);
        outState.putString(KEY_SELECTED_TYPE, selectedType);
        outState.putString(KEY_SELECTED_UNIT, selectedResourceUnit);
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
        binding.tvSubmitFacility.setText(getString(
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
                    labels.add(room.getRoomId() + " · Dãy " + room.getWing());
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
                setLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setLoading(false);
                viewModel.consumeBookFacilityEvent();
                Toast.makeText(this, R.string.bkg_msg_facility_booked, Toast.LENGTH_SHORT).show();
                finish();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setLoading(false);
                viewModel.consumeBookFacilityEvent();
                showBannerError(mapFacilityError(resource.getMessage()));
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
                Toast.makeText(this, R.string.bkg_msg_guest_booked, Toast.LENGTH_SHORT).show();
                finish();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setLoading(false);
                viewModel.consumeBookGuestRoomEvent();
                showBannerError(mapGuestError(resource.getMessage()));
            }
        });
    }

    private void refreshAvailabilityUi() {
        if (TYPE_GUEST_ROOM.equals(selectedType)) {
            return;
        }
        String dateStr = selectedDate.toString();
        String timeStr = String.format(Locale.ROOT, "%02d:%02d", selectedHour, selectedMinute);
        BookingFacilityCatalog.SlotAvailability avail = BookingFacilityCatalog.computeAvailability(
                selectedType, dateStr, timeStr, loadedAppointments);

        boolean isUnitBased = BookingFacilityCatalog.isUnitBased(selectedType);
        currentSlotFull = avail.approvedCount >= avail.totalCapacity;

        binding.tvSlotAvailabilityValue.setText(
                String.format(Locale.ROOT, "%d/%d", avail.remainingSlots, avail.totalCapacity));
        binding.tvSlotAvailabilityValue.setTextColor(ContextCompat.getColor(
                this, avail.remainingSlots > 0 ? R.color.primary_blue : R.color.error_text));

        if (!isUnitBased) {
            binding.tilFacilityResource.setVisibility(View.GONE);
            binding.tvSlotAvailabilityLabel.setText(R.string.bkg_detail_label_remaining_slots);
            currentUnits = Collections.emptyList();
            selectedResourceUnit = null;
            return;
        }

        boolean isLaundry = Constants.FACILITY_LAUNDRY.equals(selectedType);
        binding.tvSlotAvailabilityLabel.setText(isLaundry
                ? R.string.bkg_detail_label_machine_status
                : R.string.bkg_detail_label_court_status);
        binding.tilFacilityResource.setVisibility(View.VISIBLE);
        binding.tilFacilityResource.setHint(getString(
                isLaundry ? R.string.bkg_hint_select_machine : R.string.bkg_hint_select_court));

        currentUnits = BookingFacilityCatalog.getResourceUnits(selectedType);
        List<String> labels = new ArrayList<>();
        String firstAvailableUnit = null;
        int chosenIndex = -1;

        for (int i = 0; i < currentUnits.size(); i++) {
            String unit = currentUnits.get(i);
            String stateSuffix;
            if (avail.isUnitApproved(unit)) {
                stateSuffix = " · Đã kín";
            } else if (avail.isUnitPending(unit)) {
                stateSuffix = " · Chờ duyệt";
                if (firstAvailableUnit == null) {
                    firstAvailableUnit = unit;
                }
            } else {
                stateSuffix = " · Trống";
                if (firstAvailableUnit == null) {
                    firstAvailableUnit = unit;
                }
            }
            labels.add(unit + stateSuffix);
            if (selectedResourceUnit != null && selectedResourceUnit.equals(unit)) {
                chosenIndex = i;
            }
        }

        if (chosenIndex < 0) {
            selectedResourceUnit = firstAvailableUnit != null
                    ? firstAvailableUnit
                    : (!currentUnits.isEmpty() ? currentUnits.get(0) : null);
            for (int i = 0; i < currentUnits.size(); i++) {
                if (currentUnits.get(i).equals(selectedResourceUnit)) {
                    chosenIndex = i;
                    break;
                }
            }
        }

        ArrayAdapter<String> unitAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, labels);
        binding.actvFacilityResource.setAdapter(unitAdapter);
        if (chosenIndex >= 0 && chosenIndex < labels.size()) {
            binding.actvFacilityResource.setText(labels.get(chosenIndex), false);
        }
    }

    private void openDatePicker() {
        DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            selectedDate = LocalDate.of(year, month + 1, dayOfMonth);
            binding.etFacilityDate.setText(
                    String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, dayOfMonth));
            clearErrors();
            if (!TYPE_GUEST_ROOM.equals(selectedType)) {
                reloadCategoryData();
                refreshAvailabilityUi();
            }
        }, selectedDate.getYear(), selectedDate.getMonthValue() - 1, selectedDate.getDayOfMonth());
        dialog.getDatePicker().setMinDate(BookingUiHelper.startOfTodayMillis());
        dialog.show();
    }

    private void openTimePicker() {
        new TimePickerDialog(this, (view, hourOfDay, minute) -> {
            selectedHour = hourOfDay;
            selectedMinute = minute;
            binding.etFacilityTime.setText(String.format(Locale.ROOT, "%02d:%02d", hourOfDay, minute));
            clearErrors();
            refreshAvailabilityUi();
        }, selectedHour, selectedMinute, true).show();
    }

    private void submit() {
        clearErrors();
        String date = binding.etFacilityDate.getText() != null
                ? binding.etFacilityDate.getText().toString().trim() : "";
        if (TextUtils.isEmpty(date)) {
            binding.tilFacilityDate.setError(getString(R.string.bkg_err_validation));
            return;
        }

        if (TYPE_GUEST_ROOM.equals(selectedType)) {
            String durStr = binding.etGuestDuration.getText() != null
                    ? binding.etGuestDuration.getText().toString().trim() : "";
            int duration;
            try {
                duration = Integer.parseInt(durStr);
            } catch (NumberFormatException ex) {
                duration = 0;
            }
            if (duration < 1 || duration > 14) {
                binding.tilGuestDuration.setError(getString(R.string.bkg_err_invalid_duration_guest));
                return;
            }
            GuestRoomBooking booking = new GuestRoomBooking();
            booking.setBookingDate(date);
            booking.setDuration(duration);
            booking.setRequestedRoomId(selectedRequestedRoomId);
            viewModel.requestGuestRoom(booking);
            return;
        }

        String time = binding.etFacilityTime.getText() != null
                ? binding.etFacilityTime.getText().toString().trim() : "";
        if (TextUtils.isEmpty(time)) {
            binding.tilFacilityTime.setError(getString(R.string.bkg_err_validation));
            return;
        }
        String durStr = binding.etFacilityDuration.getText() != null
                ? binding.etFacilityDuration.getText().toString().trim() : "";

        int duration;
        try {
            duration = Integer.parseInt(durStr);
        } catch (NumberFormatException ex) {
            duration = 0;
        }
        if (duration < 30 || duration > 240) {
            binding.tilFacilityDuration.setError(getString(R.string.bkg_err_invalid_duration_facility));
            return;
        }

        BookingFacilityCatalog.SlotAvailability avail = BookingFacilityCatalog.computeAvailability(
                selectedType, date, time, loadedAppointments);
        boolean isUnitBased = BookingFacilityCatalog.isUnitBased(selectedType);
        if (isUnitBased) {
            if (TextUtils.isEmpty(selectedResourceUnit)) {
                showBannerError("Vui lòng chọn số máy / số sân.");
                return;
            }
            if (avail.isUnitApproved(selectedResourceUnit)) {
                showBannerError("Máy / sân này đã có lịch được duyệt trong khung giờ này.");
                return;
            }
        } else if (currentSlotFull) {
            showBannerError("Khung giờ này đã hết slot trống.");
            return;
        }

        FacilityAppointment appt = new FacilityAppointment();
        appt.setType(selectedType);
        appt.setDate(date);
        appt.setTime(time);
        appt.setDuration(duration);
        appt.setResourceLabel(isUnitBased ? selectedResourceUnit : null);
        viewModel.requestFacility(appt);
    }

    private void clearErrors() {
        binding.tilFacilityDate.setError(null);
        binding.tilFacilityTime.setError(null);
        binding.tilFacilityDuration.setError(null);
        binding.tilGuestDuration.setError(null);
        binding.tvBookFacilityError.setVisibility(View.GONE);
    }

    private void showBannerError(@NonNull String message) {
        binding.tvBookFacilityError.setText(message);
        binding.tvBookFacilityError.setVisibility(View.VISIBLE);
    }

    private void setLoading(boolean loading) {
        isSubmitting = loading;
        binding.pbBookFacility.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.tvSubmitFacility.setVisibility(loading ? View.GONE : View.VISIBLE);
        binding.btnSubmitFacility.setEnabled(!loading);
    }

    @NonNull
    private String mapFacilityError(@Nullable String code) {
        if (Constants.ERR_SLOT_CONFLICT.equals(code)) {
            return BookingFacilityCatalog.isUnitBased(selectedType)
                    ? "Máy / sân này đã có người được duyệt trong khung giờ này."
                    : "Khung giờ này đã đủ số lượng slot tối đa.";
        }
        if (Constants.ERR_INVALID_DURATION.equals(code)) {
            return getString(R.string.bkg_err_invalid_duration_facility);
        }
        if (Constants.ERR_PAST_DATE.equals(code)) {
            return getString(R.string.bkg_err_past_date);
        }
        if (Constants.ERR_VALIDATION.equals(code)) {
            return getString(R.string.bkg_err_validation);
        }
        return BookingUiHelper.mapErrorMessage(this, code, false);
    }

    @NonNull
    private String mapGuestError(@Nullable String code) {
        if (Constants.ERR_INVALID_DURATION.equals(code)) {
            return getString(R.string.bkg_err_invalid_duration_guest);
        }
        if (Constants.ERR_PAST_DATE.equals(code)) {
            return getString(R.string.bkg_err_past_date);
        }
        return BookingUiHelper.mapErrorMessage(this, code, true);
    }
}
