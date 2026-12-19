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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class BookFacilityActivity extends AppCompatActivity {

    public static final String EXTRA_INITIAL_TYPE = "extra_initial_type";
    private static final String TYPE_GUEST_ROOM = FacilityScheduleFragment.FILTER_GUEST_ROOM;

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
                applyCategoryModeUi();
                reloadCategoryData();
            }
        });

        binding.actvFacilityResource.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < currentUnits.size()) {
                selectedResourceUnit = currentUnits.get(position);
            }
        });

        binding.actvRequestedGuestRoom.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < guestRoomIds.size()) {
                selectedRequestedRoomId = guestRoomIds.get(position);
            }
        });

        binding.etFacilityDate.setText(selectedDate.toString());
        binding.etFacilityTime.setText(String.format(Locale.ROOT, "%02d:%02d", selectedHour, selectedMinute));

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
                setLoading(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setLoading(false);
                viewModel.consumeBookFacilityEvent();
                Toast.makeText(this, "Đặt lịch tiện ích thành công (chờ duyệt)", Toast.LENGTH_SHORT).show();
                finish();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setLoading(false);
                viewModel.consumeBookFacilityEvent();
                Toast.makeText(this, mapFacilityError(resource.getMessage()), Toast.LENGTH_LONG).show();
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
                Toast.makeText(this, mapGuestError(resource.getMessage()), Toast.LENGTH_LONG).show();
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
                stateSuffix = " • Đã kín";
            } else if (avail.isUnitPending(unit)) {
                stateSuffix = " • Chờ duyệt";
                if (firstAvailableUnit == null) {
                    firstAvailableUnit = unit;
                }
            } else {
                stateSuffix = " • Trống";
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
            if (!TYPE_GUEST_ROOM.equals(selectedType)) {
                reloadCategoryData();
                refreshAvailabilityUi();
            }
        }, selectedDate.getYear(), selectedDate.getMonthValue() - 1, selectedDate.getDayOfMonth());
        dialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000L);
        dialog.show();
    }

    private void openTimePicker() {
        new TimePickerDialog(this, (view, hourOfDay, minute) -> {
            selectedHour = hourOfDay;
            selectedMinute = minute;
            binding.etFacilityTime.setText(String.format(Locale.ROOT, "%02d:%02d", hourOfDay, minute));
            refreshAvailabilityUi();
        }, selectedHour, selectedMinute, true).show();
    }

    private void submit() {
        String date = binding.etFacilityDate.getText() != null
                ? binding.etFacilityDate.getText().toString().trim() : "";

        if (TYPE_GUEST_ROOM.equals(selectedType)) {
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
            return;
        }

        String time = binding.etFacilityTime.getText() != null
                ? binding.etFacilityTime.getText().toString().trim() : "";
        String durStr = binding.etFacilityDuration.getText() != null
                ? binding.etFacilityDuration.getText().toString().trim() : "";

        int duration;
        try {
            duration = Integer.parseInt(durStr);
        } catch (NumberFormatException ex) {
            duration = 0;
        }

        BookingFacilityCatalog.SlotAvailability avail = BookingFacilityCatalog.computeAvailability(
                selectedType, date, time, loadedAppointments);
        boolean isUnitBased = BookingFacilityCatalog.isUnitBased(selectedType);
        if (isUnitBased) {
            if (TextUtils.isEmpty(selectedResourceUnit)) {
                Toast.makeText(this, "Vui lòng chọn số máy / số sân.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (avail.isUnitApproved(selectedResourceUnit)) {
                Toast.makeText(this, "Máy / sân này đã có lịch được duyệt trong khung giờ này.",
                        Toast.LENGTH_LONG).show();
                return;
            }
        } else if (currentSlotFull) {
            Toast.makeText(this, "Khung giờ này đã hết slot trống.", Toast.LENGTH_LONG).show();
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

    private void setLoading(boolean loading) {
        binding.pbBookFacility.setVisibility(loading ? View.VISIBLE : View.GONE);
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
            return "Thời lượng phải từ 30 đến 240 phút.";
        }
        if (Constants.ERR_PAST_DATE.equals(code)) {
            return "Không thể chọn ngày trong quá khứ.";
        }
        if (Constants.ERR_VALIDATION.equals(code)) {
            return "Vui lòng nhập đầy đủ thông tin đặt lịch hợp lệ.";
        }
        return code != null ? code : "Không thể đặt lịch tiện ích.";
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
