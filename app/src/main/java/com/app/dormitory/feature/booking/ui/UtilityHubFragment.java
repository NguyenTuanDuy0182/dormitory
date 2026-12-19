package com.app.dormitory.feature.booking.ui;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.app.dormitory.MainActivity;
import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.BkgFragmentUtilityHubBinding;
import com.app.dormitory.feature.ops.ui.ComplaintListFragment;

public class UtilityHubFragment extends Fragment {

    public static final String TAB_KEY_FACILITIES = "facilities";
    public static final String TAB_KEY_APPROVE_FACILITIES = "approve_facilities";
    public static final String TAB_KEY_COMPLAINTS = "complaints";

    private static final String KEY_CURRENT_TAB = "key_current_tab";

    private BkgFragmentUtilityHubBinding binding;
    private String currentTabKey = TAB_KEY_FACILITIES;
    private boolean canApproveFacility = false;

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
        canApproveFacility = Constants.ROLE_SUPERVISOR.equals(role)
                || Constants.ROLE_ADMIN.equals(role);

        tabKeys.clear();
        binding.tabUtilityHub.removeAllTabs();

        addTab(TAB_KEY_FACILITIES, R.string.bkg_tab_facilities);
        if (canApproveFacility) {
            addTab(TAB_KEY_APPROVE_FACILITIES, R.string.bkg_tab_approve_facilities);
        }
        addTab(TAB_KEY_GUEST_ROOMS, R.string.bkg_tab_guest_rooms);
        addTab(TAB_KEY_COMPLAINTS, R.string.bkg_tab_complaints);

        if (savedInstanceState != null) {
            currentTabKey = savedInstanceState.getString(KEY_CURRENT_TAB, TAB_KEY_FACILITIES);
        } else if (Constants.ROLE_MAINTENANCE.equals(role)) {
            currentTabKey = TAB_KEY_COMPLAINTS;
        }
        if (TAB_KEY_APPROVE_FACILITIES.equals(currentTabKey) && !canApproveFacility) {
            currentTabKey = TAB_KEY_FACILITIES;
        }

        binding.tabUtilityFacilities.setOnClickListener(v -> {
            if (!TAB_KEY_FACILITIES.equals(currentTabKey)) {
                selectTabByKey(TAB_KEY_FACILITIES);
            }
        });
        binding.tabUtilityApprove.setOnClickListener(v -> {
            if (canApproveFacility && !TAB_KEY_APPROVE_FACILITIES.equals(currentTabKey)) {
                selectTabByKey(TAB_KEY_APPROVE_FACILITIES);
            }
        });
        binding.tabUtilityComplaints.setOnClickListener(v -> {
            if (!TAB_KEY_COMPLAINTS.equals(currentTabKey)) {
                selectTabByKey(TAB_KEY_COMPLAINTS);
            }
        });

        selectTabByKey(currentTabKey);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_CURRENT_TAB, currentTabKey);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_CURRENT_TAB, currentTabKey);
    }

    public void selectTabByKey(@NonNull String key) {
        currentTabKey = key;
        if (binding == null || tabKeys.isEmpty()) {
            return;
        }
        int targetIdx = Math.max(0, tabKeys.indexOf(key));
        String resolvedKey = tabKeys.get(targetIdx);
        currentTabKey = resolvedKey;

        TabLayout.Tab tab = binding.tabUtilityHub.getTabAt(targetIdx);
        if (tab != null && !tab.isSelected()) {
            tab.select();
        } else {
            switchChild(resolvedKey);
        }
    }

    private void styleSegment(@NonNull TextView tab, boolean active, int activeColor, int inactiveColor) {
        tab.setBackgroundResource(active ? R.drawable.bg_segment_active : 0);
        tab.setTextColor(active ? activeColor : inactiveColor);
        tab.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
    }

    private void switchChild(@NonNull String key) {
        currentTabKey = key;
        Fragment child = switch (key) {
            case TAB_KEY_APPROVE_FACILITIES -> new ApproveFacilityFragment();
            case TAB_KEY_GUEST_ROOMS -> new GuestRoomListFragment();
            case TAB_KEY_COMPLAINTS -> ComplaintListFragment.newInstance(true);
            default -> new FacilityScheduleFragment();
        };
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
