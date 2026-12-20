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
import com.app.dormitory.databinding.FinFragmentPenaltyListBinding;
import com.app.dormitory.feature.finance.ui.adapter.PenaltyAdapter;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.model.Penalty;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class PenaltyListFragment extends Fragment {

    private static final int FILTER_ALL = 0;
    private static final int FILTER_UNPAID = 1;
    private static final int FILTER_PAID = 2;
    private static final int FILTER_WAIVED = 3;

    private FinFragmentPenaltyListBinding binding;
    private FinanceViewModel viewModel;
    private PenaltyAdapter adapter;
    private TextView[] filterPills;

    private static final DateTimeFormatter DISPLAY_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private int activeFilter = FILTER_ALL;
    private String searchKeyword = "";
    @Nullable
    private LocalDate selectedDate = null;
    @NonNull
    private List<Penalty> latestPenalties = Collections.emptyList();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FinFragmentPenaltyListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(FinanceViewModel.class);

        String role = SessionManager.getInstance().getRole();
        boolean isStudent = Constants.ROLE_STUDENT.equals(role);
        adapter = new PenaltyAdapter(
                !isStudent,
                penalty -> {
                    Intent intent = new Intent(requireContext(), PenaltyDetailActivity.class);
                    intent.putExtra(PenaltyDetailActivity.EXTRA_PENALTY_ID, penalty.getPenaltyId());
                    startActivity(intent);
                }
        );
        binding.rvPenalties.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvPenalties.setAdapter(adapter);

        binding.containerPenaltySearch.setVisibility(isStudent ? View.GONE : View.VISIBLE);

        boolean canImpose = Constants.ROLE_ADMIN.equals(role)
                || Constants.ROLE_SUPERVISOR.equals(role)
                || Constants.ROLE_WARDEN.equals(role);
        if (canImpose) {
            binding.fabCreatePenalty.setVisibility(View.VISIBLE);
            binding.fabCreatePenalty.setOnClickListener(v ->
                    startActivity(new Intent(requireContext(), CreatePenaltyActivity.class)));
        } else {
            binding.fabCreatePenalty.setVisibility(View.GONE);
        }

        binding.etSearchPenalty.addTextChangedListener(new TextWatcher() {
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

        binding.btnPenaltyFilterDate.setOnClickListener(v -> openDatePicker());
        binding.btnPenaltyClearDate.setOnClickListener(v -> {
            selectedDate = null;
            updateDateFilterUi();
            applyFiltersAndRender();
        });
        updateDateFilterUi();

        filterPills = new TextView[]{
                binding.pillPenaltyAll,
                binding.pillPenaltyUnpaid,
                binding.pillPenaltyPaid,
                binding.pillPenaltyWaived
        };
        for (int i = 0; i < filterPills.length; i++) {
            final int filterIndex = i;
            filterPills[i].setOnClickListener(v -> selectFilter(filterIndex));
        }
        selectFilter(activeFilter);

        observePenalties();
        reloadPenalties();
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

    private void reloadPenalties() {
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
        viewModel.loadPenalties(studentIds, null);
    }

    private void observePenalties() {
        viewModel.getPenaltiesState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbPenaltiesLoading.setVisibility(View.VISIBLE);
                binding.tvPenaltiesEmpty.setVisibility(View.GONE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbPenaltiesLoading.setVisibility(View.GONE);
                binding.tvPenaltiesEmpty.setText(R.string.fin_empty_penalties);
                latestPenalties = resource.getData() != null
                        ? resource.getData() : Collections.emptyList();
                applyFiltersAndRender();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbPenaltiesLoading.setVisibility(View.GONE);
                applyFiltersAndRender();
                String msg = FormatUtils.mapError(
                        resource.getMessage(), "Lỗi tải danh sách khoản phạt.");
                binding.tvPenaltiesEmpty.setText(msg);
                binding.tvPenaltiesEmpty.setVisibility(View.VISIBLE);
                Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void applyFiltersAndRender() {
        if (binding == null) {
            return;
        }
        List<Penalty> filtered = new ArrayList<>();
        double unpaidSum = 0;
        int unpaidCount = 0;

        for (Penalty penalty : latestPenalties) {
            if (!matchesKeyword(penalty) || !matchesDate(penalty)) {
                continue;
            }
            if (Constants.STATUS_UNPAID.equals(penalty.getStatus())) {
                unpaidSum += penalty.getAmount();
                unpaidCount++;
            }
            if (matchesFilter(penalty)) {
                filtered.add(penalty);
            }
        }

        binding.tvPenaltyStatUnpaidAmount.setText(FormatUtils.formatCurrency(unpaidSum));
        binding.tvPenaltyStatUnpaidCount.setText(unpaidCount > 0 ? unpaidCount + " chưa nộp" : "Không có nợ");

        adapter.submitList(filtered);
        binding.tvPenaltiesEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private boolean matchesFilter(@NonNull Penalty penalty) {
        switch (activeFilter) {
            case FILTER_UNPAID:
                return Constants.STATUS_UNPAID.equals(penalty.getStatus());
            case FILTER_PAID:
                return Constants.STATUS_PAID.equals(penalty.getStatus());
            case FILTER_WAIVED:
                return Constants.STATUS_WAIVED.equals(penalty.getStatus());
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
            binding.tvPenaltyFilterDate.setText("Ngày: " + DISPLAY_DATE_FMT.format(selectedDate));
            binding.tvPenaltyFilterDate.setTextColor(activeColor);
            binding.tvPenaltyFilterDate.setTypeface(null, Typeface.BOLD);
            ImageViewCompat.setImageTintList(binding.ivPenaltyFilterDate, ColorStateList.valueOf(activeColor));
            binding.btnPenaltyClearDate.setVisibility(View.VISIBLE);
        } else {
            int mutedColor = ContextCompat.getColor(requireContext(), R.color.text_muted);
            binding.tvPenaltyFilterDate.setText(R.string.fin_filter_date_default);
            binding.tvPenaltyFilterDate.setTextColor(mutedColor);
            binding.tvPenaltyFilterDate.setTypeface(null, Typeface.NORMAL);
            ImageViewCompat.setImageTintList(binding.ivPenaltyFilterDate, ColorStateList.valueOf(mutedColor));
            binding.btnPenaltyClearDate.setVisibility(View.GONE);
        }
    }

    private boolean matchesDate(@NonNull Penalty penalty) {
        if (selectedDate == null) {
            return true;
        }
        ZoneId zone = ZoneId.systemDefault();
        return isSameLocalDate(penalty.getDateTimeMillis(), selectedDate, zone)
                || isSameLocalDate(penalty.getPaidTimeMillis(), selectedDate, zone);
    }

    private boolean isSameLocalDate(long millis, @NonNull LocalDate target, @NonNull ZoneId zone) {
        if (millis <= 0L) {
            return false;
        }
        return Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().equals(target);
    }

    private boolean matchesKeyword(@NonNull Penalty penalty) {
        if (TextUtils.isEmpty(searchKeyword)) {
            return true;
        }
        return containsLower(penalty.getStudentName(), searchKeyword)
                || containsLower(penalty.getStudentId(), searchKeyword)
                || containsLower(penalty.getDescription(), searchKeyword)
                || containsLower(penalty.getReceiptNo(), searchKeyword);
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
