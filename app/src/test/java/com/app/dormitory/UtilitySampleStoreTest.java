package com.app.dormitory;

import com.app.dormitory.core.Constants;
import com.app.dormitory.core.ResultCallback;
import com.app.dormitory.feature.booking.data.BookingFacilityCatalog;
import com.app.dormitory.feature.booking.data.BookingSampleStore;
import com.app.dormitory.feature.booking.ui.BookingUiFormatter;
import com.app.dormitory.feature.ops.data.OpsSampleStore;
import com.app.dormitory.model.Complaint;
import com.app.dormitory.model.FacilityAppointment;
import com.app.dormitory.model.GuestRoomBooking;
import com.app.dormitory.model.Room;
import com.google.firebase.firestore.ListenerRegistration;

import org.junit.Test;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class UtilitySampleStoreTest {

    @Test
    public void bookingSampleFacilities_buildsSortedDatasetAndFiltersByMultipleOwnIds() {
        LocalDate baseDate = LocalDate.of(2026, 12, 19);
        List<FacilityAppointment> list =
                BookingSampleStore.buildSampleFacilities("22110001", "Nguyễn Văn A", baseDate);

        assertEquals(6, list.size());
        assertEquals(Constants.FACILITY_GYM, list.get(0).getType());
        assertEquals("08:00", list.get(0).getTime());
        assertEquals(Constants.FACILITY_STUDY_HALL, list.get(2).getType());

        Set<String> ownIds = new HashSet<>(Arrays.asList("uid-123", "22110001"));
        List<FacilityAppointment> mine =
                BookingSampleStore.filterFacilities(list, null, null, ownIds, null);
        assertEquals(2, mine.size());

        List<FacilityAppointment> gymOnly =
                BookingSampleStore.filterFacilities(list, Constants.FACILITY_GYM, baseDate.toString(), null, null);
        assertEquals(2, gymOnly.size());

        BookingFacilityCatalog.SlotAvailability gymAvail = BookingFacilityCatalog.computeAvailability(
                Constants.FACILITY_GYM, baseDate.toString(), "08:00", list);
        assertEquals(20, gymAvail.totalCapacity);
        assertEquals(1, gymAvail.approvedCount);
        assertEquals(1, gymAvail.pendingCount);
        assertEquals(18, gymAvail.remainingSlots);

        BookingFacilityCatalog.SlotAvailability laundryAvail = BookingFacilityCatalog.computeAvailability(
                Constants.FACILITY_LAUNDRY, baseDate.plusDays(1).toString(), "09:30", list);
        assertEquals(6, laundryAvail.totalCapacity);
        assertEquals(4, laundryAvail.remainingSlots);
        assertTrue(laundryAvail.isUnitApproved("Máy 01"));
        assertTrue(laundryAvail.isUnitPending("Máy 03"));
        assertFalse(laundryAvail.isUnitApproved("Máy 02"));
    }

    @Test
    public void bookingFallback_supportsCreateApproveConflictAndGuestAllocation() {
        String sessionKey = "test-session-booking-1";
        AtomicReference<List<FacilityAppointment>> latestFacilities = new AtomicReference<>();
        ListenerRegistration facReg = BookingSampleStore.observeLocalFacilities(
                sessionKey, "22110001", "Nguyễn Văn A", null, null, null, null,
                new ResultCallback<List<FacilityAppointment>>() {
                    @Override
                    public void onSuccess(List<FacilityAppointment> data) {
                        latestFacilities.set(data);
                    }

                    @Override
                    public void onError(String errorMessage) {
                        throw new AssertionError(errorMessage);
                    }
                });

        assertNotNull(latestFacilities.get());
        assertEquals(6, latestFacilities.get().size());
        assertTrue(BookingSampleStore.consumeFallbackNotice());
        assertFalse(BookingSampleStore.consumeFallbackNotice());

        // Booking the same APPROVED laundry machine (Máy 01 at tomorrow 09:30) conflicts
        FacilityAppointment conflict = new FacilityAppointment();
        conflict.setStudentId("22110001");
        conflict.setStudentName("Nguyễn Văn A");
        conflict.setType(Constants.FACILITY_LAUNDRY);
        conflict.setDate(LocalDate.now().plusDays(1).toString());
        conflict.setTime("09:30");
        conflict.setDuration(45);
        conflict.setResourceLabel("Máy 01");

        AtomicReference<String> addErr = new AtomicReference<>();
        BookingSampleStore.addLocalFacility(sessionKey, "22110001", "Nguyễn Văn A", conflict,
                new ResultCallback<Void>() {
                    @Override
                    public void onSuccess(Void data) {
                    }

                    @Override
                    public void onError(String errorMessage) {
                        addErr.set(errorMessage);
                    }
                });
        assertEquals(Constants.ERR_SLOT_CONFLICT, addErr.get());

        // Booking a different free machine (Máy 02) or GYM slot with remaining capacity succeeds
        FacilityAppointment valid = new FacilityAppointment();
        valid.setStudentId("22110001");
        valid.setStudentName("Nguyễn Văn A");
        valid.setType(Constants.FACILITY_SPORTS);
        valid.setDate(LocalDate.now().plusDays(4).toString());
        valid.setTime("18:00");
        valid.setDuration(60);
        valid.setResourceLabel("Sân 02 - Bóng chuyền");

        BookingSampleStore.addLocalFacility(sessionKey, "22110001", "Nguyễn Văn A", valid,
                new ResultCallback<Void>() {
                    @Override
                    public void onSuccess(Void data) {
                    }

                    @Override
                    public void onError(String errorMessage) {
                        throw new AssertionError(errorMessage);
                    }
                });
        assertEquals(7, latestFacilities.get().size());

        // Guest rooms fallback allocation removes room from vacant list
        AtomicReference<List<Room>> vacantRooms = new AtomicReference<>();
        ListenerRegistration roomReg = BookingSampleStore.observeLocalVacantGuestRooms(
                sessionKey, "22110001", "Nguyễn Văn A", new ResultCallback<List<Room>>() {
                    @Override
                    public void onSuccess(List<Room> data) {
                        vacantRooms.set(data);
                    }

                    @Override
                    public void onError(String errorMessage) {
                        throw new AssertionError(errorMessage);
                    }
                });
        assertEquals(2, vacantRooms.get().size());

        AtomicReference<List<GuestRoomBooking>> guestBookings = new AtomicReference<>();
        ListenerRegistration guestReg = BookingSampleStore.observeLocalGuestBookings(
                sessionKey, "22110001", "Nguyễn Văn A", null, null,
                new ResultCallback<List<GuestRoomBooking>>() {
                    @Override
                    public void onSuccess(List<GuestRoomBooking> data) {
                        guestBookings.set(data);
                    }

                    @Override
                    public void onError(String errorMessage) {
                        throw new AssertionError(errorMessage);
                    }
                });
        assertEquals(3, guestBookings.get().size());

        BookingSampleStore.allocateLocalGuestRoom("sample_guest_approved_22110001", "G01-102",
                new ResultCallback<Void>() {
                    @Override
                    public void onSuccess(Void data) {
                    }

                    @Override
                    public void onError(String errorMessage) {
                        throw new AssertionError(errorMessage);
                    }
                });
        assertEquals(1, vacantRooms.get().size());
        assertEquals("G01-101", vacantRooms.get().get(0).getRoomId());

        facReg.remove();
        roomReg.remove();
        guestReg.remove();
    }

    @Test
    public void opsSampleComplaints_sortsDescendingAndSupportsLocalWorkflow() {
        String sessionKey = "test-session-ops-1";
        AtomicReference<List<Complaint>> latest = new AtomicReference<>();
        ListenerRegistration reg = OpsSampleStore.observeLocalComplaints(
                sessionKey, "uid-sv-1", "Trần Bình", "D02-302",
                "staff-1", "Kỹ thuật Minh",
                Collections.singleton("uid-sv-1"), null, null,
                new ResultCallback<List<Complaint>>() {
                    @Override
                    public void onSuccess(List<Complaint> data) {
                        latest.set(data);
                    }

                    @Override
                    public void onError(String errorMessage) {
                        throw new AssertionError(errorMessage);
                    }
                });

        assertNotNull(latest.get());
        assertEquals(3, latest.get().size());
        assertTrue(latest.get().get(0).getComplaintTimeMillis()
                >= latest.get().get(1).getComplaintTimeMillis());
        assertTrue(latest.get().get(1).getComplaintTimeMillis()
                >= latest.get().get(2).getComplaintTimeMillis());

        Complaint extra = new Complaint();
        extra.setStudentId("uid-sv-1");
        extra.setStudentName("Trần Bình");
        extra.setRoomId("D02-302");
        extra.setType(Constants.COMPLAINT_TYPE_FURNITURE);
        extra.setDescription("Cửa tủ quần áo bị lệch bản lề không đóng khít.");

        OpsSampleStore.addLocalComplaint(sessionKey, extra, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
            }

            @Override
            public void onError(String errorMessage) {
                throw new AssertionError(errorMessage);
            }
        });
        assertEquals(4, latest.get().size());
        String newId = latest.get().get(0).getComplaintId();

        OpsSampleStore.updateLocalComplaint(
                newId, "staff-1", "Kỹ thuật Minh",
                Constants.COMPLAINT_STATUS_RESOLVED, "Đã chỉnh lại bản lề tủ.",
                new ResultCallback<Void>() {
                    @Override
                    public void onSuccess(Void data) {
                    }

                    @Override
                    public void onError(String errorMessage) {
                        throw new AssertionError(errorMessage);
                    }
                });

        Complaint updated = OpsSampleStore.getLocalComplaintById(sessionKey, newId);
        assertNotNull(updated);
        assertEquals(Constants.COMPLAINT_STATUS_RESOLVED, updated.getStatus());
        assertEquals("Đã chỉnh lại bản lề tủ.", updated.getResolutionNote());

        reg.remove();
    }

    @Test
    public void bookingDetailObservers_andFormattersWorkCorrectly() {
        assertEquals("08:00 - 09:00", BookingUiFormatter.formatTimeRange("08:00", 60));
        assertEquals("23:30 - 00:30", BookingUiFormatter.formatTimeRange("23:30", 60));
        assertEquals("2026-12-22", BookingUiFormatter.formatCheckoutDate("2026-12-20", 2));
        assertEquals("Nguyễn Văn A • 22110001",
                BookingUiFormatter.formatPersonDisplay("Nguyễn Văn A", "22110001"));

        String sessionKey = "test-session-detail-1";
        AtomicReference<FacilityAppointment> detailFac = new AtomicReference<>();
        AtomicReference<String> facErr = new AtomicReference<>();
        ListenerRegistration facDetailReg = BookingSampleStore.observeLocalFacilityById(
                sessionKey, "22110001", "Nguyễn Văn A", "sample_fac_gym_22110001",
                new ResultCallback<FacilityAppointment>() {
                    @Override
                    public void onSuccess(FacilityAppointment data) {
                        detailFac.set(data);
                    }

                    @Override
                    public void onError(String errorMessage) {
                        facErr.set(errorMessage);
                    }
                });

        assertNotNull(detailFac.get());
        assertEquals(Constants.STATUS_PENDING, detailFac.get().getStatus());

        BookingSampleStore.reviewLocalFacility(
                "sample_fac_gym_22110001", "SUP-99", Constants.STATUS_APPROVED, null,
                new ResultCallback<Void>() {
                    @Override
                    public void onSuccess(Void data) {
                    }

                    @Override
                    public void onError(String errorMessage) {
                        throw new AssertionError(errorMessage);
                    }
                });
        assertEquals(Constants.STATUS_APPROVED, detailFac.get().getStatus());
        assertEquals("SUP-99", detailFac.get().getSupervisorId());

        AtomicReference<GuestRoomBooking> detailGuest = new AtomicReference<>();
        ListenerRegistration guestDetailReg = BookingSampleStore.observeLocalGuestBookingById(
                sessionKey, "22110001", "Nguyễn Văn A", "sample_guest_pending_22110001",
                new ResultCallback<GuestRoomBooking>() {
                    @Override
                    public void onSuccess(GuestRoomBooking data) {
                        detailGuest.set(data);
                    }

                    @Override
                    public void onError(String errorMessage) {
                        throw new AssertionError(errorMessage);
                    }
                });
        assertNotNull(detailGuest.get());
        assertEquals(Constants.STATUS_PENDING, detailGuest.get().getApprovalStatus());

        BookingSampleStore.reviewLocalGuestBooking(
                "sample_guest_pending_22110001", "WARDEN-99", Constants.STATUS_APPROVED,
                new ResultCallback<Void>() {
                    @Override
                    public void onSuccess(Void data) {
                    }

                    @Override
                    public void onError(String errorMessage) {
                        throw new AssertionError(errorMessage);
                    }
                });
        assertEquals(Constants.STATUS_APPROVED, detailGuest.get().getApprovalStatus());
        assertEquals("WARDEN-99", detailGuest.get().getWardenId());

        facDetailReg.remove();
        guestDetailReg.remove();
    }
}

