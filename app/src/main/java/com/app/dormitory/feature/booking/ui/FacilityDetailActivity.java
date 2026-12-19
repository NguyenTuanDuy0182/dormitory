package com.app.dormitory.feature.booking.ui;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.app.dormitory.R;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.databinding.BkgActivityFacilityDetailBinding;
import com.app.dormitory.databinding.BkgItemDetailRowBinding;
import com.app.dormitory.feature.booking.data.BookingFacilityCatalog;
import com.app.dormitory.feature.booking.viewmodel.BookingViewModel;
import com.app.dormitory.model.FacilityAppointment;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class FacilityDetailActivity extends AppCompatActivity {

    public static final String EXTRA_APPOINTMENT_ID = "extra_appointment_id";

    private BkgActivityFacilityDetailBinding binding;
    private BookingViewModel viewModel;
    private String appointmentId;
    private boolean closingAfterCancel = false;

    @Nullable
    private FacilityAppointment currentAppointment;
    @Nullable
    private String loadedSlotKey;
    private List<FacilityAppointment> slotDayAppointments = Collections.emptyList();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = BkgActivityFacilityDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootFacilityDetail, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        appointmentId = getIntent().getStringExtra(EXTRA_APPOINTMENT_ID);
        if (TextUtils.isEmpty(appointmentId)) {
            finish();
            return;
        }

        viewModel = new ViewModelProvider(this).get(BookingViewModel.class);
        binding.btnBackFacilityDetail.setOnClickListener(v -> finish());

        observeViewModel();
        viewModel.loadFacilityDetail(appointmentId);
    }

    private void observeViewModel() {
        viewModel.getFacilityDetailState().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbFacilityDetail.setVisibility(View.VISIBLE);
                binding.scrollFacilityDetail.setVisibility(View.GONE);
                binding.tvFacilityDetailError.setVisibility(View.GONE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS && resource.getData() != null) {
                binding.pbFacilityDetail.setVisibility(View.GONE);
                binding.tvFacilityDetailError.setVisibility(View.GONE);
                binding.scrollFacilityDetail.setVisibility(View.VISIBLE);
                bindAppointment(resource.getData());
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                if (closingAfterCancel) {
                    return;
                }
                binding.pbFacilityDetail.setVisibility(View.GONE);
                binding.scrollFacilityDetail.setVisibility(View.GONE);
                binding.tvFacilityDetailError.setText(
                        Constants.ERR_PERMISSION_DENIED.equals(resource.getMessage())
                                ? R.string.bkg_error_load_permission
                                : R.string.bkg_detail_not_found);
                binding.tvFacilityDetailError.setVisibility(View.VISIBLE);
            }
        });

        viewModel.getFacilitiesState().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS && resource.getData() != null) {
                slotDayAppointments = resource.getData();
                renderSlotAndResourceRows();
            }
        });

        viewModel.getReviewFacilityEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS) {
                viewModel.consumeReviewFacilityEvent();
                Toast.makeText(this, "Đã cập nhật trạng thái duyệt lịch", Toast.LENGTH_SHORT).show();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                viewModel.consumeReviewFacilityEvent();
                Toast.makeText(this, mapReviewError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });

        viewModel.getCancelFacilityEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS) {
                closingAfterCancel = true;
                viewModel.consumeCancelFacilityEvent();
                Toast.makeText(this, "Đã hủy lịch tiện ích", Toast.LENGTH_SHORT).show();
                finish();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                viewModel.consumeCancelFacilityEvent();
                String msg = Constants.ERR_CANNOT_CANCEL_APPROVED.equals(resource.getMessage())
                        ? "Không thể hủy lịch đã được duyệt."
                        : (resource.getMessage() != null ? resource.getMessage() : "Không thể hủy lịch.");
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void bindAppointment(@NonNull FacilityAppointment item) {
        currentAppointment = item;
        String slotKey = item.getType() + "|" + item.getDate();
        if (!slotKey.equals(loadedSlotKey) && !TextUtils.isEmpty(item.getType()) && !TextUtils.isEmpty(item.getDate())) {
            loadedSlotKey = slotKey;
            viewModel.loadFacilities(item.getType(), item.getDate(), null);
        }

        String typeLabel = BookingUiFormatter.formatFacilityType(this, item.getType());
        String timeRange = BookingUiFormatter.formatTimeRange(item.getTime(), item.getDuration());
        String dateStr = !TextUtils.isEmpty(item.getDate()) ? item.getDate() : "—";

        binding.tvFacilityDetailPill.setText(typeLabel);
        BookingUiFormatter.applyFacilityStatusInline(
                binding.viewFacilityDetailStatusDot, binding.tvFacilityDetailStatus, item.getStatus());

        String titleText = !TextUtils.isEmpty(item.getResourceLabel())
                ? typeLabel + " · " + item.getResourceLabel().trim()
                : typeLabel;
        binding.tvFacilityDetailTitle.setText(titleText);
        binding.tvFacilityDetailHighlight.setText(timeRange);
        binding.tvFacilityDetailSubtitle.setText(dateStr + " · " + item.getDuration() + " phút");

        bindRow(binding.rowFacilityId, getString(R.string.bkg_detail_label_id),
                !TextUtils.isEmpty(item.getAppointmentId()) ? item.getAppointmentId() : "—", true);
        bindRow(binding.rowFacilityType, getString(R.string.bkg_detail_label_type), typeLabel, true);
        bindRow(binding.rowFacilityDate, getString(R.string.bkg_detail_label_date), dateStr, true);
        bindRow(binding.rowFacilityTime, getString(R.string.bkg_detail_label_time), timeRange, true);

        renderSlotAndResourceRows();

        bindRow(binding.rowFacilityStudent, getString(R.string.bkg_detail_label_student),
                BookingUiFormatter.formatPersonDisplay(item.getStudentName(), item.getStudentId()), true);

        boolean hasReason = !TextUtils.isEmpty(item.getReviewReason());
        bindRow(binding.rowFacilitySupervisor, getString(R.string.bkg_detail_label_supervisor),
                !TextUtils.isEmpty(item.getSupervisorId())
                        ? item.getSupervisorId()
                        : getString(R.string.bkg_detail_not_reviewed),
                hasReason);

        if (hasReason) {
            binding.rowFacilityReason.getRoot().setVisibility(View.VISIBLE);
            bindRow(binding.rowFacilityReason, getString(R.string.bkg_detail_label_reason),
                    item.getReviewReason(), false);
        } else {
            binding.rowFacilityReason.getRoot().setVisibility(View.GONE);
        }

        binding.tvFacilityGuide.setText(BookingUiFormatter.formatFacilityGuide(this, item.getType()));

        SessionManager session = SessionManager.getInstance();
        String role = session.getRole();
        boolean isPending = Constants.STATUS_PENDING.equals(item.getStatus());
        boolean isOwner = !TextUtils.isEmpty(item.getStudentId())
                && (item.getStudentId().equals(session.getProfileId())
                || item.getStudentId().equals(session.getUid()));

        boolean showReview = isPending
                && (Constants.ROLE_SUPERVISOR.equals(role) || Constants.ROLE_ADMIN.equals(role));
        boolean showCancel = isPending && (isOwner || Constants.ROLE_ADMIN.equals(role));

        binding.groupFacilityReview.setVisibility(showReview ? View.VISIBLE : View.GONE);
        binding.btnDetailCancelFacility.setVisibility(showCancel ? View.VISIBLE : View.GONE);
        binding.cardFacilityActions.setVisibility((showReview || showCancel) ? View.VISIBLE : View.GONE);

        binding.btnDetailApproveFacility.setOnClickListener(v ->
                viewModel.reviewFacility(
                        item.getAppointmentId(), getSupervisorId(), Constants.STATUS_APPROVED, null));
        binding.btnDetailRejectFacility.setOnClickListener(v -> showRejectDialog(item));
        binding.btnDetailCancelFacility.setOnClickListener(v -> confirmCancel(item));
    }

    private void renderSlotAndResourceRows() {
        if (currentAppointment == null || binding == null) {
            return;
        }
        String type = currentAppointment.getType();
        BookingFacilityCatalog.SlotAvailability avail = BookingFacilityCatalog.computeAvailability(
                type, currentAppointment.getDate(), currentAppointment.getTime(), slotDayAppointments);
        String countText = String.format(Locale.ROOT, "%d/%d", avail.remainingSlots, avail.totalCapacity);

        if (BookingFacilityCatalog.isUnitBased(type)) {
            boolean isLaundry = Constants.FACILITY_LAUNDRY.equals(type);
            String unitValue = !TextUtils.isEmpty(currentAppointment.getResourceLabel())
                    ? currentAppointment.getResourceLabel().trim()
                    : getString(R.string.bkg_detail_unassigned_unit);
            binding.rowFacilityResource.getRoot().setVisibility(View.VISIBLE);
            bindRow(binding.rowFacilityResource,
                    getString(isLaundry ? R.string.bkg_detail_label_machine : R.string.bkg_detail_label_court),
                    unitValue, true);

            bindRow(binding.rowFacilitySlots,
                    getString(isLaundry
                            ? R.string.bkg_detail_label_machine_status
                            : R.string.bkg_detail_label_court_status),
                    countText, true);
        } else {
            binding.rowFacilityResource.getRoot().setVisibility(View.GONE);
            bindRow(binding.rowFacilitySlots,
                    getString(R.string.bkg_detail_label_remaining_slots),
                    countText, true);
        }
    }

    private void bindRow(@NonNull BkgItemDetailRowBinding row,
                         @NonNull String label,
                         @NonNull String value,
                         boolean showDivider) {
        row.tvDetailLabel.setText(label);
        row.tvDetailValue.setText(value);
        row.detailRowDivider.setVisibility(showDivider ? View.VISIBLE : View.GONE);
    }

    private void showRejectDialog(@NonNull FacilityAppointment appointment) {
        EditText reasonInput = new EditText(this);
        reasonInput.setHint(R.string.bkg_hint_reject_reason);
        new AlertDialog.Builder(this)
                .setTitle(R.string.bkg_btn_reject)
                .setView(reasonInput)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.bkg_btn_reject, (dialog, which) -> {
                    String reason = reasonInput.getText() != null
                            ? reasonInput.getText().toString().trim() : null;
                    viewModel.reviewFacility(
                            appointment.getAppointmentId(),
                            getSupervisorId(),
                            Constants.STATUS_REJECTED,
                            reason);
                })
                .show();
    }

    private void confirmCancel(@NonNull FacilityAppointment appointment) {
        String typeLabel = BookingUiFormatter.formatFacilityType(this, appointment.getType());
        String dateText = !TextUtils.isEmpty(appointment.getDate())
                ? appointment.getDate() : getString(R.string.bkg_placeholder_dash);
        String timeText = !TextUtils.isEmpty(appointment.getTime())
                ? appointment.getTime() : getString(R.string.bkg_placeholder_dash);
        new AlertDialog.Builder(this)
                .setTitle(R.string.bkg_confirm_cancel_title)
                .setMessage(getString(R.string.bkg_confirm_cancel_message,
                        typeLabel, dateText, timeText))
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.bkg_btn_cancel_booking, (dialog, which) ->
                        viewModel.cancelFacility(appointment.getAppointmentId()))
                .show();
    }

    @NonNull
    private String getSupervisorId() {
        SessionManager session = SessionManager.getInstance();
        if (!TextUtils.isEmpty(session.getProfileId())) {
            return session.getProfileId();
        }
        return session.getUid() != null ? session.getUid() : "";
    }

    @NonNull
    private String mapReviewError(@Nullable String code) {
        if (Constants.ERR_SLOT_CONFLICT.equals(code)) {
            return BookingFacilityCatalog.isUnitBased(currentAppointment != null ? currentAppointment.getType() : null)
                    ? "Máy / sân này đã có lịch khác được duyệt."
                    : "Khung giờ này đã đủ số lượng slot tối đa.";
        }
        if (Constants.ERR_ALREADY_REVIEWED.equals(code)) {
            return "Lịch hẹn này không còn ở trạng thái chờ duyệt.";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Chỉ Supervisor hoặc Admin được phép duyệt lịch.";
        }
        return code != null ? code : "Không thể duyệt lịch.";
    }
}
