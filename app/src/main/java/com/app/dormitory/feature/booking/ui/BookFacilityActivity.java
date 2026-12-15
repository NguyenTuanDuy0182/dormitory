package com.app.dormitory.feature.booking.ui;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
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
import com.app.dormitory.databinding.BkgActivityBookFacilityBinding;
import com.app.dormitory.feature.booking.viewmodel.BookingViewModel;
import com.app.dormitory.model.FacilityAppointment;

import java.time.LocalDate;
import java.util.Locale;

public class BookFacilityActivity extends AppCompatActivity {

    private static final String[] FACILITY_TYPES = {
            Constants.FACILITY_GYM,
            Constants.FACILITY_LAUNDRY,
            Constants.FACILITY_STUDY_HALL,
            Constants.FACILITY_SPORTS
    };

    private BkgActivityBookFacilityBinding binding;
    private BookingViewModel viewModel;
    private LocalDate selectedDate = LocalDate.now();
    private int selectedHour = 8;
    private int selectedMinute = 0;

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

        ArrayAdapter<String> typeAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, FACILITY_TYPES);
        binding.actvFacilityType.setAdapter(typeAdapter);
        binding.actvFacilityType.setText(FACILITY_TYPES[0], false);

        binding.etFacilityDate.setText(selectedDate.toString());
        binding.etFacilityTime.setText(String.format(Locale.ROOT, "%02d:%02d", selectedHour, selectedMinute));

        binding.etFacilityDate.setOnClickListener(v -> openDatePicker());
        binding.etFacilityTime.setOnClickListener(v -> openTimePicker());
        binding.btnSubmitFacility.setOnClickListener(v -> submit());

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
                Toast.makeText(this, mapError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void openDatePicker() {
        DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            selectedDate = LocalDate.of(year, month + 1, dayOfMonth);
            binding.etFacilityDate.setText(
                    String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, dayOfMonth));
        }, selectedDate.getYear(), selectedDate.getMonthValue() - 1, selectedDate.getDayOfMonth());
        dialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000L);
        dialog.show();
    }

    private void openTimePicker() {
        new TimePickerDialog(this, (view, hourOfDay, minute) -> {
            selectedHour = hourOfDay;
            selectedMinute = minute;
            binding.etFacilityTime.setText(String.format(Locale.ROOT, "%02d:%02d", hourOfDay, minute));
        }, selectedHour, selectedMinute, true).show();
    }

    private void submit() {
        String type = binding.actvFacilityType.getText() != null
                ? binding.actvFacilityType.getText().toString().trim() : "";
        String date = binding.etFacilityDate.getText() != null
                ? binding.etFacilityDate.getText().toString().trim() : "";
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

        FacilityAppointment appt = new FacilityAppointment();
        appt.setType(type);
        appt.setDate(date);
        appt.setTime(time);
        appt.setDuration(duration);
        viewModel.requestFacility(appt);
    }

    private void setLoading(boolean loading) {
        binding.pbBookFacility.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnSubmitFacility.setEnabled(!loading);
    }

    @NonNull
    private String mapError(@Nullable String code) {
        if (Constants.ERR_SLOT_CONFLICT.equals(code)) {
            return "Khung giờ này đã có người được duyệt.";
        }
        if (Constants.ERR_INVALID_DURATION.equals(code)) {
            return "Thời lượng phải từ 30 đến 240 phút.";
        }
        if (Constants.ERR_PAST_DATE.equals(code)) {
            return "Không thể chọn ngày trong quá khứ.";
        }
        return code != null ? code : "Không thể đặt lịch tiện ích.";
    }
}
