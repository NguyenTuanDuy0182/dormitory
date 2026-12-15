package com.app.dormitory.feature.booking.ui;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.R;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.BkgDialogBookFacilityBinding;
import com.app.dormitory.feature.booking.data.BookingConstants;
import com.app.dormitory.feature.booking.viewmodel.BookingViewModel;
import com.app.dormitory.model.FacilityAppointment;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Calendar;
import java.util.Locale;

/**
 * Dialog form for students to submit a new shared facility booking (BKG-02).
 */
public class BookFacilityDialogFragment extends DialogFragment {

    public static final String TAG = "BookFacilityDialogFragment";

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm", Locale.US);
    private static final int DEFAULT_DURATION_MINUTES = 60;

    private BkgDialogBookFacilityBinding binding;
    private BookingViewModel bookingViewModel;

    private String selectedDate;
    private String selectedTime;

    @NonNull
    public static BookFacilityDialogFragment newInstance() {
        return new BookFacilityDialogFragment();
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = BkgDialogBookFacilityBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog != null && dialog.getWindow() != null) {
            Window window = dialog.getWindow();
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        bookingViewModel = new ViewModelProvider(requireParentFragment()).get(BookingViewModel.class);

        LocalDate today = LocalDate.now();
        selectedDate = today.format(DATE_FORMATTER);
        selectedTime = LocalTime.of(9, 0).format(TIME_FORMATTER);

        binding.tvBookDate.setText(selectedDate);
        binding.tvBookTime.setText(selectedTime);
        binding.etBookDuration.setText(String.valueOf(DEFAULT_DURATION_MINUTES));

        binding.tvBookDate.setOnClickListener(v -> showDatePicker());
        binding.tvBookTime.setOnClickListener(v -> showTimePicker());
        binding.btnCancelDialog.setOnClickListener(v -> dismiss());
        binding.btnSubmitFacility.setOnClickListener(v -> submitBooking());

        observeBookEvent();
    }

    private void observeBookEvent() {
        bookingViewModel.getBookFacilityEvent().observe(getViewLifecycleOwner(), resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setSubmitting(true);
                binding.tvBookError.setVisibility(View.GONE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setSubmitting(false);
                bookingViewModel.consumeBookFacilityEvent();
                Toast.makeText(requireContext(), R.string.bkg_msg_facility_booked, Toast.LENGTH_SHORT).show();
                dismiss();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setSubmitting(false);
                String message = BookingUiHelper.mapErrorMessage(requireContext(), resource.getMessage(), false);
                showInlineError(message);
                bookingViewModel.consumeBookFacilityEvent();
            }
        });
    }

    private void showDatePicker() {
        LocalDate initial = LocalDate.parse(selectedDate, DATE_FORMATTER);
        DatePickerDialog picker = new DatePickerDialog(
                requireContext(),
                (datePicker, year, month, dayOfMonth) -> {
                    selectedDate = LocalDate.of(year, month + 1, dayOfMonth).format(DATE_FORMATTER);
                    if (binding != null) {
                        binding.tvBookDate.setText(selectedDate);
                        binding.tvBookError.setVisibility(View.GONE);
                    }
                },
                initial.getYear(),
                initial.getMonthValue() - 1,
                initial.getDayOfMonth()
        );
        picker.getDatePicker().setMinDate(startOfTodayMillis());
        picker.show();
    }

    private void showTimePicker() {
        LocalTime initial = LocalTime.parse(selectedTime, TIME_FORMATTER);
        TimePickerDialog picker = new TimePickerDialog(
                requireContext(),
                (timePicker, hourOfDay, minute) -> {
                    selectedTime = LocalTime.of(hourOfDay, minute).format(TIME_FORMATTER);
                    if (binding != null) {
                        binding.tvBookTime.setText(selectedTime);
                        binding.tvBookError.setVisibility(View.GONE);
                    }
                },
                initial.getHour(),
                initial.getMinute(),
                true
        );
        picker.show();
    }

    private void submitBooking() {
        if (binding == null) {
            return;
        }
        String durationRaw = binding.etBookDuration.getText() != null
                ? binding.etBookDuration.getText().toString().trim()
                : "";
        int duration;
        try {
            duration = Integer.parseInt(durationRaw);
        } catch (NumberFormatException ex) {
            showInlineError(getString(R.string.bkg_err_invalid_duration_facility));
            return;
        }

        String facilityType = resolveSelectedFacilityType();
        if (TextUtils.isEmpty(selectedDate) || TextUtils.isEmpty(selectedTime)) {
            showInlineError(getString(R.string.bkg_err_validation));
            return;
        }

        SessionManager sessionManager = SessionManager.getInstance();
        FacilityAppointment appointment = new FacilityAppointment();
        appointment.setStudentId(sessionManager.getProfileId());
        appointment.setStudentName(sessionManager.getName());
        appointment.setType(facilityType);
        appointment.setDate(selectedDate);
        appointment.setTime(selectedTime);
        appointment.setDuration(duration);

        bookingViewModel.requestFacility(appointment);
    }

    @NonNull
    private String resolveSelectedFacilityType() {
        int checkedId = binding.cgBookFacilityType.getCheckedChipId();
        if (checkedId == R.id.chip_book_laundry) {
            return BookingConstants.FACILITY_LAUNDRY;
        }
        if (checkedId == R.id.chip_book_study_hall) {
            return BookingConstants.FACILITY_STUDY_HALL;
        }
        if (checkedId == R.id.chip_book_sports) {
            return BookingConstants.FACILITY_SPORTS;
        }
        return BookingConstants.FACILITY_GYM;
    }

    private void setSubmitting(boolean submitting) {
        if (binding == null) {
            return;
        }
        binding.pbBookSubmitting.setVisibility(submitting ? View.VISIBLE : View.GONE);
        binding.btnSubmitFacility.setEnabled(!submitting);
        binding.btnCancelDialog.setEnabled(!submitting);
        setCancelable(!submitting);
    }

    private void showInlineError(@NonNull String message) {
        if (binding == null) {
            return;
        }
        binding.tvBookError.setText(message);
        binding.tvBookError.setVisibility(View.VISIBLE);
    }

    private long startOfTodayMillis() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
