package com.app.dormitory.feature.ops.ui;

import android.app.DatePickerDialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.MainActivity;
import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.FormatUtils;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.OpsFragmentManagementBinding;
import com.app.dormitory.feature.booking.viewmodel.BookingViewModel;
import com.app.dormitory.feature.finance.ui.FinanceHubFragment;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.feature.ops.viewmodel.OpsViewModel;
import com.app.dormitory.feature.residence.viewmodel.ResidenceViewModel;
import com.app.dormitory.model.Complaint;
import com.app.dormitory.model.FacilityAppointment;
import com.app.dormitory.model.Fee;
import com.app.dormitory.model.GuestRoomBooking;
import com.app.dormitory.model.Penalty;
import com.app.dormitory.model.Room;
import com.app.dormitory.model.Student;
import com.app.dormitory.model.Vehicle;
import com.github.mikephil.charting.animation.Easing;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.formatter.ValueFormatter;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ManagementFragment extends Fragment {

    private static final int FILTER_ALL = 0;
    private static final int FILTER_TODAY = 1;
    private static final int FILTER_MONTH = 2;
    private static final int FILTER_YEAR = 3;
    private static final int FILTER_CUSTOM_DATE = 4;

    private static final DateTimeFormatter VN_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String[] CATEGORY_LABELS = {
            "Phòng", "Điện", "Nước", "Dịch vụ", "Mạng", "Phạt"
    };

    private OpsFragmentManagementBinding binding;
    private ResidenceViewModel residenceViewModel;
    private FinanceViewModel financeViewModel;
    private OpsViewModel opsViewModel;
    private BookingViewModel bookingViewModel;
    private final NumberFormat numberFormat = NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN"));

    private TextView[] presetFilterTabs;
    private int activeTimeFilter = FILTER_ALL;
    @Nullable
    private LocalDate customFilterDate = null;

    @NonNull
    private List<Fee> latestFees = Collections.emptyList();
    @NonNull
    private List<Penalty> latestPenalties = Collections.emptyList();
    @NonNull
    private List<Complaint> latestComplaints = Collections.emptyList();
    @NonNull
    private List<FacilityAppointment> latestFacilities = Collections.emptyList();
    @NonNull
    private List<GuestRoomBooking> latestGuestBookings = Collections.emptyList();
    @NonNull
    private List<Vehicle> latestVehicles = Collections.emptyList();

    private boolean feesLoaded;
    private boolean penaltiesLoaded;
    private boolean complaintsLoaded;
    private boolean facilitiesLoaded;
    private boolean guestsLoaded;
    private boolean vehiclesLoaded;
    private boolean chartsAnimated;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = OpsFragmentManagementBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        residenceViewModel = new ViewModelProvider(this).get(ResidenceViewModel.class);
        financeViewModel = new ViewModelProvider(this).get(FinanceViewModel.class);
        opsViewModel = new ViewModelProvider(this).get(OpsViewModel.class);
        bookingViewModel = new ViewModelProvider(this).get(BookingViewModel.class);

        bindHeader();
        setupFilterBar();
        setupCharts();
        bindNavigation();
        observeMetrics();
        loadMetrics();
    }

    private void bindHeader() {
        SessionManager session = SessionManager.getInstance();
        String name = !TextUtils.isEmpty(session.getName()) ? session.getName().trim() : "Ban quản lý";
        String roleLabel = formatRoleLabel(session.getRole());
        binding.tvDashSubtitle.setText(name + " · " + roleLabel);

        binding.ivDashLogo.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_PROFILE);
            }
        });
    }

    private void setupFilterBar() {
        presetFilterTabs = new TextView[]{
                binding.pillDashAll,
                binding.pillDashToday,
                binding.pillDashMonth,
                binding.pillDashYear
        };
        for (int i = 0; i < presetFilterTabs.length; i++) {
            final int filterMode = i;
            presetFilterTabs[i].setOnClickListener(v -> selectTimeFilter(filterMode, null));
        }
        binding.btnDashPickDate.setOnClickListener(v -> openDatePicker());
        updateFilterBarUi();
    }

    private void openDatePicker() {
        LocalDate initial = customFilterDate != null ? customFilterDate : LocalDate.now();
        new DatePickerDialog(requireContext(), (view, year, month, dayOfMonth) ->
                selectTimeFilter(FILTER_CUSTOM_DATE, LocalDate.of(year, month + 1, dayOfMonth)),
                initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth()).show();
    }

    private void selectTimeFilter(int mode, @Nullable LocalDate pickedDate) {
        activeTimeFilter = mode;
        customFilterDate = mode == FILTER_CUSTOM_DATE ? pickedDate : null;
        updateFilterBarUi();
        renderFilteredSections();
    }

    private void updateFilterBarUi() {
        if (binding == null || presetFilterTabs == null) {
            return;
        }
        int activeColor = ContextCompat.getColor(requireContext(), R.color.primary_blue);
        int mutedColor = ContextCompat.getColor(requireContext(), R.color.text_muted);

        for (int i = 0; i < presetFilterTabs.length; i++) {
            boolean selected = (activeTimeFilter == i);
            presetFilterTabs[i].setTextColor(selected ? activeColor : mutedColor);
            presetFilterTabs[i].setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        }

        boolean customActive = activeTimeFilter == FILTER_CUSTOM_DATE && customFilterDate != null;
        binding.tvDashPickDate.setText(customActive
                ? VN_DATE_FMT.format(customFilterDate)
                : getString(R.string.ops_dash_filter_pick_date));
        binding.tvDashPickDate.setTextColor(customActive ? activeColor : mutedColor);
        binding.tvDashPickDate.setTypeface(null, customActive ? Typeface.BOLD : Typeface.NORMAL);
        ImageViewCompat.setImageTintList(
                binding.ivDashPickDate,
                ColorStateList.valueOf(customActive ? activeColor : mutedColor)
        );
    }

    private void setupCharts() {
        PieChart donut = binding.chartFinanceDonut;
        donut.setUsePercentValues(false);
        donut.getDescription().setEnabled(false);
        donut.getLegend().setEnabled(false);
        donut.setDrawEntryLabels(false);
        donut.setDrawHoleEnabled(true);
        donut.setHoleColor(Color.WHITE);
        donut.setHoleRadius(72f);
        donut.setTransparentCircleRadius(0f);
        donut.setRotationAngle(-90f);
        donut.setRotationEnabled(false);
        donut.setTouchEnabled(false);
        donut.setExtraOffsets(2f, 2f, 2f, 2f);
        donut.setNoDataText("");

        BarChart bar = binding.chartFinanceCategory;
        bar.getDescription().setEnabled(false);
        bar.getLegend().setEnabled(false);
        bar.setDrawGridBackground(false);
        bar.setDrawBarShadow(false);
        bar.setDrawValueAboveBar(true);
        bar.setPinchZoom(false);
        bar.setScaleEnabled(false);
        bar.setDoubleTapToZoomEnabled(false);
        bar.setHighlightPerTapEnabled(false);
        bar.setHighlightPerDragEnabled(false);
        bar.setExtraBottomOffset(4f);
        bar.setExtraTopOffset(12f);
        bar.setNoDataText("");

        int mutedColor = ContextCompat.getColor(requireContext(), R.color.text_muted);
        int hintColor = ContextCompat.getColor(requireContext(), R.color.text_hint);
        int hairlineColor = ContextCompat.getColor(requireContext(), R.color.divider_hairline);

        XAxis xAxis = bar.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setDrawGridLines(false);
        xAxis.setDrawAxisLine(true);
        xAxis.setAxisLineColor(hairlineColor);
        xAxis.setGranularity(1f);
        xAxis.setLabelCount(CATEGORY_LABELS.length);
        xAxis.setValueFormatter(new IndexAxisValueFormatter(CATEGORY_LABELS));
        xAxis.setTextColor(mutedColor);
        xAxis.setTextSize(11f);

        YAxis leftAxis = bar.getAxisLeft();
        leftAxis.setAxisMinimum(0f);
        leftAxis.setDrawAxisLine(false);
        leftAxis.setGridColor(hairlineColor);
        leftAxis.setLabelCount(4, false);
        leftAxis.setTextColor(hintColor);
        leftAxis.setTextSize(10f);
        leftAxis.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                return formatCompactMoney(value);
            }
        });

        bar.getAxisRight().setEnabled(false);
    }

    private void bindNavigation() {
        binding.layoutFinanceHero.setOnClickListener(v -> openFinance(FinanceHubFragment.TAB_FEES));
        binding.layoutStatFeesUnpaid.setOnClickListener(v -> openFinance(FinanceHubFragment.TAB_FEES));
        binding.layoutStatFeesPaid.setOnClickListener(v -> openFinance(FinanceHubFragment.TAB_FEES));
        binding.layoutStatTotalInvoices.setOnClickListener(v -> openFinance(FinanceHubFragment.TAB_FEES));
        binding.layoutStatPenaltiesUnpaid.setOnClickListener(v -> openFinance(FinanceHubFragment.TAB_PENALTIES));

        binding.layoutStatRooms.setOnClickListener(v -> openRooms());
        binding.layoutStatVacantBeds.setOnClickListener(v -> openRooms());
        binding.layoutStatFullRooms.setOnClickListener(v -> openRooms());
        binding.layoutStatStudents.setOnClickListener(v -> openStudents());

        binding.layoutStatComplaints.setOnClickListener(v -> openComplaints());
        binding.layoutStatFacilities.setOnClickListener(v -> openUtility());
        binding.layoutStatGuests.setOnClickListener(v -> openUtility());
        binding.layoutStatVehicles.setOnClickListener(v -> openVehicles());
        binding.layoutStatStaff.setOnClickListener(v -> openStaffDirectory());
    }

    private void observeMetrics() {
        residenceViewModel.getRoomsState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null || resource.getStatus() != Resource.Status.SUCCESS) {
                return;
            }
            List<Room> rooms = resource.getData();
            if (rooms == null) {
                return;
            }
            int totalRooms = rooms.size();
            int totalCapacity = 0;
            int totalOccupied = 0;
            int vacantBeds = 0;
            int fullRooms = 0;
            Set<String> wings = new HashSet<>();
            for (Room room : rooms) {
                if (room == null) {
                    continue;
                }
                int cap = Math.max(0, room.getCapacity());
                int occ = Math.max(0, room.getCurrentCount());
                totalCapacity += cap;
                totalOccupied += Math.min(occ, cap);
                vacantBeds += Math.max(0, cap - occ);
                if (cap > 0 && occ >= cap) {
                    fullRooms++;
                }
                if (!TextUtils.isEmpty(room.getWing())) {
                    wings.add(room.getWing().trim());
                }
            }
            binding.tvStatRoomsValue.setText(numberFormat.format(totalRooms));
            binding.tvStatRoomsSub.setText(wings.isEmpty() ? "" : wings.size() + " khu / tòa");
            binding.tvStatVacantValue.setText(numberFormat.format(vacantBeds));
            binding.tvStatFullRoomsValue.setText(numberFormat.format(fullRooms));

            int percent = totalCapacity > 0 ? Math.round((totalOccupied * 100f) / totalCapacity) : 0;
            binding.pbOccupancy.setProgress(percent);
            binding.tvOccupancySummary.setText(
                    numberFormat.format(totalOccupied) + " / " + numberFormat.format(totalCapacity)
                            + " giường · " + percent + "%");
        });

        residenceViewModel.getStudentsState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null || resource.getStatus() != Resource.Status.SUCCESS) {
                return;
            }
            List<Student> students = resource.getData();
            int total = students != null ? students.size() : 0;
            int assigned = 0;
            if (students != null) {
                for (Student st : students) {
                    if (st != null && !TextUtils.isEmpty(st.getRoomId())) {
                        assigned++;
                    }
                }
            }
            binding.tvStatStudentsValue.setText(numberFormat.format(total));
            binding.tvStatStudentsSub.setText(numberFormat.format(assigned) + " đang nội trú");
        });

        financeViewModel.getFeesState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null || resource.getStatus() != Resource.Status.SUCCESS) {
                return;
            }
            latestFees = resource.getData() != null ? resource.getData() : Collections.emptyList();
            feesLoaded = true;
            renderFinanceDashboard();
        });

        financeViewModel.getPenaltiesState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null || resource.getStatus() != Resource.Status.SUCCESS) {
                return;
            }
            latestPenalties = resource.getData() != null ? resource.getData() : Collections.emptyList();
            penaltiesLoaded = true;
            renderFinanceDashboard();
        });

        opsViewModel.getComplaintsState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null || resource.getStatus() != Resource.Status.SUCCESS) {
                return;
            }
            latestComplaints = resource.getData() != null ? resource.getData() : Collections.emptyList();
            complaintsLoaded = true;
            renderComplaintsStat();
        });

        bookingViewModel.getFacilitiesState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null || resource.getStatus() != Resource.Status.SUCCESS) {
                return;
            }
            latestFacilities = resource.getData() != null ? resource.getData() : Collections.emptyList();
            facilitiesLoaded = true;
            renderFacilitiesStat();
        });

        bookingViewModel.getGuestBookingsState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null || resource.getStatus() != Resource.Status.SUCCESS) {
                return;
            }
            latestGuestBookings = resource.getData() != null ? resource.getData() : Collections.emptyList();
            guestsLoaded = true;
            renderGuestsStat();
        });

        residenceViewModel.getVehiclesState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null || resource.getStatus() != Resource.Status.SUCCESS) {
                return;
            }
            latestVehicles = resource.getData() != null ? resource.getData() : Collections.emptyList();
            vehiclesLoaded = true;
            renderVehiclesStat();
        });
    }

    private void renderFilteredSections() {
        renderFinanceDashboard();
        renderComplaintsStat();
        renderFacilitiesStat();
        renderGuestsStat();
        renderVehiclesStat();
    }

    private void renderFinanceDashboard() {
        if (binding == null || (!feesLoaded && !penaltiesLoaded)) {
            return;
        }
        int feeUnpaidCount = 0;
        double feeUnpaidAmount = 0.0;
        int feePaidCount = 0;
        double feePaidAmount = 0.0;
        int matchedFeeCount = 0;

        double roomTotal = 0.0;
        double electricTotal = 0.0;
        double waterTotal = 0.0;
        double serviceTotal = 0.0;
        double internetTotal = 0.0;

        for (Fee fee : latestFees) {
            if (fee == null || !matchesFeeTime(fee)) {
                continue;
            }
            matchedFeeCount++;
            double amt = Math.max(0.0, fee.getAmount());
            if (Constants.STATUS_PAID.equals(fee.getStatus())) {
                feePaidCount++;
                feePaidAmount += amt;
            } else {
                feeUnpaidCount++;
                feeUnpaidAmount += amt;
            }

            String type = FormatUtils.inferFeeType(fee.getFeeType(), fee.getTitle());
            if (Constants.FEE_TYPE_ROOM.equals(type)) {
                roomTotal += amt;
            } else if (Constants.FEE_TYPE_ELECTRICITY.equals(type)) {
                electricTotal += amt;
            } else if (Constants.FEE_TYPE_WATER.equals(type)) {
                waterTotal += amt;
            } else if (Constants.FEE_TYPE_INTERNET.equals(type)) {
                internetTotal += amt;
            } else {
                serviceTotal += amt;
            }
        }

        int penaltyUnpaidCount = 0;
        double penaltyUnpaidAmount = 0.0;
        double penaltyPaidAmount = 0.0;
        double penaltyTotal = 0.0;
        int matchedPenaltyCount = 0;

        for (Penalty p : latestPenalties) {
            if (p == null || !matchesPenaltyTime(p)) {
                continue;
            }
            matchedPenaltyCount++;
            double amt = Math.max(0.0, p.getAmount());
            if (Constants.STATUS_PAID.equals(p.getStatus())) {
                penaltyPaidAmount += amt;
                penaltyTotal += amt;
            } else if (Constants.STATUS_UNPAID.equals(p.getStatus())) {
                penaltyUnpaidCount++;
                penaltyUnpaidAmount += amt;
                penaltyTotal += amt;
            }
        }

        double totalCollected = feePaidAmount + penaltyPaidAmount;
        double totalUnpaid = feeUnpaidAmount + penaltyUnpaidAmount;
        double grandTotal = totalCollected + totalUnpaid;

        binding.tvFinanceTotalBilled.setText(FormatUtils.formatCurrency(grandTotal));
        binding.tvFinanceLegendPaid.setText(FormatUtils.formatCurrency(totalCollected));
        binding.tvFinanceLegendUnpaid.setText(FormatUtils.formatCurrency(totalUnpaid));
        binding.tvFinanceLegendUnpaid.setTextColor(alertColor(totalUnpaid > 0 ? 1 : 0));

        binding.tvStatFeesUnpaidValue.setText(numberFormat.format(feeUnpaidCount));
        binding.tvStatFeesUnpaidValue.setTextColor(alertColor(feeUnpaidCount));
        binding.tvStatFeesUnpaidAmount.setText(FormatUtils.formatCurrency(feeUnpaidAmount));

        binding.tvStatFeesPaidValue.setText(numberFormat.format(feePaidCount));
        binding.tvStatFeesPaidAmount.setText(FormatUtils.formatCurrency(feePaidAmount));

        binding.tvStatPenaltiesUnpaidValue.setText(numberFormat.format(penaltyUnpaidCount));
        binding.tvStatPenaltiesUnpaidValue.setTextColor(alertColor(penaltyUnpaidCount));
        binding.tvStatPenaltiesUnpaidAmount.setText(FormatUtils.formatCurrency(penaltyUnpaidAmount));

        binding.tvStatTotalInvoicesValue.setText(numberFormat.format(matchedFeeCount + matchedPenaltyCount));
        binding.tvStatTotalInvoicesSub.setText(matchedFeeCount + " phí · " + matchedPenaltyCount + " phạt");

        renderDonutChart(totalCollected, totalUnpaid);
        renderCategoryBarChart(roomTotal, electricTotal, waterTotal, serviceTotal, internetTotal, penaltyTotal);
    }

    private void renderComplaintsStat() {
        if (binding == null || !complaintsLoaded) {
            return;
        }
        int total = 0;
        int pendingCount = 0;
        for (Complaint c : latestComplaints) {
            if (c == null || !matchesMillis(c.getComplaintTimeMillis())) {
                continue;
            }
            total++;
            String st = c.getStatus();
            if (!Constants.COMPLAINT_STATUS_RESOLVED.equals(st)
                    && !Constants.COMPLAINT_STATUS_CLOSED.equals(st)) {
                pendingCount++;
            }
        }
        binding.tvStatComplaintsValue.setText(numberFormat.format(pendingCount));
        binding.tvStatComplaintsValue.setTextColor(alertColor(pendingCount));
        binding.tvStatComplaintsSub.setText("Tổng " + numberFormat.format(total) + " phiếu");
    }

    private void renderFacilitiesStat() {
        if (binding == null || !facilitiesLoaded) {
            return;
        }
        int total = 0;
        int pending = 0;
        for (FacilityAppointment appt : latestFacilities) {
            if (appt == null || !matchesIsoDate(appt.getDate())) {
                continue;
            }
            total++;
            if (Constants.STATUS_PENDING.equals(appt.getStatus())) {
                pending++;
            }
        }
        binding.tvStatFacilitiesValue.setText(numberFormat.format(pending));
        binding.tvStatFacilitiesValue.setTextColor(alertColor(pending));
        binding.tvStatFacilitiesSub.setText("Tổng " + numberFormat.format(total) + " lịch");
    }

    private void renderGuestsStat() {
        if (binding == null || !guestsLoaded) {
            return;
        }
        int total = 0;
        int pending = 0;
        for (GuestRoomBooking item : latestGuestBookings) {
            if (item == null || !matchesIsoDate(item.getBookingDate())) {
                continue;
            }
            total++;
            if (Constants.STATUS_PENDING.equals(item.getApprovalStatus())) {
                pending++;
            }
        }
        binding.tvStatGuestsValue.setText(numberFormat.format(pending));
        binding.tvStatGuestsValue.setTextColor(alertColor(pending));
        binding.tvStatGuestsSub.setText("Tổng " + numberFormat.format(total) + " đơn");
    }

    private void renderVehiclesStat() {
        if (binding == null || !vehiclesLoaded) {
            return;
        }
        int total = 0;
        int pending = 0;
        for (Vehicle v : latestVehicles) {
            if (v == null || !matchesIsoDate(v.getRegistrationDate())) {
                continue;
            }
            total++;
            if (Constants.STATUS_PENDING.equals(v.getStatus())) {
                pending++;
            }
        }
        binding.tvStatVehiclesValue.setText(numberFormat.format(pending));
        binding.tvStatVehiclesValue.setTextColor(alertColor(pending));
        binding.tvStatVehiclesSub.setText("Tổng " + numberFormat.format(total) + " xe");
    }

    private boolean matchesFeeTime(@NonNull Fee fee) {
        if (activeTimeFilter == FILTER_ALL) {
            return true;
        }
        if (matchesMillis(fee.getCreatedTimeMillis())
                || matchesMillis(fee.getSubmittedTimeMillis())
                || matchesMillis(fee.getCollectedTimeMillis())) {
            return true;
        }
        if (matchesVnDate(fee.getPeriodStartDate()) || matchesVnDate(fee.getPeriodEndDate())) {
            return true;
        }
        String period = fee.getBillingPeriod();
        if (!TextUtils.isEmpty(period)) {
            LocalDate now = LocalDate.now();
            if (activeTimeFilter == FILTER_MONTH) {
                String currentMonth = String.format(Locale.ROOT, "%02d/%04d",
                        now.getMonthValue(), now.getYear());
                return period.contains(currentMonth);
            }
            if (activeTimeFilter == FILTER_YEAR) {
                return period.contains(String.valueOf(now.getYear()));
            }
        }
        return false;
    }

    private boolean matchesPenaltyTime(@NonNull Penalty penalty) {
        if (activeTimeFilter == FILTER_ALL) {
            return true;
        }
        return matchesMillis(penalty.getDateTimeMillis())
                || matchesMillis(penalty.getPaidTimeMillis());
    }

    private boolean matchesMillis(long millis) {
        if (activeTimeFilter == FILTER_ALL) {
            return true;
        }
        if (millis <= 0L) {
            return false;
        }
        LocalDate date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate();
        return matchesLocalDate(date);
    }

    private boolean matchesIsoDate(@Nullable String isoDate) {
        if (activeTimeFilter == FILTER_ALL) {
            return true;
        }
        if (TextUtils.isEmpty(isoDate)) {
            return false;
        }
        try {
            return matchesLocalDate(LocalDate.parse(isoDate.trim()));
        } catch (DateTimeParseException ex) {
            return false;
        }
    }

    private boolean matchesVnDate(@Nullable String vnDate) {
        if (activeTimeFilter == FILTER_ALL) {
            return true;
        }
        if (TextUtils.isEmpty(vnDate)) {
            return false;
        }
        try {
            return matchesLocalDate(LocalDate.parse(vnDate.trim(), VN_DATE_FMT));
        } catch (DateTimeParseException ex) {
            return false;
        }
    }

    private boolean matchesLocalDate(@NonNull LocalDate date) {
        LocalDate today = LocalDate.now();
        switch (activeTimeFilter) {
            case FILTER_TODAY:
                return date.equals(today);
            case FILTER_MONTH:
                return YearMonth.from(date).equals(YearMonth.from(today));
            case FILTER_YEAR:
                return date.getYear() == today.getYear();
            case FILTER_CUSTOM_DATE:
                return customFilterDate != null && date.equals(customFilterDate);
            case FILTER_ALL:
            default:
                return true;
        }
    }

    private void renderDonutChart(double collected, double unpaid) {
        PieChart donut = binding.chartFinanceDonut;
        double total = collected + unpaid;
        int pct = total > 0 ? (int) Math.round((collected * 100.0) / total) : 0;

        List<PieEntry> entries = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        if (total <= 0) {
            entries.add(new PieEntry(1f));
            colors.add(ContextCompat.getColor(requireContext(), R.color.border_subtle));
        } else {
            if (collected > 0) {
                entries.add(new PieEntry((float) collected));
                colors.add(ContextCompat.getColor(requireContext(), R.color.primary_blue));
            }
            if (unpaid > 0) {
                entries.add(new PieEntry((float) unpaid));
                colors.add(ContextCompat.getColor(requireContext(), R.color.error_text));
            }
        }

        PieDataSet dataSet = new PieDataSet(entries, "");
        dataSet.setColors(colors);
        dataSet.setSliceSpace(entries.size() > 1 ? 2.5f : 0f);
        dataSet.setDrawValues(false);

        donut.setData(new PieData(dataSet));
        donut.setCenterText(buildDonutCenterText(pct + "%\nĐã thu", pct + "%"));

        if (!chartsAnimated) {
            donut.animateY(650, Easing.EaseInOutCubic);
        } else {
            donut.invalidate();
        }
    }

    private void renderCategoryBarChart(double room, double electric, double water,
                                        double service, double internet, double penalty) {
        BarChart bar = binding.chartFinanceCategory;
        float[] values = {
                (float) room, (float) electric, (float) water,
                (float) service, (float) internet, (float) penalty
        };

        List<BarEntry> entries = new ArrayList<>();
        List<Integer> barColors = new ArrayList<>();
        int blue = ContextCompat.getColor(requireContext(), R.color.primary_blue);
        int red = ContextCompat.getColor(requireContext(), R.color.error_text);

        for (int i = 0; i < values.length; i++) {
            entries.add(new BarEntry(i, values[i]));
            barColors.add(i == values.length - 1 ? red : blue);
        }

        BarDataSet dataSet = new BarDataSet(entries, "");
        dataSet.setColors(barColors);
        dataSet.setValueTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
        dataSet.setValueTextSize(10f);
        dataSet.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                return value > 0f ? formatCompactMoney(value) : "";
            }
        });

        BarData data = new BarData(dataSet);
        data.setBarWidth(0.46f);
        bar.setData(data);

        if (!chartsAnimated) {
            chartsAnimated = true;
            bar.animateY(650, Easing.EaseOutCubic);
        } else {
            bar.invalidate();
        }
    }

    @NonNull
    private SpannableString buildDonutCenterText(@NonNull String full, @NonNull String topLine) {
        SpannableString span = new SpannableString(full);
        int split = topLine.length();
        span.setSpan(new StyleSpan(Typeface.BOLD), 0, split, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        span.setSpan(new RelativeSizeSpan(1.35f), 0, split, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        span.setSpan(
                new ForegroundColorSpan(ContextCompat.getColor(requireContext(), R.color.text_primary)),
                0, split, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        span.setSpan(new RelativeSizeSpan(0.75f), split, full.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        span.setSpan(
                new ForegroundColorSpan(ContextCompat.getColor(requireContext(), R.color.text_muted)),
                split, full.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return span;
    }

    @NonNull
    private String formatCompactMoney(float amount) {
        if (amount >= 1_000_000f) {
            float millions = amount / 1_000_000f;
            if (millions == (long) millions) {
                return String.format(Locale.forLanguageTag("vi-VN"), "%dtr", (long) millions);
            }
            return String.format(Locale.forLanguageTag("vi-VN"), "%.1ftr", millions);
        }
        if (amount >= 1_000f) {
            return Math.round(amount / 1_000f) + "k";
        }
        return String.valueOf(Math.round(amount));
    }

    private int alertColor(int count) {
        return ContextCompat.getColor(
                requireContext(),
                count > 0 ? R.color.error_text : R.color.text_primary
        );
    }

    private void loadMetrics() {
        residenceViewModel.loadRooms(null, null, false);
        residenceViewModel.loadStudents(null, null);
        residenceViewModel.loadVehicles(null, null);
        financeViewModel.loadFees((String) null, null);
        financeViewModel.loadPenalties((String) null, null);
        bookingViewModel.loadFacilities(null, null, null);
        bookingViewModel.loadGuestBookings(null, null);

        SessionManager session = SessionManager.getInstance();
        String role = session.getRole();
        if (Constants.ROLE_MAINTENANCE.equals(role)) {
            String staffId = !TextUtils.isEmpty(session.getProfileId())
                    ? session.getProfileId()
                    : session.getUid();
            opsViewModel.loadComplaints(null, staffId, null);
        } else {
            opsViewModel.loadComplaints(null, null, null);
        }
    }

    private void openRooms() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openRooms();
        }
    }

    private void openStudents() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openStudents();
        }
    }

    private void openFinance(int tab) {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openFinance(tab);
        }
    }

    private void openComplaints() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openComplaints();
        }
    }

    private void openUtility() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openUtility();
        }
    }

    private void openVehicles() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openVehicles();
        }
    }

    private void openStaffDirectory() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openStaffDirectory();
        }
    }

    @NonNull
    private String formatRoleLabel(@Nullable String role) {
        if (Constants.ROLE_ADMIN.equals(role)) {
            return "Quản trị viên";
        }
        if (Constants.ROLE_SUPERVISOR.equals(role)) {
            return "Giám sát viên";
        }
        if (Constants.ROLE_WARDEN.equals(role)) {
            return "Quản lý tòa";
        }
        if (Constants.ROLE_MAINTENANCE.equals(role)) {
            return "Bảo trì";
        }
        return "Nhân sự KTX";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        presetFilterTabs = null;
        binding = null;
    }
}
