package com.app.dormitory.feature.booking.ui;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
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
import com.app.dormitory.databinding.BkgActivityGuestBookingDetailBinding;
import com.app.dormitory.databinding.BkgItemDetailRowBinding;
import com.app.dormitory.feature.booking.viewmodel.BookingViewModel;
import com.app.dormitory.model.GuestRoomBooking;

public class GuestBookingDetailActivity extends AppCompatActivity {

    public static final String EXTRA_BOOKING_ID = "extra_booking_id";

    private BkgActivityGuestBookingDetailBinding binding;
    private BookingViewModel viewModel;
    private String bookingId;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = BkgActivityGuestBookingDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootGuestDetail, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        bookingId = getIntent().getStringExtra(EXTRA_BOOKING_ID);
        if (TextUtils.isEmpty(bookingId)) {
            finish();
            return;
        }

        viewModel = new ViewModelProvider(this).get(BookingViewModel.class);
        binding.btnBackGuestDetail.setOnClickListener(v -> finish());

        observeViewModel();
        viewModel.loadGuestBookingDetail(bookingId);
    }

    private void observeViewModel() {
        viewModel.getGuestBookingDetailState().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.LOADING) {
                binding.pbGuestDetail.setVisibility(View.VISIBLE);
                binding.scrollGuestDetail.setVisibility(View.GONE);
                binding.tvGuestDetailError.setVisibility(View.GONE);
            } else if (resource.getStatus() == Resource.Status.SUCCESS && resource.getData() != null) {
                binding.pbGuestDetail.setVisibility(View.GONE);
                binding.tvGuestDetailError.setVisibility(View.GONE);
                binding.scrollGuestDetail.setVisibility(View.VISIBLE);
                bindBooking(resource.getData());
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                binding.pbGuestDetail.setVisibility(View.GONE);
                binding.scrollGuestDetail.setVisibility(View.GONE);
                binding.tvGuestDetailError.setText(
                        Constants.ERR_PERMISSION_DENIED.equals(resource.getMessage())
                                ? R.string.bkg_error_load_permission
                                : R.string.bkg_detail_not_found);
                binding.tvGuestDetailError.setVisibility(View.VISIBLE);
            }
        });

        viewModel.getReviewGuestEvent().observe(this, resource -> {
            if (resource == null) {
                return;
            }
            if (resource.getStatus() == Resource.Status.SUCCESS) {
                viewModel.consumeReviewGuestEvent();
                Toast.makeText(this, "Đã cập nhật duyệt đơn phòng khách", Toast.LENGTH_SHORT).show();
            } else if (resource.getStatus() == Resource.Status.ERROR) {
                viewModel.consumeReviewGuestEvent();
                Toast.makeText(this, mapReviewError(resource.getMessage()), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void bindBooking(@NonNull GuestRoomBooking item) {
        String checkin = !TextUtils.isEmpty(item.getBookingDate()) ? item.getBookingDate() : "—";
        String checkout = BookingUiFormatter.formatCheckoutDate(item.getBookingDate(), item.getDuration());
        String durationStr = item.getDuration() + " ngày";

        BookingUiFormatter.applyGuestStatusInline(
                binding.viewGuestDetailStatusDot, binding.tvGuestDetailStatus, item.getApprovalStatus());
        binding.tvGuestDetailHighlight.setText(durationStr);
        binding.tvGuestDetailSubtitle.setText("Nhận phòng " + checkin + " · Trả dự kiến " + checkout);

        bindRow(binding.rowGuestBookingId, getString(R.string.bkg_detail_label_booking_id),
                !TextUtils.isEmpty(item.getBookingId()) ? item.getBookingId() : "—", true);
        bindRow(binding.rowGuestRequester, getString(R.string.bkg_detail_label_student),
                BookingUiFormatter.formatPersonDisplay(item.getRequesterName(), item.getRequesterId()), true);
        bindRow(binding.rowGuestCheckin, getString(R.string.bkg_detail_label_checkin), checkin, true);
        bindRow(binding.rowGuestCheckout, getString(R.string.bkg_detail_label_checkout), checkout, true);
        bindRow(binding.rowGuestDuration, getString(R.string.bkg_detail_label_duration_days), durationStr, true);
        bindRow(binding.rowGuestRequestedRoom, getString(R.string.bkg_detail_label_requested_room),
                !TextUtils.isEmpty(item.getRequestedRoomId())
                        ? item.getRequestedRoomId()
                        : getString(R.string.bkg_detail_unassigned_room), true);
        bindRow(binding.rowGuestAllocatedRoom, getString(R.string.bkg_detail_label_allocated_room),
                !TextUtils.isEmpty(item.getAllocatedRoomId())
                        ? item.getAllocatedRoomId()
                        : getString(R.string.bkg_detail_not_allocated), true);
        bindRow(binding.rowGuestWarden, getString(R.string.bkg_detail_label_warden),
                !TextUtils.isEmpty(item.getWardenId())
                        ? item.getWardenId()
                        : getString(R.string.bkg_detail_not_reviewed), false);

        String role = SessionManager.getInstance().getRole();
        boolean isWardenOrAdmin = Constants.ROLE_WARDEN.equals(role) || Constants.ROLE_ADMIN.equals(role);
        String status = item.getApprovalStatus();
        boolean showReview = isWardenOrAdmin && Constants.STATUS_PENDING.equals(status);
        boolean showAllocate = isWardenOrAdmin && Constants.STATUS_APPROVED.equals(status);

        binding.groupGuestReview.setVisibility(showReview ? View.VISIBLE : View.GONE);
        binding.btnDetailAllocateGuest.setVisibility(showAllocate ? View.VISIBLE : View.GONE);
        binding.cardGuestActions.setVisibility((showReview || showAllocate) ? View.VISIBLE : View.GONE);

        String wardenId = getWardenId();
        binding.btnDetailApproveGuest.setOnClickListener(v ->
                viewModel.reviewGuestBooking(item.getBookingId(), wardenId, Constants.STATUS_APPROVED));
        binding.btnDetailRejectGuest.setOnClickListener(v ->
                viewModel.reviewGuestBooking(item.getBookingId(), wardenId, Constants.STATUS_REJECTED));
        binding.btnDetailAllocateGuest.setOnClickListener(v ->
                AllocateGuestDialogFragment.newInstance(item.getBookingId())
                        .show(getSupportFragmentManager(), "allocate_guest_detail"));
    }

    private void bindRow(@NonNull BkgItemDetailRowBinding row,
                         @NonNull String label,
                         @NonNull String value,
                         boolean showDivider) {
        row.tvDetailLabel.setText(label);
        row.tvDetailValue.setText(value);
        row.detailRowDivider.setVisibility(showDivider ? View.VISIBLE : View.GONE);
    }

    @NonNull
    private String getWardenId() {
        SessionManager session = SessionManager.getInstance();
        if (!TextUtils.isEmpty(session.getProfileId())) {
            return session.getProfileId();
        }
        return session.getUid() != null ? session.getUid() : "";
    }

    @NonNull
    private String mapReviewError(@Nullable String code) {
        if (Constants.ERR_INVALID_STATE.equals(code)) {
            return "Đơn không còn ở trạng thái chờ duyệt.";
        }
        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
            return "Chỉ Warden hoặc Admin được phép duyệt đơn.";
        }
        return code != null ? code : "Không thể duyệt đơn.";
    }
}

