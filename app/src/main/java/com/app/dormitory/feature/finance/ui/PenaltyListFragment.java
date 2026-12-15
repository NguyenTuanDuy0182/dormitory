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
import com.app.dormitory.databinding.FinFragmentPenaltyListBinding;
import com.app.dormitory.feature.finance.ui.adapter.PenaltyAdapter;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.model.Penalty;

import java.util.Collections;
import java.util.List;

public class PenaltyListFragment extends Fragment {

    private FinFragmentPenaltyListBinding binding;
    private FinanceViewModel viewModel;
    private PenaltyAdapter adapter;

    @Nullable
    private String selectedStatus = null;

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

        adapter = new PenaltyAdapter(penalty -> {
            Intent intent = new Intent(requireContext(), PenaltyDetailActivity.class);
            intent.putExtra(PenaltyDetailActivity.EXTRA_PENALTY_ID, penalty.getPenaltyId());
            startActivity(intent);
        });
        binding.rvPenalties.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvPenalties.setAdapter(adapter);

        String role = SessionManager.getInstance().getRole();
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

        binding.chipGroupPenaltyStatus.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            if (id == R.id.chip_penalty_unpaid) {
                selectedStatus = Constants.STATUS_UNPAID;
            } else if (id == R.id.chip_penalty_paid) {
                selectedStatus = Constants.STATUS_PAID;
            } else if (id == R.id.chip_penalty_waived) {
                selectedStatus = Constants.STATUS_WAIVED;
            } else {
                selectedStatus = null;
            }
            reloadPenalties();
        });

        observePenalties();
        reloadPenalties();
    }

    private void reloadPenalties() {
        SessionManager session = SessionManager.getInstance();
        String studentId = null;
        if (Constants.ROLE_STUDENT.equals(session.getRole())) {
            studentId = !TextUtils.isEmpty(session.getProfileId())
                    ? session.getProfileId() : session.getUid();
        }
        viewModel.loadPenalties(studentId, selectedStatus);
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
                List<Penalty> list = resource.getData() != null
                        ? resource.getData() : Collections.emptyList();
                adapter.submitList(list);
                binding.tvPenaltiesEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbPenaltiesLoading.setVisibility(View.GONE);
                String msg = Constants.ERR_FAILED_PRECONDITION.equals(resource.getMessage())
                        ? "Thiếu Composite Index Firestore (studentId + status + date)."
                        : (resource.getMessage() != null ? resource.getMessage() : "Lỗi tải danh sách phạt.");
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
