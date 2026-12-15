package com.app.dormitory.feature.booking.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.app.dormitory.MainActivity;
import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.BkgFragmentUtilityHubBinding;
import com.app.dormitory.feature.ops.ui.ComplaintListFragment;
import com.google.android.material.tabs.TabLayout;

import java.util.ArrayList;
import java.util.List;

public class UtilityHubFragment extends Fragment {

    public static final String TAB_KEY_FACILITIES = "facilities";
    public static final String TAB_KEY_APPROVE_FACILITIES = "approve_facilities";
    public static final String TAB_KEY_GUEST_ROOMS = "guest_rooms";
    public static final String TAB_KEY_COMPLAINTS = "complaints";

    private BkgFragmentUtilityHubBinding binding;
    private final List<String> tabKeys = new ArrayList<>();
    private String currentTabKey = TAB_KEY_FACILITIES;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = BkgFragmentUtilityHubBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnBackUtilityHub.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_HOME);
            }
        });

        binding.btnHubStaffDirectory.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openStaffDirectory();
            }
        });

        String role = SessionManager.getInstance().getRole();
        boolean canApproveFacility = Constants.ROLE_SUPERVISOR.equals(role)
                || Constants.ROLE_ADMIN.equals(role);

        tabKeys.clear();
        binding.tabUtilityHub.removeAllTabs();

        addTab(TAB_KEY_FACILITIES, R.string.bkg_tab_facilities);
        if (canApproveFacility) {
            addTab(TAB_KEY_APPROVE_FACILITIES, R.string.bkg_tab_approve_facilities);
        }
        addTab(TAB_KEY_GUEST_ROOMS, R.string.bkg_tab_guest_rooms);
        addTab(TAB_KEY_COMPLAINTS, R.string.bkg_tab_complaints);

        if (Constants.ROLE_MAINTENANCE.equals(role)) {
            currentTabKey = TAB_KEY_COMPLAINTS;
        }

        binding.tabUtilityHub.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                int pos = tab.getPosition();
                if (pos >= 0 && pos < tabKeys.size()) {
                    switchChild(tabKeys.get(pos));
                }
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });

        selectTabByKey(currentTabKey);
    }

    public void selectTabByKey(@NonNull String key) {
        currentTabKey = key;
        if (binding == null) {
            return;
        }
        int idx = tabKeys.indexOf(key);
        if (idx < 0) {
            idx = 0;
        }
        TabLayout.Tab tab = binding.tabUtilityHub.getTabAt(idx);
        if (tab != null && !tab.isSelected()) {
            tab.select();
        }
        switchChild(tabKeys.get(idx));
    }

    private void addTab(@NonNull String key, int labelRes) {
        tabKeys.add(key);
        binding.tabUtilityHub.addTab(binding.tabUtilityHub.newTab().setText(labelRes));
    }

    private void switchChild(@NonNull String key) {
        currentTabKey = key;
        Fragment child;
        if (TAB_KEY_APPROVE_FACILITIES.equals(key)) {
            child = new ApproveFacilityFragment();
        } else if (TAB_KEY_GUEST_ROOMS.equals(key)) {
            child = new GuestRoomListFragment();
        } else if (TAB_KEY_COMPLAINTS.equals(key)) {
            child = ComplaintListFragment.newInstance(true);
        } else {
            child = new FacilityScheduleFragment();
        }
        getChildFragmentManager().beginTransaction()
                .replace(R.id.container_utility_hub, child)
                .commit();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
