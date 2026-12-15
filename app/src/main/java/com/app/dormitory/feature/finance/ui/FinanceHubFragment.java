package com.app.dormitory.feature.finance.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.app.dormitory.MainActivity;
import com.app.dormitory.R;
import com.app.dormitory.databinding.FinFragmentHubBinding;
import com.google.android.material.tabs.TabLayout;

public class FinanceHubFragment extends Fragment {

    public static final int TAB_FEES = 0;
    public static final int TAB_PENALTIES = 1;

    private FinFragmentHubBinding binding;
    private int currentTab = TAB_FEES;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FinFragmentHubBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnBackFinanceHub.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_HOME);
            }
        });

        binding.tabFinanceHub.addTab(
                binding.tabFinanceHub.newTab().setText(R.string.fin_tab_fees));
        binding.tabFinanceHub.addTab(
                binding.tabFinanceHub.newTab().setText(R.string.fin_tab_penalties));

        binding.tabFinanceHub.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                switchChildTab(tab.getPosition());
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });

        switchChildTab(currentTab);
    }

    public void selectChildTab(int tabIndex) {
        currentTab = tabIndex;
        if (binding == null) {
            return;
        }
        TabLayout.Tab tab = binding.tabFinanceHub.getTabAt(tabIndex);
        if (tab != null) {
            tab.select();
        }
        switchChildTab(tabIndex);
    }

    private void switchChildTab(int index) {
        currentTab = index;
        Fragment child = index == TAB_PENALTIES ? new PenaltyListFragment() : new FeeListFragment();
        getChildFragmentManager().beginTransaction()
                .replace(R.id.container_finance_hub, child)
                .commit();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
