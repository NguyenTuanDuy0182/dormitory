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
import com.app.dormitory.core.FormatUtils;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.OpsFragmentManagementBinding;
import com.app.dormitory.feature.booking.viewmodel.BookingViewModel;
import com.app.dormitory.feature.finance.ui.FinanceHubFragment;
import com.app.dormitory.feature.finance.viewmodel.FinanceViewModel;
import com.app.dormitory.feature.ops.viewmodel.OpsViewModel;
import com.app.dormitory.feature.residence.viewmodel.ResidenceViewModel;
import com.app.dormitory.model.Complaint;
import com.app.dormitory.model.FacilityAppointment;
import com.app.dormitory.model.Fee;
import com.app.dormitory.model.GuestRoomBooking;
import com.app.dormitory.model.Penalty;
import com.app.dormitory.model.Room;
import com.app.dormitory.model.Student;
import com.app.dormitory.model.Vehicle;

import java.text.NumberFormat;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ManagementFragment extends Fragment {

    private OpsFragmentManagementBinding binding;
    private ResidenceViewModel residenceViewModel;
    private FinanceViewModel financeViewModel;
    private OpsViewModel opsViewModel;
    private BookingViewModel bookingViewModel;
    private final NumberFormat numberFormat = NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN"));

    private int latestFeeCount = -1;
    private int latestPenaltyCount = -1;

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
        financeViewModel = new ViewModelProvider(this).get(FinanceViewModel.class);
        opsViewModel = new ViewModelProvider(this).get(OpsViewModel.class);
        bookingViewModel = new ViewModelProvider(this).get(BookingViewModel.class);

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
        binding.layoutStatFullRooms.setOnClickListener(v -> openRooms());
        binding.layoutStatStudents.setOnClickListener(v -> openStudents());

        binding.layoutStatFeesUnpaid.setOnClickListener(v -> openFinance(FinanceHubFragment.TAB_FEES));
        binding.layoutStatFeesPaid.setOnClickListener(v -> openFinance(FinanceHubFragment.TAB_FEES));
        binding.layoutStatTotalInvoices.setOnClickListener(v -> openFinance(FinanceHubFragment.TAB_FEES));
        binding.layoutStatPenaltiesUnpaid.setOnClickListener(v -> openFinance(FinanceHubFragment.TAB_PENALTIES));

        binding.layoutStatComplaints.setOnClickListener(v -> openComplaints());
        binding.layoutStatFacilities.setOnClickListener(v -> openUtility());
        binding.layoutStatGuests.setOnClickListener(v -> openUtility());
        binding.layoutStatVehicles.setOnClickListener(v -> openVehicles());
        binding.layoutStatStaff.setOnClickListener(v -> openStaffDirectory());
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
            int fullRooms = 0;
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
                if (cap > 0 && occ >= cap) {
                    fullRooms++;
                }
                if (!TextUtils.isEmpty(room.getWing())) {
                    wings.add(room.getWing().trim());
                }
            }
            binding.tvStatRoomsValue.setText(numberFormat.format(totalRooms));
            binding.tvStatRoomsSub.setText(wings.isEmpty() ? "" : wings.size() + " khu / tòa");
            binding.tvStatVacantValue.setText(numberFormat.format(vacantBeds));
            binding.tvStatFullRoomsValue.setText(numberFormat.format(fullRooms));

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
            int total = students != null ? students.size() : 0;
            int assigned = 0;
            if (students != null) {
                for (Student st : students) {
                    if (st != null && !TextUtils.isEmpty(st.getRoomId())) {
                        assigned++;
                    }
                }
            }
            binding.tvStatStudentsValue.setText(numberFormat.format(total));
            binding.tvStatStudentsSub.setText(numberFormat.format(assigned) + " đang nội trú");
        });

        financeViewModel.getFeesState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null || resource.getStatus() != Resource.Status.SUCCESS) {
                return;
            }
            List<Fee> fees = resource.getData();
            int unpaidCount = 0;
            double unpaidAmount = 0.0;
            int paidCount = 0;
            double paidAmount = 0.0;
            if (fees != null) {
                for (Fee fee : fees) {
                    if (fee == null) {
                        continue;
                    }
                    if (Constants.STATUS_PAID.equals(fee.getStatus())) {
                        paidCount++;
                        paidAmount += Math.max(0.0, fee.getAmount());
                    } else {
                        unpaidCount++;
                        unpaidAmount += Math.max(0.0, fee.getAmount());
                    }
                }
            }
            latestFeeCount = fees != null ? fees.size() : 0;
            binding.tvStatFeesUnpaidValue.setText(numberFormat.format(unpaidCount));
            binding.tvStatFeesUnpaidValue.setTextColor(alertColor(unpaidCount));
            binding.tvStatFeesUnpaidAmount.setText(FormatUtils.formatCurrency(unpaidAmount));
            binding.tvStatFeesPaidValue.setText(numberFormat.format(paidCount));
            binding.tvStatFeesPaidAmount.setText(FormatUtils.formatCurrency(paidAmount));
            renderTotalInvoices();
        });

        financeViewModel.getPenaltiesState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null || resource.getStatus() != Resource.Status.SUCCESS) {
                return;
            }
            List<Penalty> penalties = resource.getData();
            int unpaidCount = 0;
            double unpaidAmount = 0.0;
            if (penalties != null) {
                for (Penalty p : penalties) {
                    if (p == null) {
                        continue;
                    }
                    if (Constants.STATUS_UNPAID.equals(p.getStatus())) {
                        unpaidCount++;
                        unpaidAmount += Math.max(0.0, p.getAmount());
                    }
                }
            }
            latestPenaltyCount = penalties != null ? penalties.size() : 0;
            binding.tvStatPenaltiesUnpaidValue.setText(numberFormat.format(unpaidCount));
            binding.tvStatPenaltiesUnpaidValue.setTextColor(alertColor(unpaidCount));
            binding.tvStatPenaltiesUnpaidAmount.setText(FormatUtils.formatCurrency(unpaidAmount));
            renderTotalInvoices();
        });

        opsViewModel.getComplaintsState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null || resource.getStatus() != Resource.Status.SUCCESS) {
                return;
            }
            List<Complaint> complaints = resource.getData();
            int total = complaints != null ? complaints.size() : 0;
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
            binding.tvStatComplaintsValue.setTextColor(alertColor(pendingCount));
            binding.tvStatComplaintsSub.setText("Tổng " + numberFormat.format(total) + " phiếu");
        });

        bookingViewModel.getFacilitiesState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null || resource.getStatus() != Resource.Status.SUCCESS) {
                return;
            }
            List<FacilityAppointment> list = resource.getData();
            int total = list != null ? list.size() : 0;
            int pending = 0;
            if (list != null) {
                for (FacilityAppointment appt : list) {
                    if (appt != null && Constants.STATUS_PENDING.equals(appt.getStatus())) {
                        pending++;
                    }
                }
            }
            binding.tvStatFacilitiesValue.setText(numberFormat.format(pending));
            binding.tvStatFacilitiesValue.setTextColor(alertColor(pending));
            binding.tvStatFacilitiesSub.setText("Tổng " + numberFormat.format(total) + " lịch");
        });

        bookingViewModel.getGuestBookingsState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null || resource.getStatus() != Resource.Status.SUCCESS) {
                return;
            }
            List<GuestRoomBooking> list = resource.getData();
            int total = list != null ? list.size() : 0;
            int pending = 0;
            if (list != null) {
                for (GuestRoomBooking item : list) {
                    if (item != null && Constants.STATUS_PENDING.equals(item.getApprovalStatus())) {
                        pending++;
                    }
                }
            }
            binding.tvStatGuestsValue.setText(numberFormat.format(pending));
            binding.tvStatGuestsValue.setTextColor(alertColor(pending));
            binding.tvStatGuestsSub.setText("Tổng " + numberFormat.format(total) + " đơn");
        });

        residenceViewModel.getVehiclesState().observe(getViewLifecycleOwner(), resource -> {
            if (binding == null || resource == null || resource.getStatus() != Resource.Status.SUCCESS) {
                return;
            }
            List<Vehicle> list = resource.getData();
            int total = list != null ? list.size() : 0;
            int pending = 0;
            if (list != null) {
                for (Vehicle v : list) {
                    if (v != null && Constants.STATUS_PENDING.equals(v.getStatus())) {
                        pending++;
                    }
                }
            }
            binding.tvStatVehiclesValue.setText(numberFormat.format(pending));
            binding.tvStatVehiclesValue.setTextColor(alertColor(pending));
            binding.tvStatVehiclesSub.setText("Tổng " + numberFormat.format(total) + " xe");
        });
    }

    private int alertColor(int count) {
        return ContextCompat.getColor(
                requireContext(),
                count > 0 ? R.color.error_text : R.color.text_primary
        );
    }

    private void renderTotalInvoices() {
        if (binding == null || (latestFeeCount < 0 && latestPenaltyCount < 0)) {
            return;
        }
        int fees = Math.max(0, latestFeeCount);
        int penalties = Math.max(0, latestPenaltyCount);
        binding.tvStatTotalInvoicesValue.setText(numberFormat.format(fees + penalties));
        binding.tvStatTotalInvoicesSub.setText(fees + " phí · " + penalties + " phạt");
    }

    private void loadMetrics() {
        residenceViewModel.loadRooms(null, null, false);
        residenceViewModel.loadStudents(null, null);
        residenceViewModel.loadVehicles(null, null);
        financeViewModel.loadFees((String) null, null);
        financeViewModel.loadPenalties((String) null, null);
        bookingViewModel.loadFacilities(null, null, null);
        bookingViewModel.loadGuestBookings(null, null);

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

    private void openVehicles() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openVehicles();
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
