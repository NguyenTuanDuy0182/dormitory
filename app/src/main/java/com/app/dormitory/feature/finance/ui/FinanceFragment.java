package com.app.dormitory.feature.finance.ui;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.app.dormitory.MainActivity;
import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.FinFragmentFinanceBinding;
import com.app.dormitory.feature.finance.ui.adapter.FeeAdapter;
import com.app.dormitory.feature.finance.ui.adapter.PenaltyAdapter;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.model.Fee;
import com.app.dormitory.model.Penalty;

import java.util.Collections;
import java.util.List;

public class FinanceFragment extends Fragment {

    private FinFragmentFinanceBinding binding;
    private FinanceViewModel financeViewModel;
    private FeeAdapter feeAdapter;
    private PenaltyAdapter penaltyAdapter;

    private boolean isFeesTab = true;
    @Nullable
    private String selectedStatus = null;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FinFragmentFinanceBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        financeViewModel = new ViewModelProvider(this).get(FinanceViewModel.class);

        binding.btnBackFinance.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_HOME);
            }
        });

        feeAdapter = new FeeAdapter(fee -> {
            Intent intent = new Intent(requireContext(), FeeDetailActivity.class);
            intent.putExtra(FeeDetailActivity.EXTRA_FEE_ID, fee.getFeeId());
            startActivity(intent);
        });

        penaltyAdapter = new PenaltyAdapter(penalty -> {
            Intent intent = new Intent(requireContext(), PenaltyDetailActivity.class);
            intent.putExtra(PenaltyDetailActivity.EXTRA_PENALTY_ID, penalty.getPenaltyId());
            startActivity(intent);
        });

        binding.rvFinance.setLayoutManager(new LinearLayoutManager(requireContext()));

        binding.tabFees.setOnClickListener(v -> switchMode(true));
        binding.tabPenalties.setOnClickListener(v -> switchMode(false));

        binding.fabFinanceAdd.setOnClickListener(v -> {
            if (isFeesTab) {
                startActivity(new Intent(requireContext(), CreateFeeActivity.class));
            } else {
                startActivity(new Intent(requireContext(), CreatePenaltyActivity.class));
            }
        });

        binding.chipGroupFinStatus.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            if (id == R.id.chip_fin_unpaid) {
                selectedStatus = Constants.STATUS_UNPAID;
            } else if (id == R.id.chip_fin_pending_verify) {
                selectedStatus = Constants.STATUS_PENDING_VERIFY;
            } else if (id == R.id.chip_fin_paid) {
                selectedStatus = Constants.STATUS_PAID;
            } else if (id == R.id.chip_fin_waived) {
                selectedStatus = Constants.STATUS_WAIVED;
            } else {
                selectedStatus = null;
            }
            loadActiveList();
        });

        observeViewModel();
        switchMode(true);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void switchMode(boolean feesMode) {
        isFeesTab = feesMode;
        selectedStatus = null;

        int activeColor = ContextCompat.getColor(requireContext(), R.color.primary_blue);
        int mutedColor = ContextCompat.getColor(requireContext(), R.color.text_muted);

        binding.tabFees.setBackgroundResource(feesMode ? R.drawable.bg_segment_active : 0);
        binding.tabFees.setTextColor(feesMode ? activeColor : mutedColor);
        binding.tabFees.setTypeface(null, feesMode ? Typeface.BOLD : Typeface.NORMAL);

        binding.tabPenalties.setBackgroundResource(!feesMode ? R.drawable.bg_segment_active : 0);
        binding.tabPenalties.setTextColor(!feesMode ? activeColor : mutedColor);
        binding.tabPenalties.setTypeface(null, !feesMode ? Typeface.BOLD : Typeface.NORMAL);

        binding.chipFinPendingVerify.setVisibility(feesMode ? View.VISIBLE : View.GONE);
        binding.chipFinWaived.setVisibility(feesMode ? View.GONE : View.VISIBLE);
        if (binding.chipGroupFinStatus.getCheckedChipId() != R.id.chip_fin_all) {
            binding.chipFinAll.setChecked(true);
        }

        binding.rvFinance.setAdapter(feesMode ? feeAdapter : penaltyAdapter);
        updateFabVisibility();
        loadActiveList();
    }

    private void updateFabVisibility() {
        String role = SessionManager.getInstance().getRole();
        if (isFeesTab) {
            boolean isAdmin = Constants.ROLE_ADMIN.equals(role);
            binding.fabFinanceAdd.setVisibility(isAdmin ? View.VISIBLE : View.GONE);
            binding.fabFinanceAdd.setText(R.string.fin_btn_create_fee);
        } else {
            boolean canImpose = Constants.ROLE_ADMIN.equals(role)
                    || Constants.ROLE_WARDEN.equals(role)
                    || Constants.ROLE_SUPERVISOR.equals(role);
            binding.fabFinanceAdd.setVisibility(canImpose ? View.VISIBLE : View.GONE);
            binding.fabFinanceAdd.setText(R.string.fin_btn_create_penalty);
        }
    }

    private void loadActiveList() {
        SessionManager session = SessionManager.getInstance();
        String studentFilter = Constants.ROLE_STUDENT.equals(session.getRole())
                ? (session.getUid() != null ? session.getUid() : session.getProfileId())
                : null;
        if (isFeesTab) {
            financeViewModel.loadFees(studentFilter, selectedStatus);
        } else {
            financeViewModel.loadPenalties(studentFilter, selectedStatus);
        }
    }

    private void observeViewModel() {
        financeViewModel.getFeesState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null || !isFeesTab) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbFinanceLoading.setVisibility(View.VISIBLE);
                binding.tvFinanceEmpty.setVisibility(View.GONE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbFinanceLoading.setVisibility(View.GONE);
                List<Fee> data = resource.getData() != null ? resource.getData() : Collections.emptyList();
                feeAdapter.submitList(data);
                binding.tvFinanceEmpty.setText(R.string.fin_empty_fees);
                binding.tvFinanceEmpty.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
            } else {
                binding.pbFinanceLoading.setVisibility(View.GONE);
                feeAdapter.submitList(Collections.emptyList());
                binding.tvFinanceEmpty.setText(R.string.fin_empty_fees);
                binding.tvFinanceEmpty.setVisibility(View.VISIBLE);
                Toast.makeText(
                        requireContext(),
                        FinanceFormatHelper.mapFinanceError(resource.getMessage(), "Không thể tải danh sách hóa đơn."),
                        Toast.LENGTH_SHORT
                ).show();
            }
        });

        financeViewModel.getPenaltiesState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null || isFeesTab) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbFinanceLoading.setVisibility(View.VISIBLE);
                binding.tvFinanceEmpty.setVisibility(View.GONE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbFinanceLoading.setVisibility(View.GONE);
                List<Penalty> data = resource.getData() != null ? resource.getData() : Collections.emptyList();
                penaltyAdapter.submitList(data);
                binding.tvFinanceEmpty.setText(R.string.fin_empty_penalties);
                binding.tvFinanceEmpty.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
            } else {
                binding.pbFinanceLoading.setVisibility(View.GONE);
                penaltyAdapter.submitList(Collections.emptyList());
                binding.tvFinanceEmpty.setText(R.string.fin_empty_penalties);
                binding.tvFinanceEmpty.setVisibility(View.VISIBLE);
                Toast.makeText(
                        requireContext(),
                        FinanceFormatHelper.mapFinanceError(resource.getMessage(), "Không thể tải danh sách khoản phạt."),
                        Toast.LENGTH_SHORT
                ).show();
            }
        });
    }
}
