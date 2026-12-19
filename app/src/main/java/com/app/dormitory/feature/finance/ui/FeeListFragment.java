package com.app.dormitory.feature.finance.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class FeeListFragment extends Fragment {

    private FinFragmentFeeListBinding binding;
    private FinanceViewModel viewModel;
    private FeeAdapter adapter;

    @Nullable
    private String selectedStatus = null;
    private boolean filterOverdueOnly = false;
    private String searchKeyword = "";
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

        adapter = new FeeAdapter(fee -> {
            Intent intent = new Intent(requireContext(), FeeDetailActivity.class);
            intent.putExtra(FeeDetailActivity.EXTRA_FEE_ID, fee.getFeeId());
            startActivity(intent);
        });
        binding.rvFees.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvFees.setAdapter(adapter);

        String role = SessionManager.getInstance().getRole();
        boolean isStudent = Constants.ROLE_STUDENT.equals(role);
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

        binding.chipGroupFeeStatus.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            filterOverdueOnly = false;
            if (id == R.id.chip_fee_unpaid) {
                selectedStatus = Constants.STATUS_UNPAID;
            } else if (id == R.id.chip_fee_overdue) {
                selectedStatus = null;
                filterOverdueOnly = true;
            } else if (id == R.id.chip_fee_pending_verify) {
                selectedStatus = Constants.STATUS_PENDING_VERIFY;
            } else if (id == R.id.chip_fee_paid) {
                selectedStatus = Constants.STATUS_PAID;
            } else {
                selectedStatus = null;
            }
            reloadFees();
        });

        observeFees();
        reloadFees();
    }

    private void reloadFees() {
        SessionManager session = SessionManager.getInstance();
        String studentId = null;
        if (Constants.ROLE_STUDENT.equals(session.getRole())) {
            studentId = !TextUtils.isEmpty(session.getProfileId())
                    ? session.getProfileId() : session.getUid();
        }
        viewModel.loadFees(studentId, selectedStatus);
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
                latestFees = resource.getData() != null
                        ? resource.getData() : Collections.emptyList();
                applyFiltersAndRender();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbFeesLoading.setVisibility(View.GONE);
                String msg = FormatUtils.mapError(
                        resource.getMessage(), "Lỗi tải danh sách phí.");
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
        double paidSum = 0;
        int paidCount = 0;

        for (Fee fee : latestFees) {
            if (filterOverdueOnly && !fee.isOverdue()) {
                continue;
            }
            if (!matchesKeyword(fee)) {
                continue;
            }
            filtered.add(fee);
            if (Constants.STATUS_PAID.equals(fee.getStatus())) {
                paidSum += fee.getAmount();
                paidCount++;
            } else {
                unpaidSum += fee.getAmount();
                unpaidCount++;
            }
        }

        binding.tvFeeStatUnpaidAmount.setText(FormatUtils.formatCompactCurrency(unpaidSum));
        binding.tvFeeStatUnpaidCount.setText(
                getString(R.string.fin_stat_unpaid_label) + " (" + unpaidCount + ")");
        binding.tvFeeStatPaidAmount.setText(FormatUtils.formatCompactCurrency(paidSum));
        binding.tvFeeStatPaidCount.setText(
                getString(R.string.fin_stat_paid_label) + " (" + paidCount + ")");

        adapter.submitList(filtered);
        binding.tvFeesEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private boolean matchesKeyword(@NonNull Fee fee) {
        if (TextUtils.isEmpty(searchKeyword)) {
            return true;
        }
        return containsLower(fee.getStudentName(), searchKeyword)
                || containsLower(fee.getStudentId(), searchKeyword)
                || containsLower(fee.getTxRef(), searchKeyword);
    }

    private boolean containsLower(@Nullable String value, @NonNull String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
