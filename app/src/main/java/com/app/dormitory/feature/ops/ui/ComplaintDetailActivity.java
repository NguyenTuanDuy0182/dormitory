package com.app.dormitory.feature.ops.ui;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.OpsActivityComplaintDetailBinding;
import com.app.dormitory.feature.ops.viewmodel.OpsViewModel;
import com.app.dormitory.model.Complaint;
import com.app.dormitory.model.StaffMember;
import com.bumptech.glide.Glide;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class ComplaintDetailActivity extends AppCompatActivity {

    public static final String EXTRA_COMPLAINT_ID = "extra_complaint_id";

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault());

    private static final String[] MANAGER_STATUSES = {
            Constants.COMPLAINT_STATUS_ASSIGNED,
            Constants.COMPLAINT_STATUS_IN_PROGRESS,
            Constants.COMPLAINT_STATUS_RESOLVED,
            Constants.COMPLAINT_STATUS_CLOSED
    };

    private static final String[] MAINTENANCE_STATUSES = {
            Constants.COMPLAINT_STATUS_IN_PROGRESS,
            Constants.COMPLAINT_STATUS_RESOLVED
    };

    private OpsActivityComplaintDetailBinding binding;
    private OpsViewModel opsViewModel;
    private final List<StaffMember> maintenanceStaff = new ArrayList<>();

    private String complaintId;
    private String selectedStaffId = null;
    private String selectedStatus = "";
    private boolean isUpdating = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = OpsActivityComplaintDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.complaintDetailRoot, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        complaintId = getIntent().getStringExtra(EXTRA_COMPLAINT_ID);
        if (TextUtils.isEmpty(complaintId)) {
            finish();
            return;
        }

        opsViewModel = new ViewModelProvider(this).get(OpsViewModel.class);

        binding.btnBackDetail.setOnClickListener(v -> finish());
        binding.etAssignStaff.setOnClickListener(v -> showStaffPicker());
        binding.tilAssignStaff.setEndIconOnClickListener(v -> showStaffPicker());
        binding.etNewStatus.setOnClickListener(v -> showStatusPicker());
        binding.tilNewStatus.setEndIconOnClickListener(v -> showStatusPicker());

        binding.btnUpdateComplaint.setOnClickListener(v -> {
            if (!isUpdating) {
                handleUpdate();
            }
        });

        observeViewModel();
        opsViewModel.loadComplaintDetail(complaintId);

        String role = SessionManager.getInstance().getRole();
        if (isManagerRole(role)) {
            opsViewModel.loadMaintenanceStaff();
        }
    }

    private void observeViewModel() {
        opsViewModel.getComplaintDetailState().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbDetailLoading.setVisibility(View.VISIBLE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS && resource.getData() != null) {
                binding.pbDetailLoading.setVisibility(View.GONE);
                bindComplaint(resource.getData());
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbDetailLoading.setVisibility(View.GONE);
                Toast.makeText(this, "Không thể tải chi tiết khiếu nại", Toast.LENGTH_SHORT).show();
            }
        });

        opsViewModel.getMaintenanceListState().observe(this, resource -> {
            if (resource != null && resource.getStatus() == Resource.Status.SUCCESS && resource.getData() != null) {
                maintenanceStaff.clear();
                maintenanceStaff.addAll(resource.getData());
            }
        });

        opsViewModel.getUpdateComplaintEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                setUpdating(true);
            } else if (resource.getStatus() == Resource.Status.SUCCESS) {
                setUpdating(false);
                Toast.makeText(this, "Đã cập nhật khiếu nại", Toast.LENGTH_SHORT).show();
                opsViewModel.loadComplaintDetail(complaintId);
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                setUpdating(false);
                binding.tvUpdateError.setText(mapError(resource.getMessage()));
                binding.tvUpdateError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void bindComplaint(Complaint item) {
        binding.tvDetailType.setText(formatComplaintType(item.getType()));
        String room = TextUtils.isEmpty(item.getRoomId()) ? "Chưa xếp phòng" : "Phòng " + item.getRoomId();
        String student = TextUtils.isEmpty(item.getStudentName()) ? item.getStudentId() : item.getStudentName();
        binding.tvDetailMeta.setText(room + " · " + student);

        long millis = item.getComplaintTimeMillis();
        binding.tvDetailDate.setText(millis > 0 ? "Gửi lúc: " + DATE_FORMATTER.format(Instant.ofEpochMilli(millis)) : "");
        binding.tvDetailDesc.setText(item.getDescription());

        if (!TextUtils.isEmpty(item.getEvidenceImageUrl())) {
            binding.ivDetailEvidence.setVisibility(View.VISIBLE);
            Glide.with(this)
                    .load(item.getEvidenceImageUrl())
                    .placeholder(R.drawable.bg_dashed_box)
                    .error(R.drawable.bg_error_banner)
                    .centerCrop()
                    .into(binding.ivDetailEvidence);
        } else {
            binding.ivDetailEvidence.setVisibility(View.GONE);
        }

        String staffInfo = TextUtils.isEmpty(item.getStaffName())
                ? "Nhân viên xử lý: Chưa phân công"
                : "Nhân viên xử lý: " + item.getStaffName();
        binding.tvDetailStaff.setText(staffInfo);

        if (!TextUtils.isEmpty(item.getResolutionNote())) {
            binding.tvDetailResolution.setVisibility(View.VISIBLE);
            binding.tvDetailResolution.setText("Ghi chú xử lý: " + item.getResolutionNote());
            binding.etResolutionNote.setText(item.getResolutionNote());
        } else {
            binding.tvDetailResolution.setVisibility(View.GONE);
        }

        applyStatusBadge(item.getStatus());

        String role = SessionManager.getInstance().getRole();
        boolean isClosed = Constants.COMPLAINT_STATUS_CLOSED.equals(item.getStatus());
        if (isClosed) {
            binding.actionPanel.setVisibility(View.GONE);
            binding.tvClosedNotice.setVisibility(View.VISIBLE);
        } else if (Constants.ROLE_STUDENT.equals(role)) {
            binding.actionPanel.setVisibility(View.GONE);
            binding.tvClosedNotice.setVisibility(View.GONE);
        } else {
            binding.tvClosedNotice.setVisibility(View.GONE);
            binding.actionPanel.setVisibility(View.VISIBLE);
            boolean manager = isManagerRole(role);
            binding.tilAssignStaff.setVisibility(manager ? View.VISIBLE : View.GONE);
            if (!TextUtils.isEmpty(item.getStaffName())) {
                binding.etAssignStaff.setText(item.getStaffName());
            }
        }
    }

    private void showStaffPicker() {
        if (maintenanceStaff.isEmpty()) {
            Toast.makeText(this, "Chưa có nhân viên bảo trì trong danh bạ staff", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[maintenanceStaff.size()];
        for (int i = 0; i < maintenanceStaff.size(); i++) {
            StaffMember s = maintenanceStaff.get(i);
            String extra = !TextUtils.isEmpty(s.getSpecialty()) ? " (" + s.getSpecialty() + ")" : "";
            labels[i] = s.getName() + extra;
        }
        new AlertDialog.Builder(this)
                .setTitle("Chọn nhân viên bảo trì")
                .setItems(labels, (dialog, which) -> {
                    StaffMember chosen = maintenanceStaff.get(which);
                    selectedStaffId = chosen.getId();
                    binding.etAssignStaff.setText(labels[which]);
                    if (TextUtils.isEmpty(selectedStatus)) {
                        selectedStatus = Constants.COMPLAINT_STATUS_ASSIGNED;
                        binding.etNewStatus.setText(selectedStatus);
                    }
                })
                .show();
    }

    private void showStatusPicker() {
        String role = SessionManager.getInstance().getRole();
        String[] options = isManagerRole(role) ? MANAGER_STATUSES : MAINTENANCE_STATUSES;
        new AlertDialog.Builder(this)
                .setTitle("Chọn trạng thái mới")
                .setItems(options, (dialog, which) -> {
                    selectedStatus = options[which];
                    binding.etNewStatus.setText(selectedStatus);
                    binding.tilNewStatus.setError(null);
                })
                .show();
    }

    private void handleUpdate() {
        binding.tvUpdateError.setVisibility(View.GONE);
        binding.tilNewStatus.setError(null);

        if (TextUtils.isEmpty(selectedStatus)) {
            binding.tilNewStatus.setError("Vui lòng chọn trạng thái mới");
            return;
        }

        String note = binding.etResolutionNote.getText() == null
                ? null
                : binding.etResolutionNote.getText().toString().trim();
        if (TextUtils.isEmpty(note)) {
            note = null;
        }

        opsViewModel.updateComplaint(complaintId, selectedStaffId, selectedStatus, note);
    }

    private void setUpdating(boolean updating) {
        isUpdating = updating;
        binding.btnUpdateComplaint.setEnabled(!updating);
        binding.tvUpdateComplaint.setVisibility(updating ? View.INVISIBLE : View.VISIBLE);
        binding.pbUpdateComplaint.setVisibility(updating ? View.VISIBLE : View.GONE);
    }

    private boolean isManagerRole(String role) {
        return Constants.ROLE_ADMIN.equals(role)
                || Constants.ROLE_SUPERVISOR.equals(role)
                || Constants.ROLE_WARDEN.equals(role);
    }

    private void applyStatusBadge(String status) {
        int textRes;
        String label;
        if (Constants.COMPLAINT_STATUS_RESOLVED.equals(status)) {
            textRes = R.color.status_approved_text;
            label = getString(R.string.ops_status_resolved);
        } else if (Constants.COMPLAINT_STATUS_CLOSED.equals(status)) {
            textRes = R.color.status_closed_text;
            label = getString(R.string.ops_status_closed);
        } else if (Constants.COMPLAINT_STATUS_ASSIGNED.equals(status)) {
            textRes = R.color.status_info_text;
            label = getString(R.string.ops_status_assigned);
        } else if (Constants.COMPLAINT_STATUS_IN_PROGRESS.equals(status)) {
            textRes = R.color.status_info_text;
            label = getString(R.string.ops_status_in_progress);
        } else {
            textRes = R.color.status_pending_text;
            label = getString(R.string.ops_status_open);
        }
        int color = ContextCompat.getColor(this, textRes);
        binding.viewDetailStatusDot.setBackgroundTintList(ColorStateList.valueOf(color));
        binding.tvDetailStatus.setText(label);
        binding.tvDetailStatus.setTextColor(color);
    }

    private String formatComplaintType(String type) {
        if (type == null) {
            return "Sự cố khác";
        }
        switch (type) {
            case Constants.COMPLAINT_TYPE_ELECTRICAL:
                return "Điện";
            case Constants.COMPLAINT_TYPE_PLUMBING:
                return "Nước";
            case Constants.COMPLAINT_TYPE_FURNITURE:
                return "Nội thất";
            case Constants.COMPLAINT_TYPE_CLEANING:
                return "Vệ sinh";
            case Constants.COMPLAINT_TYPE_WIFI:
                return "Mạng / Wifi";
            default:
                return "Sự cố khác";
        }
    }

    private String mapError(String code) {
        if (Constants.ERR_ALREADY_CLOSED.equals(code)) {
            return getString(R.string.ops_closed_notice);
        }
        if (Constants.ERR_STAFF_NOT_FOUND.equals(code)) {
            return "Không tìm thấy nhân viên bảo trì được chọn.";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Bạn không có quyền cập nhật phiếu khiếu nại này.";
        }
        return code != null ? code : "Cập nhật thất bại. Vui lòng thử lại.";
    }
}
