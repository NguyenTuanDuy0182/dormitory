package com.app.dormitory.feature.residence.ui;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.MainActivity;
import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.FormatUtils;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.ResFragmentStudentDashboardBinding;
import com.app.dormitory.databinding.ResItemRoommateRowBinding;
import com.app.dormitory.feature.finance.ui.FinanceHubFragment;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.feature.ops.ui.CreateComplaintActivity;
import com.app.dormitory.feature.ops.viewmodel.OpsViewModel;
import com.app.dormitory.feature.residence.viewmodel.ResidenceViewModel;
import com.app.dormitory.model.Complaint;
import com.app.dormitory.model.Fee;
import com.app.dormitory.model.Penalty;
import com.app.dormitory.model.Room;
import com.app.dormitory.model.Student;
import com.app.dormitory.model.StudentDetail;
import com.app.dormitory.model.Vehicle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class StudentDashboardFragment extends Fragment {

    private ResFragmentStudentDashboardBinding binding;
    private ResidenceViewModel residenceViewModel;
    private FinanceViewModel financeViewModel;
    private OpsViewModel opsViewModel;

    @Nullable
    private String loadedRoommatesForRoomId;
    @Nullable
    private Room currentRoom;
    @Nullable
    private Student currentStudent;
    @NonNull
    private List<Fee> latestFees = Collections.emptyList();
    @NonNull
    private List<Penalty> latestPenalties = Collections.emptyList();
    private boolean feesLoaded;
    private boolean penaltiesLoaded;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = ResFragmentStudentDashboardBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        residenceViewModel = new ViewModelProvider(this).get(ResidenceViewModel.class);
        financeViewModel = new ViewModelProvider(this).get(FinanceViewModel.class);
        opsViewModel = new ViewModelProvider(this).get(OpsViewModel.class);

        bindSessionFallbackHeader();
        bindClickListeners();
        observeData();

        if (!isHidden()) {
            loadDashboardData();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!isHidden()) {
            refreshStudentDetail();
        }
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (binding == null) {
            return;
        }
        if (hidden) {
            if (residenceViewModel != null) {
                residenceViewModel.stopRoommates();
                loadedRoommatesForRoomId = null;
            }
        } else {
            loadDashboardData();
        }
    }

    @Override
    public void onDestroyView() {
        if (residenceViewModel != null) {
            residenceViewModel.stopRoommates();
        }
        loadedRoommatesForRoomId = null;
        binding = null;
        super.onDestroyView();
    }

    private void bindSessionFallbackHeader() {
        SessionManager session = SessionManager.getInstance();
        String name = session.getName();
        if (!TextUtils.isEmpty(name)) {
            binding.tvDashboardGreeting.setText(getString(R.string.res_dashboard_greeting, name));
        }
        String profileId = session.getProfileId();
        if (!TextUtils.isEmpty(profileId)) {
            binding.tvDashboardSubtitle.setText("MSSV: " + profileId);
        }
    }

    private void bindClickListeners() {
        binding.btnDashboardDormMap.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity main) {
                main.openDormMap();
            }
        });

        binding.cardStatusFinance.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity main) {
                main.openFinance(FinanceHubFragment.TAB_FEES);
            }
        });

        binding.cardStatusComplaints.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity main) {
                main.openComplaints();
            }
        });

        binding.tileActionRepair.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CreateComplaintActivity.class)));

        binding.tileActionUtility.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity main) {
                main.openUtility();
            }
        });

        binding.tileActionVehicle.setOnClickListener(v -> {
            String uid = SessionManager.getInstance().getUid();
            Intent intent = new Intent(requireContext(), MyVehicleActivity.class);
            if (!TextUtils.isEmpty(uid)) {
                intent.putExtra(MyVehicleActivity.EXTRA_STUDENT_ID, uid);
            }
            startActivity(intent);
        });

        binding.tileActionStaff.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity main) {
                main.openStaffDirectory();
            }
        });
    }

    private void observeData() {
        residenceViewModel.getStudentDetailState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS && resource.getData() != null) {
                renderStudentDetail(resource.getData());
            }
        });

        residenceViewModel.getRoommatesState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.tvRoommatesEmpty.setText(R.string.res_dashboard_loading);
                binding.tvRoommatesEmpty.setVisibility(View.VISIBLE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                List<Student> list = resource.getData() != null
                        ? resource.getData() : Collections.emptyList();
                renderRoommates(list);
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.containerRoommates.removeAllViews();
                binding.tvRoommatesEmpty.setText(R.string.res_dashboard_roommates_empty);
                binding.tvRoommatesEmpty.setVisibility(View.VISIBLE);
            }
        });

        financeViewModel.getFeesState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS) {
                latestFees = resource.getData() != null ? resource.getData() : Collections.emptyList();
                feesLoaded = true;
                renderFinanceSummary();
                renderContractPeriod();
            }
        });

        financeViewModel.getPenaltiesState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS) {
                latestPenalties = resource.getData() != null
                        ? resource.getData() : Collections.emptyList();
                penaltiesLoaded = true;
                renderFinanceSummary();
            }
        });

        opsViewModel.getComplaintsState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS) {
                List<Complaint> list = resource.getData() != null
                        ? resource.getData() : Collections.emptyList();
                renderComplaintsSummary(list);
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                renderComplaintsSummary(Collections.emptyList());
            }
        });
    }

    private void loadDashboardData() {
        refreshStudentDetail();
        SessionManager session = SessionManager.getInstance();
        List<String> studentIds = buildOwnStudentIds(session);
        if (!studentIds.isEmpty()) {
            financeViewModel.loadFees(studentIds, null);
            financeViewModel.loadPenalties(studentIds, null);
        }
        String uid = session.getUid();
        if (!TextUtils.isEmpty(uid)) {
            opsViewModel.loadComplaints(uid, null, null);
        }
    }

    private void refreshStudentDetail() {
        String uid = SessionManager.getInstance().getUid();
        if (!TextUtils.isEmpty(uid) && residenceViewModel != null) {
            residenceViewModel.loadStudentDetail(uid);
        }
    }

    private void renderStudentDetail(@NonNull StudentDetail detail) {
        currentStudent = detail.getStudent();
        currentRoom = detail.getRoom();

        if (!TextUtils.isEmpty(currentStudent.getName())) {
            binding.tvDashboardGreeting.setText(
                    getString(R.string.res_dashboard_greeting, currentStudent.getName()));
        }

        StringBuilder sub = new StringBuilder();
        if (!TextUtils.isEmpty(currentStudent.getStudentId())) {
            sub.append("MSSV: ").append(currentStudent.getStudentId());
        }
        if (!TextUtils.isEmpty(currentStudent.getProgram())) {
            if (sub.length() > 0) {
                sub.append(" • ");
            }
            sub.append(currentStudent.getProgram());
        }
        binding.tvDashboardSubtitle.setText(sub.toString());

        String roomId = currentRoom != null && !TextUtils.isEmpty(currentRoom.getRoomId())
                ? currentRoom.getRoomId()
                : currentStudent.getRoomId();
        binding.tvHeroRoomCode.setText(!TextUtils.isEmpty(roomId) ? roomId : "—");

        if (currentRoom != null) {
            int capacity = Math.max(0, currentRoom.getCapacity());
            int occupied = Math.max(0, Math.min(capacity, currentRoom.getCurrentCount()));
            renderHeroBedIcons(capacity, occupied);

            StringBuilder meta = new StringBuilder();
            if (!TextUtils.isEmpty(currentRoom.getWing())) {
                meta.append("Tòa ").append(currentRoom.getWing()).append(" • ");
            }
            meta.append(Room.formatType(currentRoom.getType()))
                    .append(" • ")
                    .append(occupied).append("/").append(capacity).append(" người");
            binding.tvHeroRoomMeta.setText(meta.toString());
        } else if (!TextUtils.isEmpty(roomId)) {
            binding.containerHeroBedIcons.removeAllViews();
            binding.tvHeroRoomMeta.setText("Phòng nội trú " + roomId);
        }

        Vehicle vehicle = detail.getVehicle();
        if (vehicle != null && !TextUtils.isEmpty(vehicle.getRegistrationNo())) {
            binding.tvActionVehicleSub.setText(vehicle.getRegistrationNo());
        } else {
            binding.tvActionVehicleSub.setText(R.string.res_dashboard_action_vehicle_sub);
        }

        renderContractPeriod();

        if (!TextUtils.isEmpty(roomId) && !roomId.equals(loadedRoommatesForRoomId)) {
            loadedRoommatesForRoomId = roomId;
            residenceViewModel.loadRoommates(roomId);
        }
    }

    private void renderHeroBedIcons(int capacity, int occupied) {
        binding.containerHeroBedIcons.removeAllViews();
        if (capacity <= 0) {
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        int iconSizePx = Math.round((capacity <= 4 ? 17f : (capacity <= 6 ? 15f : 13f)) * density);
        int spacingPx = Math.round(2f * density);
        int filledColor = ContextCompat.getColor(requireContext(), R.color.white);
        int emptyColor = 0x55FFFFFF;

        for (int i = 0; i < capacity; i++) {
            ImageView icon = new ImageView(requireContext());
            icon.setImageResource(R.drawable.ic_person_filled);
            ImageViewCompat.setImageTintList(
                    icon, ColorStateList.valueOf(i < occupied ? filledColor : emptyColor));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(iconSizePx, iconSizePx);
            if (i < capacity - 1) {
                params.setMarginEnd(spacingPx);
            }
            icon.setLayoutParams(params);
            binding.containerHeroBedIcons.addView(icon);
        }
    }

    private void renderContractPeriod() {
        if (binding == null) {
            return;
        }
        String currentRoomId = currentRoom != null
                ? currentRoom.getRoomId()
                : (currentStudent != null ? currentStudent.getRoomId() : null);

        Fee matchedRoomFee = null;
        for (Fee fee : latestFees) {
            if (!Constants.FEE_TYPE_ROOM.equals(fee.getFeeType())
                    || !Constants.STATUS_PAID.equals(fee.getStatus())) {
                continue;
            }
            if (!TextUtils.isEmpty(currentRoomId) && currentRoomId.equals(fee.getRoomId())) {
                matchedRoomFee = fee;
                break;
            }
            if (matchedRoomFee == null) {
                matchedRoomFee = fee;
            }
        }

        if (matchedRoomFee != null
                && !TextUtils.isEmpty(matchedRoomFee.getPeriodStartDate())
                && !TextUtils.isEmpty(matchedRoomFee.getPeriodEndDate())) {
            binding.tvHeroContractPeriod.setText(
                    matchedRoomFee.getPeriodStartDate() + " – " + matchedRoomFee.getPeriodEndDate());
        } else if (matchedRoomFee != null && !TextUtils.isEmpty(matchedRoomFee.getBillingPeriod())) {
            binding.tvHeroContractPeriod.setText("Năm học " + matchedRoomFee.getBillingPeriod());
        } else {
            binding.tvHeroContractPeriod.setText(R.string.res_dashboard_contract_default);
        }
    }

    private void renderFinanceSummary() {
        if (binding == null || (!feesLoaded && !penaltiesLoaded)) {
            return;
        }
        int unpaidCount = 0;
        double unpaidTotal = 0.0;

        for (Fee fee : latestFees) {
            if (Constants.STATUS_UNPAID.equals(fee.getStatus())
                    || Constants.STATUS_PENDING_VERIFY.equals(fee.getStatus())) {
                unpaidCount++;
                unpaidTotal += Math.max(0.0, fee.getAmount());
            }
        }
        for (Penalty penalty : latestPenalties) {
            if (Constants.STATUS_UNPAID.equals(penalty.getStatus())) {
                unpaidCount++;
                unpaidTotal += Math.max(0.0, penalty.getAmount());
            }
        }

        if (unpaidCount > 0) {
            binding.tvStatusFinanceValue.setText(FormatUtils.formatCurrency(unpaidTotal));
            binding.tvStatusFinanceValue.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.error_text));
            binding.tvStatusFinanceSub.setText(
                    getString(R.string.res_dashboard_finance_unpaid_sub, unpaidCount));
        } else {
            binding.tvStatusFinanceValue.setText(R.string.res_dashboard_finance_clear);
            binding.tvStatusFinanceValue.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.badge_green_text));
            binding.tvStatusFinanceSub.setText(R.string.res_dashboard_finance_clear_sub);
        }
    }

    private void renderComplaintsSummary(@NonNull List<Complaint> complaints) {
        if (binding == null) {
            return;
        }
        int openCount = 0;
        for (Complaint complaint : complaints) {
            String status = complaint.getStatus();
            if (!Constants.COMPLAINT_STATUS_RESOLVED.equals(status)
                    && !Constants.COMPLAINT_STATUS_CLOSED.equals(status)) {
                openCount++;
            }
        }

        if (openCount > 0) {
            binding.tvStatusComplaintsValue.setText(
                    getString(R.string.res_dashboard_repairs_open, openCount));
            binding.tvStatusComplaintsValue.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.bed_pending));
            binding.tvStatusComplaintsSub.setText(R.string.res_dashboard_repairs_open_sub);
        } else {
            binding.tvStatusComplaintsValue.setText(R.string.res_dashboard_repairs_clear);
            binding.tvStatusComplaintsValue.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.badge_green_text));
            binding.tvStatusComplaintsSub.setText(R.string.res_dashboard_repairs_clear_sub);
        }
    }

    private void renderRoommates(@NonNull List<Student> roommates) {
        binding.containerRoommates.removeAllViews();
        int capacity = currentRoom != null && currentRoom.getCapacity() > 0
                ? currentRoom.getCapacity() : roommates.size();
        binding.tvRoommatesCount.setText(
                getString(R.string.res_dashboard_roommates_count, roommates.size(), capacity));

        if (roommates.isEmpty()) {
            binding.tvRoommatesEmpty.setText(R.string.res_dashboard_roommates_empty);
            binding.tvRoommatesEmpty.setVisibility(View.VISIBLE);
            return;
        }
        binding.tvRoommatesEmpty.setVisibility(View.GONE);

        SessionManager session = SessionManager.getInstance();
        String ownUid = session.getUid();
        String ownProfileId = session.getProfileId();
        String ownStudentId = currentStudent != null ? currentStudent.getStudentId() : null;

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (int i = 0; i < roommates.size(); i++) {
            Student mate = roommates.get(i);
            ResItemRoommateRowBinding row = ResItemRoommateRowBinding.inflate(
                    inflater, binding.containerRoommates, false);

            String name = !TextUtils.isEmpty(mate.getName()) ? mate.getName().trim() : "Sinh viên";
            row.tvRoommateAvatar.setText(extractInitial(name));
            row.tvRoommateName.setText(name);

            boolean isMe = isSameStudent(mate, ownUid, ownProfileId, ownStudentId);
            row.tvRoommateMeBadge.setVisibility(isMe ? View.VISIBLE : View.GONE);

            StringBuilder meta = new StringBuilder();
            if (!TextUtils.isEmpty(mate.getStudentId())) {
                meta.append("MSSV: ").append(mate.getStudentId());
            }
            if (!TextUtils.isEmpty(mate.getContact())) {
                if (meta.length() > 0) {
                    meta.append(" • ");
                }
                meta.append(mate.getContact());
            }
            row.tvRoommateMeta.setText(meta.length() > 0 ? meta.toString() : "Sinh viên nội trú");
            row.dividerRoommate.setVisibility(i == roommates.size() - 1 ? View.GONE : View.VISIBLE);

            binding.containerRoommates.addView(row.getRoot());
        }
    }

    private boolean isSameStudent(@NonNull Student mate,
                                  @Nullable String ownUid,
                                  @Nullable String ownProfileId,
                                  @Nullable String ownStudentId) {
        String mateId = mate.getStudentId();
        if (TextUtils.isEmpty(mateId)) {
            return false;
        }
        return mateId.equals(ownUid) || mateId.equals(ownProfileId) || mateId.equals(ownStudentId);
    }

    @NonNull
    private String extractInitial(@NonNull String fullName) {
        String[] parts = fullName.trim().split("\\s+");
        String lastWord = parts.length > 0 ? parts[parts.length - 1] : fullName;
        return !lastWord.isEmpty()
                ? lastWord.substring(0, 1).toUpperCase(Locale.ROOT)
                : "S";
    }

    @NonNull
    private List<String> buildOwnStudentIds(@NonNull SessionManager session) {
        Set<String> ids = new LinkedHashSet<>();
        if (!TextUtils.isEmpty(session.getProfileId())) {
            ids.add(session.getProfileId().trim());
        }
        if (!TextUtils.isEmpty(session.getUid())) {
            ids.add(session.getUid().trim());
        }
        return new ArrayList<>(ids);
    }
}
