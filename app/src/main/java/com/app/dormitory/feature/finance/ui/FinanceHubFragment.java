package com.app.dormitory.feature.finance.ui;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.app.dormitory.MainActivity;
import com.app.dormitory.R;
import com.app.dormitory.databinding.FinFragmentHubBinding;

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

        binding.tabBoxFees.setOnClickListener(v -> {
            if (currentTab != TAB_FEES) {
                selectChildTab(TAB_FEES);
            }
        });
        binding.tabBoxPenalties.setOnClickListener(v -> {
            if (currentTab != TAB_PENALTIES) {
                selectChildTab(TAB_PENALTIES);
            }
        });

        applyTabUi(currentTab);
        switchChildTab(currentTab);
    }

    public void selectChildTab(int tabIndex) {
        currentTab = tabIndex == TAB_PENALTIES ? TAB_PENALTIES : TAB_FEES;
        if (binding == null) {
            return;
        }
        applyTabUi(currentTab);
        switchChildTab(currentTab);
    }

    private void applyTabUi(int index) {
        int activeColor = ContextCompat.getColor(requireContext(), R.color.primary_blue);
        int inactiveColor = ContextCompat.getColor(requireContext(), R.color.text_muted);
        int transparent = ContextCompat.getColor(requireContext(), android.R.color.transparent);
        boolean isPenalties = index == TAB_PENALTIES;

        binding.tabFinanceFees.setTextColor(isPenalties ? inactiveColor : activeColor);
        binding.tabFinanceFees.setTypeface(null, isPenalties ? Typeface.NORMAL : Typeface.BOLD);
        binding.indicatorFinanceFees.setBackgroundColor(isPenalties ? transparent : activeColor);

        binding.tabFinancePenalties.setTextColor(isPenalties ? activeColor : inactiveColor);
        binding.tabFinancePenalties.setTypeface(null, isPenalties ? Typeface.BOLD : Typeface.NORMAL);
        binding.indicatorFinancePenalties.setBackgroundColor(isPenalties ? activeColor : transparent);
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
