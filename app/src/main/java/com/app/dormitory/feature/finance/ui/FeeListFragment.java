package com.app.dormitory.feature.finance.ui;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.FormatUtils;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.FinFragmentFeeListBinding;
import com.app.dormitory.feature.finance.ui.adapter.FeeAdapter;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.model.Fee;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class FeeListFragment extends Fragment {

    private static final int FILTER_ALL = 0;
    private static final int FILTER_UNPAID = 1;
    private static final int FILTER_PENDING_VERIFY = 2;
    private static final int FILTER_PAID = 3;

    private FinFragmentFeeListBinding binding;
    private FinanceViewModel viewModel;
    private FeeAdapter adapter;
    private TextView[] filterPills;

    private static final DateTimeFormatter DISPLAY_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private int activeFilter = FILTER_ALL;
    private String searchKeyword = "";
    @Nullable
    private LocalDate selectedDate = null;
    @NonNull
    private List<Fee> latestFees = Collections.emptyList();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FinFragmentFeeListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(FinanceViewModel.class);

        String role = SessionManager.getInstance().getRole();
        boolean isStudent = Constants.ROLE_STUDENT.equals(role);
        adapter = new FeeAdapter(
                !isStudent,
                fee -> {
                    Intent intent = new Intent(requireContext(), FeeDetailActivity.class);
                    intent.putExtra(FeeDetailActivity.EXTRA_FEE_ID, fee.getFeeId());
                    startActivity(intent);
                }
        );
        binding.rvFees.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvFees.setAdapter(adapter);

        binding.containerFeeSearch.setVisibility(isStudent ? View.GONE : View.VISIBLE);

        if (Constants.ROLE_ADMIN.equals(role)) {
            binding.fabCreateFee.setVisibility(View.VISIBLE);
            binding.fabCreateFee.setOnClickListener(v ->
                    startActivity(new Intent(requireContext(), CreateFeeActivity.class)));
        } else {
            binding.fabCreateFee.setVisibility(View.GONE);
        }

        binding.etSearchFee.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchKeyword = s != null ? s.toString().trim().toLowerCase(Locale.ROOT) : "";
                applyFiltersAndRender();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        binding.btnFeeFilterDate.setOnClickListener(v -> openDatePicker());
        binding.btnFeeClearDate.setOnClickListener(v -> {
            selectedDate = null;
            updateDateFilterUi();
            applyFiltersAndRender();
        });
        updateDateFilterUi();

        filterPills = new TextView[]{
                binding.pillFeeAll,
                binding.pillFeeUnpaid,
                binding.pillFeePendingVerify,
                binding.pillFeePaid
        };
        for (int i = 0; i < filterPills.length; i++) {
            final int filterIndex = i;
            filterPills[i].setOnClickListener(v -> selectFilter(filterIndex));
        }
        selectFilter(activeFilter);

        observeFees();
        reloadFees();
    }

    private void selectFilter(int filterIndex) {
        activeFilter = filterIndex;
        if (binding == null || filterPills == null) {
            return;
        }
        int activeColor = ContextCompat.getColor(requireContext(), R.color.primary_blue);
        int inactiveColor = ContextCompat.getColor(requireContext(), R.color.text_muted);
        for (int i = 0; i < filterPills.length; i++) {
            boolean selected = (i == filterIndex);
            filterPills[i].setTextColor(selected ? activeColor : inactiveColor);
            filterPills[i].setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        }
        applyFiltersAndRender();
    }

    private void reloadFees() {
        SessionManager session = SessionManager.getInstance();
        List<String> studentIds = null;
        if (Constants.ROLE_STUDENT.equals(session.getRole())) {
            studentIds = new ArrayList<>();
            if (!TextUtils.isEmpty(session.getProfileId())) {
                studentIds.add(session.getProfileId());
            }
            if (!TextUtils.isEmpty(session.getUid()) && !studentIds.contains(session.getUid())) {
                studentIds.add(session.getUid());
            }
        }
        viewModel.loadFees(studentIds, null);
    }

    private void observeFees() {
        viewModel.getFeesState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbFeesLoading.setVisibility(View.VISIBLE);
                binding.tvFeesEmpty.setVisibility(View.GONE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbFeesLoading.setVisibility(View.GONE);
                binding.tvFeesEmpty.setText(R.string.fin_empty_fees);
                latestFees = resource.getData() != null
                        ? resource.getData() : Collections.emptyList();
                applyFiltersAndRender();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbFeesLoading.setVisibility(View.GONE);
                applyFiltersAndRender();
                String msg = FormatUtils.mapError(
                        resource.getMessage(), "Lỗi tải danh sách hóa đơn.");
                binding.tvFeesEmpty.setText(msg);
                binding.tvFeesEmpty.setVisibility(View.VISIBLE);
                Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void applyFiltersAndRender() {
        if (binding == null) {
            return;
        }
        List<Fee> filtered = new ArrayList<>();
        double unpaidSum = 0;
        int unpaidCount = 0;

        for (Fee fee : latestFees) {
            if (!matchesKeyword(fee) || !matchesDate(fee)) {
                continue;
            }
            if (!Constants.STATUS_PAID.equals(fee.getStatus())) {
                unpaidSum += fee.getAmount();
                unpaidCount++;
            }
            if (matchesFilter(fee)) {
                filtered.add(fee);
            }
        }

        binding.tvFeeStatUnpaidAmount.setText(FormatUtils.formatCurrency(unpaidSum));
        binding.tvFeeStatUnpaidCount.setText(unpaidCount > 0 ? unpaidCount + " chưa nộp" : "Đã hoàn tất");

        adapter.submitList(filtered);
        binding.tvFeesEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private boolean matchesFilter(@NonNull Fee fee) {
        switch (activeFilter) {
            case FILTER_UNPAID:
                return Constants.STATUS_UNPAID.equals(fee.getStatus());
            case FILTER_PENDING_VERIFY:
                return Constants.STATUS_PENDING_VERIFY.equals(fee.getStatus());
            case FILTER_PAID:
                return Constants.STATUS_PAID.equals(fee.getStatus());
            case FILTER_ALL:
            default:
                return true;
        }
    }

    private void openDatePicker() {
        LocalDate initial = selectedDate != null ? selectedDate : LocalDate.now();
        new DatePickerDialog(requireContext(), (view, year, month, dayOfMonth) -> {
            selectedDate = LocalDate.of(year, month + 1, dayOfMonth);
            updateDateFilterUi();
            applyFiltersAndRender();
        }, initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth()).show();
    }

    private void updateDateFilterUi() {
        if (binding == null) {
            return;
        }
        if (selectedDate != null) {
            int activeColor = ContextCompat.getColor(requireContext(), R.color.primary_blue);
            binding.tvFeeFilterDate.setText("Ngày: " + DISPLAY_DATE_FMT.format(selectedDate));
            binding.tvFeeFilterDate.setTextColor(activeColor);
            binding.tvFeeFilterDate.setTypeface(null, Typeface.BOLD);
            ImageViewCompat.setImageTintList(binding.ivFeeFilterDate, ColorStateList.valueOf(activeColor));
            binding.btnFeeClearDate.setVisibility(View.VISIBLE);
        } else {
            int mutedColor = ContextCompat.getColor(requireContext(), R.color.text_muted);
            binding.tvFeeFilterDate.setText(R.string.fin_filter_date_default);
            binding.tvFeeFilterDate.setTextColor(mutedColor);
            binding.tvFeeFilterDate.setTypeface(null, Typeface.NORMAL);
            ImageViewCompat.setImageTintList(binding.ivFeeFilterDate, ColorStateList.valueOf(mutedColor));
            binding.btnFeeClearDate.setVisibility(View.GONE);
        }
    }

    private boolean matchesDate(@NonNull Fee fee) {
        if (selectedDate == null) {
            return true;
        }
        ZoneId zone = ZoneId.systemDefault();
        if (isSameLocalDate(fee.getCreatedTimeMillis(), selectedDate, zone)
                || isSameLocalDate(fee.getSubmittedTimeMillis(), selectedDate, zone)
                || isSameLocalDate(fee.getCollectedTimeMillis(), selectedDate, zone)) {
            return true;
        }
        String formatted = DISPLAY_DATE_FMT.format(selectedDate);
        return formatted.equals(fee.getPeriodStartDate()) || formatted.equals(fee.getPeriodEndDate());
    }

    private boolean isSameLocalDate(long millis, @NonNull LocalDate target, @NonNull ZoneId zone) {
        if (millis <= 0L) {
            return false;
        }
        return Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().equals(target);
    }

    private boolean matchesKeyword(@NonNull Fee fee) {
        if (TextUtils.isEmpty(searchKeyword)) {
            return true;
        }
        return containsLower(fee.getTitle(), searchKeyword)
                || containsLower(fee.getStudentName(), searchKeyword)
                || containsLower(fee.getStudentId(), searchKeyword)
                || containsLower(fee.getTxRef(), searchKeyword);
    }

    private boolean containsLower(@Nullable String value, @NonNull String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        filterPills = null;
        binding = null;
    }
}
