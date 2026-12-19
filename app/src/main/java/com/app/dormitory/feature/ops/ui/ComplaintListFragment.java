package com.app.dormitory.feature.ops.ui;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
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
import com.app.dormitory.databinding.OpsFragmentComplaintListBinding;
import com.app.dormitory.feature.ops.data.OpsSampleStore;
import com.app.dormitory.feature.ops.ui.adapter.ComplaintAdapter;
import com.app.dormitory.feature.ops.viewmodel.OpsViewModel;
import com.app.dormitory.model.Complaint;

import java.util.Collections;
import java.util.List;

public class ComplaintListFragment extends Fragment {

    private static final String ARG_EMBEDDED = "arg_embedded";
    private static final String KEY_ACTIVE_FILTER = "key_active_filter";

    private static final String[] FILTER_STATUSES = {
            null,
            Constants.COMPLAINT_STATUS_OPEN,
            Constants.COMPLAINT_STATUS_ASSIGNED,
            Constants.COMPLAINT_STATUS_IN_PROGRESS,
            Constants.COMPLAINT_STATUS_RESOLVED,
            Constants.COMPLAINT_STATUS_CLOSED
    };

    private OpsFragmentComplaintListBinding binding;
    private OpsViewModel opsViewModel;
    private ComplaintAdapter adapter;
    private TextView[] filterTabs;

    private int activeFilterIndex = 0;

    public static ComplaintListFragment newInstance(boolean embedded) {
        ComplaintListFragment fragment = new ComplaintListFragment();
        Bundle args = new Bundle();
        args.putBoolean(ARG_EMBEDDED, embedded);
        fragment.setArguments(args);
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = OpsFragmentComplaintListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (savedInstanceState != null) {
            int savedIdx = savedInstanceState.getInt(KEY_ACTIVE_FILTER, 0);
            if (savedIdx >= 0 && savedIdx < FILTER_STATUSES.length) {
                activeFilterIndex = savedIdx;
            }
        }

        opsViewModel = new ViewModelProvider(this).get(OpsViewModel.class);

        boolean embedded = getArguments() != null && getArguments().getBoolean(ARG_EMBEDDED, false);
        binding.layoutComplaintsHeader.setVisibility(embedded ? View.GONE : View.VISIBLE);

        binding.btnBackComplaints.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_HOME);
            }
        });

        binding.btnOpenStaffDirectory.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openStaffDirectory();
            }
        });

        adapter = new ComplaintAdapter(complaint -> {
            Intent intent = new Intent(requireContext(), ComplaintDetailActivity.class);
            intent.putExtra(ComplaintDetailActivity.EXTRA_COMPLAINT_ID, complaint.getComplaintId());
            startActivity(intent);
        });
        binding.rvComplaints.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvComplaints.setAdapter(adapter);

        String role = SessionManager.getInstance().getRole();
        if (Constants.ROLE_STUDENT.equals(role)) {
            binding.fabRaiseComplaint.setVisibility(View.VISIBLE);
            binding.fabRaiseComplaint.setOnClickListener(v ->
                    startActivity(new Intent(requireContext(), CreateComplaintActivity.class)));
        } else {
            binding.fabRaiseComplaint.setVisibility(View.GONE);
        }

        filterTabs = new TextView[]{
                binding.pillStatusAll,
                binding.pillStatusOpen,
                binding.pillStatusAssigned,
                binding.pillStatusInProgress,
                binding.pillStatusResolved,
                binding.pillStatusClosed
        };
        for (int i = 0; i < filterTabs.length; i++) {
            final int idx = i;
            filterTabs[i].setOnClickListener(v -> selectFilter(idx));
        }

        observeComplaints();
        selectFilter(activeFilterIndex);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_ACTIVE_FILTER, activeFilterIndex);
    }

    private void selectFilter(int index) {
        activeFilterIndex = index;
        if (binding == null || filterTabs == null) {
            return;
        }
        int activeColor = ContextCompat.getColor(requireContext(), R.color.primary_blue);
        int inactiveColor = ContextCompat.getColor(requireContext(), R.color.text_muted);
        for (int i = 0; i < filterTabs.length; i++) {
            boolean selected = (i == index);
            filterTabs[i].setTextColor(selected ? activeColor : inactiveColor);
            filterTabs[i].setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        }
        loadWithCurrentRole();
    }

    private void loadWithCurrentRole() {
        String selectedStatus = FILTER_STATUSES[activeFilterIndex];
        SessionManager session = SessionManager.getInstance();
        String role = session.getRole();
        if (Constants.ROLE_STUDENT.equals(role)) {
            opsViewModel.loadComplaints(session.getUid(), null, selectedStatus);
        } else if (Constants.ROLE_MAINTENANCE.equals(role)) {
            String staffId = session.getProfileId() != null && !session.getProfileId().isEmpty()
                    ? session.getProfileId()
                    : session.getUid();
            opsViewModel.loadComplaints(null, staffId, selectedStatus);
        } else {
            opsViewModel.loadComplaints(null, null, selectedStatus);
        }
    }

    private void observeComplaints() {
        opsViewModel.getComplaintsState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbComplaintsLoading.setVisibility(View.VISIBLE);
                binding.tvComplaintsEmpty.setVisibility(View.GONE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                binding.pbComplaintsLoading.setVisibility(View.GONE);
                List<Complaint> data = resource.getData() != null ? resource.getData() : Collections.emptyList();
                int activeCount = 0;
                for (Complaint c : data) {
                    String s = c.getStatus();
                    if (!Constants.COMPLAINT_STATUS_RESOLVED.equals(s)
                            && !Constants.COMPLAINT_STATUS_CLOSED.equals(s)) {
                        activeCount++;
                    }
                }
                binding.tvComplaintStatCount.setText(data.size() + " yêu cầu");
                binding.tvComplaintStatPending.setText(
                        activeCount > 0 ? activeCount + " đang xử lý" : "Đã xử lý hết");

                adapter.submitList(data);
                binding.tvComplaintsEmpty.setText(R.string.ops_empty_complaints);
                binding.tvComplaintsEmpty.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
                if (OpsSampleStore.consumeFallbackNotice()) {
                    Toast.makeText(requireContext(),
                            "Firestore chưa mở quyền Báo hỏng — đang hiển thị dữ liệu mẫu cục bộ.",
                            Toast.LENGTH_LONG).show();
                }
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbComplaintsLoading.setVisibility(View.GONE);
                binding.tvComplaintStatCount.setText("0 yêu cầu");
                binding.tvComplaintsEmpty.setVisibility(View.VISIBLE);
                String msg = mapError(resource.getMessage());
                binding.tvComplaintsEmpty.setText(msg);
                Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
            }
        });
    }

    private String mapError(@Nullable String code) {
        if (Constants.ERR_FAILED_PRECONDITION.equals(code)) {
            return "Thiếu Composite Index trên Firestore cho bộ lọc này.";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Bạn không có quyền xem danh sách khiếu nại này.";
        }
        return code != null ? code : getString(R.string.common_error_network);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        filterTabs = null;
        binding = null;
    }
}
