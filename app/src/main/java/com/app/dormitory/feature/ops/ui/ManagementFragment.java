package com.app.dormitory.feature.ops.ui;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.MainActivity;
import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.OpsFragmentManagementBinding;
import com.app.dormitory.feature.finance.ui.FinanceHubFragment;
import com.app.dormitory.feature.ops.viewmodel.OpsViewModel;
import com.app.dormitory.feature.residence.viewmodel.ResidenceViewModel;
import com.app.dormitory.model.Complaint;
import com.app.dormitory.model.Room;
import com.app.dormitory.model.Student;

import java.text.NumberFormat;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ManagementFragment extends Fragment {

    private OpsFragmentManagementBinding binding;
    private ResidenceViewModel residenceViewModel;
    private OpsViewModel opsViewModel;
    private final NumberFormat numberFormat = NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN"));

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = OpsFragmentManagementBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        residenceViewModel = new ViewModelProvider(this).get(ResidenceViewModel.class);
        opsViewModel = new ViewModelProvider(this).get(OpsViewModel.class);

        bindHeader();
        bindNavigation();
        observeMetrics();
        loadMetrics();
    }

    private void bindHeader() {
        SessionManager session = SessionManager.getInstance();
        String name = !TextUtils.isEmpty(session.getName()) ? session.getName().trim() : "Ban quản lý";
        String roleLabel = formatRoleLabel(session.getRole());
        binding.tvDashSubtitle.setText(name + " · " + roleLabel);

        binding.ivDashLogo.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(MainActivity.TAB_PROFILE);
            }
        });
    }

    private void bindNavigation() {
        binding.layoutStatRooms.setOnClickListener(v -> openRooms());
        binding.layoutStatVacantBeds.setOnClickListener(v -> openRooms());
        binding.layoutStatStudents.setOnClickListener(v -> openStudents());
        binding.layoutStatComplaints.setOnClickListener(v -> openComplaints());

        binding.rowMenuRooms.setOnClickListener(v -> openRooms());
        binding.rowMenuStudents.setOnClickListener(v -> openStudents());
        binding.rowMenuFees.setOnClickListener(v -> openFinance(FinanceHubFragment.TAB_FEES));
        binding.rowMenuPenalties.setOnClickListener(v -> openFinance(FinanceHubFragment.TAB_PENALTIES));
        binding.rowMenuComplaints.setOnClickListener(v -> openComplaints());
        binding.rowMenuUtility.setOnClickListener(v -> openUtility());
        binding.rowMenuStaff.setOnClickListener(v -> openStaffDirectory());
    }

    private void observeMetrics() {
        residenceViewModel.getRoomsState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null || resource.getStatus() != Resource.Status.SUCCESS) {
                return;
            }
            List<Room> rooms = resource.getData();
            if (rooms == null) {
                return;
            }
            int totalRooms = rooms.size();
            int totalCapacity = 0;
            int totalOccupied = 0;
            int vacantBeds = 0;
            Set<String> wings = new HashSet<>();
            for (Room room : rooms) {
                if (room == null) {
                    continue;
                }
                int cap = Math.max(0, room.getCapacity());
                int occ = Math.max(0, room.getCurrentCount());
                totalCapacity += cap;
                totalOccupied += Math.min(occ, cap);
                vacantBeds += Math.max(0, cap - occ);
                if (!TextUtils.isEmpty(room.getWing())) {
                    wings.add(room.getWing().trim());
                }
            }
            binding.tvStatRoomsValue.setText(numberFormat.format(totalRooms));
            binding.tvStatVacantValue.setText(numberFormat.format(vacantBeds));
            binding.tvMetaRooms.setText(wings.isEmpty() ? "" : wings.size() + " khu");

            int percent = totalCapacity > 0 ? Math.round((totalOccupied * 100f) / totalCapacity) : 0;
            binding.pbOccupancy.setProgress(percent);
            binding.tvOccupancySummary.setText(
                    numberFormat.format(totalOccupied) + " / " + numberFormat.format(totalCapacity)
                            + " giường · " + percent + "%");
        });

        residenceViewModel.getStudentsState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null || resource.getStatus() != Resource.Status.SUCCESS) {
                return;
            }
            List<Student> students = resource.getData();
            int count = students != null ? students.size() : 0;
            binding.tvStatStudentsValue.setText(numberFormat.format(count));
            binding.tvMetaStudents.setText(count > 0 ? numberFormat.format(count) : "");
        });

        opsViewModel.getComplaintsState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null || resource.getStatus() != Resource.Status.SUCCESS) {
                return;
            }
            List<Complaint> complaints = resource.getData();
            int pendingCount = 0;
            if (complaints != null) {
                for (Complaint c : complaints) {
                    if (c == null) {
                        continue;
                    }
                    String st = c.getStatus();
                    if (!Constants.COMPLAINT_STATUS_RESOLVED.equals(st)
                            && !Constants.COMPLAINT_STATUS_CLOSED.equals(st)) {
                        pendingCount++;
                    }
                }
            }
            binding.tvStatComplaintsValue.setText(numberFormat.format(pendingCount));
            int complaintColor = pendingCount > 0
                    ? ContextCompat.getColor(requireContext(), R.color.error_text)
                    : ContextCompat.getColor(requireContext(), R.color.text_primary);
            binding.tvStatComplaintsValue.setTextColor(complaintColor);
            binding.tvMetaComplaints.setText(pendingCount > 0 ? pendingCount + " chờ" : "");
        });
    }

    private void loadMetrics() {
        residenceViewModel.loadRooms(null, null, false);
        residenceViewModel.loadStudents(null, null);

        SessionManager session = SessionManager.getInstance();
        String role = session.getRole();
        if (Constants.ROLE_MAINTENANCE.equals(role)) {
            String staffId = !TextUtils.isEmpty(session.getProfileId())
                    ? session.getProfileId()
                    : session.getUid();
            opsViewModel.loadComplaints(null, staffId, null);
        } else {
            opsViewModel.loadComplaints(null, null, null);
        }
    }

    private void openRooms() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openRooms();
        }
    }

    private void openStudents() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openStudents();
        }
    }

    private void openFinance(int tab) {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openFinance(tab);
        }
    }

    private void openComplaints() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openComplaints();
        }
    }

    private void openUtility() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openUtility();
        }
    }

    private void openStaffDirectory() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openStaffDirectory();
        }
    }

    @NonNull
    private String formatRoleLabel(@Nullable String role) {
        if (Constants.ROLE_ADMIN.equals(role)) {
            return "Quản trị viên";
        }
        if (Constants.ROLE_SUPERVISOR.equals(role)) {
            return "Giám sát viên";
        }
        if (Constants.ROLE_WARDEN.equals(role)) {
            return "Quản lý tòa";
        }
        if (Constants.ROLE_MAINTENANCE.equals(role)) {
            return "Bảo trì";
        }
        return "Nhân sự KTX";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
