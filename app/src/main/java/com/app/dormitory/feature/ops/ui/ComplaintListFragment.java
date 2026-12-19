package com.app.dormitory.feature.ops.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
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
import com.app.dormitory.databinding.OpsFragmentComplaintListBinding;
import com.app.dormitory.feature.ops.data.OpsSampleStore;
import com.app.dormitory.feature.ops.ui.adapter.ComplaintAdapter;
import com.app.dormitory.feature.ops.viewmodel.OpsViewModel;
import com.app.dormitory.model.Complaint;

import java.util.Collections;
import java.util.List;

public class ComplaintListFragment extends Fragment {

    private static final String ARG_EMBEDDED = "arg_embedded";

    private OpsFragmentComplaintListBinding binding;
    private OpsViewModel opsViewModel;
    private ComplaintAdapter adapter;

    @Nullable
    private String selectedStatus = null;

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

        binding.chipGroupStatus.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            if (id == R.id.chip_status_open) {
                selectedStatus = Constants.COMPLAINT_STATUS_OPEN;
            } else if (id == R.id.chip_status_assigned) {
                selectedStatus = Constants.COMPLAINT_STATUS_ASSIGNED;
            } else if (id == R.id.chip_status_in_progress) {
                selectedStatus = Constants.COMPLAINT_STATUS_IN_PROGRESS;
            } else if (id == R.id.chip_status_resolved) {
                selectedStatus = Constants.COMPLAINT_STATUS_RESOLVED;
            } else if (id == R.id.chip_status_closed) {
                selectedStatus = Constants.COMPLAINT_STATUS_CLOSED;
            } else {
                selectedStatus = null;
            }
            loadWithCurrentRole();
        });

        observeComplaints();
        loadWithCurrentRole();
    }

    private void loadWithCurrentRole() {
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
        binding = null;
    }
}
