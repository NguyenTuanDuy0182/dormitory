package com.app.dormitory.feature.ops.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.app.dormitory.MainActivity;
import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.OpsFragmentStaffDirectoryBinding;
import com.app.dormitory.feature.ops.ui.adapter.StaffAdapter;
import com.app.dormitory.feature.ops.viewmodel.OpsViewModel;
import com.app.dormitory.model.StaffMember;
import com.google.android.material.tabs.TabLayout;

import java.util.Collections;
import java.util.List;

public class StaffDirectoryFragment extends Fragment {

    private static final String[] ROLE_TABS = {
            Constants.ROLE_ADMIN,
            Constants.ROLE_SUPERVISOR,
            Constants.ROLE_WARDEN,
            Constants.ROLE_MAINTENANCE,
            Constants.ROLE_HMC
    };

    private OpsFragmentStaffDirectoryBinding binding;
    private OpsViewModel opsViewModel;
    private StaffAdapter adapter;

    private String selectedRole = Constants.ROLE_ADMIN;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = OpsFragmentStaffDirectoryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        opsViewModel = new ViewModelProvider(this).get(OpsViewModel.class);

        binding.btnBackStaff.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_HOME);
            }
        });

        adapter = new StaffAdapter();
        binding.rvStaff.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvStaff.setAdapter(adapter);

        for (String role : ROLE_TABS) {
            binding.tabLayoutRoles.addTab(
                    binding.tabLayoutRoles.newTab().setText(StaffAdapter.formatRole(role)));
        }

        binding.tabLayoutRoles.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                selectedRole = ROLE_TABS[tab.getPosition()];
                reloadList();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });

        binding.btnApplyAreaFilter.setOnClickListener(v -> reloadList());
        binding.etAreaFilter.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                reloadList();
                return true;
            }
            return false;
        });

        String myRole = SessionManager.getInstance().getRole();
        boolean canAdd = Constants.ROLE_ADMIN.equals(myRole)
                || Constants.ROLE_SUPERVISOR.equals(myRole)
                || Constants.ROLE_WARDEN.equals(myRole);
        if (canAdd) {
            binding.fabAddStaff.setVisibility(View.VISIBLE);
            binding.fabAddStaff.setOnClickListener(v -> {
                Intent intent = new Intent(requireContext(), AddStaffActivity.class);
                intent.putExtra(AddStaffActivity.EXTRA_INITIAL_ROLE, selectedRole);
                startActivity(intent);
            });
        } else {
            binding.fabAddStaff.setVisibility(View.GONE);
        }

        observeStaffList();
        reloadList();
    }

    private void reloadList() {
        String area = binding.etAreaFilter.getText() == null
                ? null
                : binding.etAreaFilter.getText().toString().trim();
        if (area != null && area.isEmpty()) {
            area = null;
        }
        opsViewModel.loadStaffOrHmc(selectedRole, area);
    }

    private void observeStaffList() {
        opsViewModel.getStaffListState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbStaffLoading.setVisibility(View.VISIBLE);
                binding.tvStaffEmpty.setVisibility(View.GONE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbStaffLoading.setVisibility(View.GONE);
                List<StaffMember> list = resource.getData() != null ? resource.getData() : Collections.emptyList();
                adapter.submitList(list);
                binding.tvStaffEmpty.setText(R.string.ops_empty_staff);
                binding.tvStaffEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbStaffLoading.setVisibility(View.GONE);
                binding.tvStaffEmpty.setVisibility(View.VISIBLE);
                String msg = mapError(resource.getMessage());
                binding.tvStaffEmpty.setText(msg);
                Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
            }
        });
    }

    private String mapError(@Nullable String code) {
        if (Constants.ERR_FAILED_PRECONDITION.equals(code)) {
            return "Thiếu Composite Index trên Firestore (role + dormitoryAssigned).";
        }
        if (Constants.ERR_INVALID_ROLE_FILTER.equals(code)) {
            return "Bộ lọc vai trò không hợp lệ.";
        }
        return code != null ? code : getString(R.string.common_error_network);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
