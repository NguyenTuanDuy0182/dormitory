package com.app.dormitory.feature.finance.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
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
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.FinFragmentFeeListBinding;
import com.app.dormitory.feature.finance.ui.adapter.FeeAdapter;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.model.Fee;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class FeeListFragment extends Fragment {

    private FinFragmentFeeListBinding binding;
    private FinanceViewModel viewModel;
    private FeeAdapter adapter;

    @Nullable
    private String selectedStatus = null;
    private boolean filterOverdueOnly = false;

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

        if (Constants.ROLE_ADMIN.equals(SessionManager.getInstance().getRole())) {
            binding.fabCreateFee.setVisibility(View.VISIBLE);
            binding.fabCreateFee.setOnClickListener(v ->
                    startActivity(new Intent(requireContext(), CreateFeeActivity.class)));
        } else {
            binding.fabCreateFee.setVisibility(View.GONE);
        }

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
                List<Fee> raw = resource.getData() != null
                        ? resource.getData() : Collections.emptyList();
                List<Fee> display = raw;
                if (filterOverdueOnly) {
                    display = new ArrayList<>();
                    for (Fee fee : raw) {
                        if (fee.isOverdue()) {
                            display.add(fee);
                        }
                    }
                }
                adapter.submitList(display);
                binding.tvFeesEmpty.setVisibility(display.isEmpty() ? View.VISIBLE : View.GONE);
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbFeesLoading.setVisibility(View.GONE);
                String msg = Constants.ERR_FAILED_PRECONDITION.equals(resource.getMessage())
                        ? "Thiếu Composite Index Firestore (studentId + status + dueDate)."
                        : (resource.getMessage() != null ? resource.getMessage() : "Lỗi tải danh sách phí.");
                Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
