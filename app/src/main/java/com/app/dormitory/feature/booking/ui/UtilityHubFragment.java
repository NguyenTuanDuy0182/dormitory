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
    private static final String KEY_CURRENT_TAB = "current_tab_key";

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
        binding.tabBoxUtilityApprove.setVisibility(canApproveFacility ? View.VISIBLE : View.GONE);

        if (savedInstanceState != null) {
            currentTabKey = savedInstanceState.getString(KEY_CURRENT_TAB, TAB_KEY_FACILITIES);
        } else if (Constants.ROLE_MAINTENANCE.equals(role)) {
            currentTabKey = TAB_KEY_COMPLAINTS;
        }
        if (TAB_KEY_APPROVE_FACILITIES.equals(currentTabKey) && !canApproveFacility) {
            currentTabKey = TAB_KEY_FACILITIES;
        }

        binding.tabBoxUtilityFacilities.setOnClickListener(v -> {
            if (!TAB_KEY_FACILITIES.equals(currentTabKey)) {
                selectTabByKey(TAB_KEY_FACILITIES);
            }
        });
        binding.tabBoxUtilityApprove.setOnClickListener(v -> {
            if (canApproveFacility && !TAB_KEY_APPROVE_FACILITIES.equals(currentTabKey)) {
                selectTabByKey(TAB_KEY_APPROVE_FACILITIES);
            }
        });
        binding.tabBoxUtilityComplaints.setOnClickListener(v -> {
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

    public void selectTabByKey(@NonNull String key) {
        currentTabKey = (TAB_KEY_APPROVE_FACILITIES.equals(key) && !canApproveFacility)
                ? TAB_KEY_FACILITIES : key;
        if (binding == null) {
            return;
        }
        applyTabUi(currentTabKey);
        switchChild(currentTabKey);
    }

    private void applyTabUi(@NonNull String key) {
        int activeColor = ContextCompat.getColor(requireContext(), R.color.primary_blue);
        int inactiveColor = ContextCompat.getColor(requireContext(), R.color.text_muted);
        int transparent = ContextCompat.getColor(requireContext(), android.R.color.transparent);

        styleUnderlineTab(binding.tabUtilityFacilities, binding.indicatorUtilityFacilities,
                TAB_KEY_FACILITIES.equals(key), activeColor, inactiveColor, transparent);
        if (canApproveFacility) {
            styleUnderlineTab(binding.tabUtilityApprove, binding.indicatorUtilityApprove,
                    TAB_KEY_APPROVE_FACILITIES.equals(key), activeColor, inactiveColor, transparent);
        }
        styleUnderlineTab(binding.tabUtilityComplaints, binding.indicatorUtilityComplaints,
                TAB_KEY_COMPLAINTS.equals(key), activeColor, inactiveColor, transparent);
    }

    private void styleUnderlineTab(@NonNull TextView tab, @NonNull View indicator, boolean active,
                                   int activeColor, int inactiveColor, int transparent) {
        tab.setTextColor(active ? activeColor : inactiveColor);
        tab.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
        indicator.setBackgroundColor(active ? activeColor : transparent);
    }

    private void switchChild(@NonNull String key) {
        currentTabKey = key;
        Fragment child;
        if (TAB_KEY_APPROVE_FACILITIES.equals(key)) {
            child = new ApproveFacilityFragment();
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
