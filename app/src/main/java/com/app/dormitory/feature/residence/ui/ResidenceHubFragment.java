package com.app.dormitory.feature.residence.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.app.dormitory.MainActivity;
import com.app.dormitory.R;
import com.app.dormitory.databinding.ResFragmentHubBinding;
import com.google.android.material.tabs.TabLayout;

public class ResidenceHubFragment extends Fragment {

    private static final String ARG_INITIAL_TAB = "initial_tab";
    public static final int TAB_STUDENTS = 0;
    public static final int TAB_ROOMS = 1;
    public static final int TAB_VEHICLES = 2;

    private ResFragmentHubBinding binding;
    private int currentTab = TAB_STUDENTS;

    public static ResidenceHubFragment newInstance(int initialTab) {
        ResidenceHubFragment fragment = new ResidenceHubFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_INITIAL_TAB, initialTab);
        fragment.setArguments(args);
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = ResFragmentHubBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (getArguments() != null) {
            currentTab = getArguments().getInt(ARG_INITIAL_TAB, TAB_STUDENTS);
        }

        binding.btnBackResidenceHub.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_HOME);
            }
        });

        binding.btnOpenDormMap.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openDormMap();
            }
        });

        binding.tabResidenceHub.addTab(
                binding.tabResidenceHub.newTab().setText(R.string.res_tab_students));
        binding.tabResidenceHub.addTab(
                binding.tabResidenceHub.newTab().setText(R.string.res_tab_rooms));
        binding.tabResidenceHub.addTab(
                binding.tabResidenceHub.newTab().setText(R.string.res_tab_vehicles));

        binding.tabResidenceHub.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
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

        TabLayout.Tab initial = binding.tabResidenceHub.getTabAt(currentTab);
        if (initial != null) {
            initial.select();
        }
        switchChildTab(currentTab);
    }

    public void selectChildTab(int tabIndex) {
        currentTab = tabIndex;
        if (binding == null) {
            return;
        }
        TabLayout.Tab tab = binding.tabResidenceHub.getTabAt(tabIndex);
        if (tab != null) {
            tab.select();
        }
        switchChildTab(tabIndex);
    }

    private void switchChildTab(int index) {
        currentTab = index;
        Fragment child;
        if (index == TAB_ROOMS) {
            child = new RoomListFragment();
        } else if (index == TAB_VEHICLES) {
            child = new VehicleListFragment();
        } else {
            child = new StudentListFragment();
        }
        getChildFragmentManager().beginTransaction()
                .replace(R.id.container_residence_hub, child)
                .commit();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
