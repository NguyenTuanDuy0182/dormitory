package com.app.dormitory.feature.booking.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.app.dormitory.core.Constants;
import com.app.dormitory.core.ResultCallback;
import com.app.dormitory.model.FacilityAppointment;
import com.app.dormitory.model.GuestRoomBooking;
import com.app.dormitory.model.Room;
import com.google.firebase.firestore.ListenerRegistration;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Provides deterministic sample booking data for Firestore seeding and an in-session
 * local fallback store when Firestore rejects access with PERMISSION_DENIED.
 */
public final class BookingSampleStore {

    public static final Comparator<FacilityAppointment> FACILITY_ORDER =
            Comparator.comparing(FacilityAppointment::getDate, Comparator.nullsLast(String::compareTo))
                    .thenComparing(FacilityAppointment::getTime, Comparator.nullsLast(String::compareTo));

    public static final Comparator<GuestRoomBooking> GUEST_BOOKING_ORDER =
            Comparator.comparing(GuestRoomBooking::getBookingDate, Comparator.nullsLast(String::compareTo))
                    .reversed();

    private static final Object LOCK = new Object();
    private static final Set<String> ATTEMPTED_FACILITY_SEEDS = new HashSet<>();
    private static final Set<String> ATTEMPTED_GUEST_SEEDS = new HashSet<>();
    private static final Set<String> ATTEMPTED_GUEST_ROOM_SEEDS = new HashSet<>();

    private static String activeSessionKey = "";
    private static boolean fallbackActive = false;
    private static boolean fallbackNoticePending = false;
    private static final List<FacilityAppointment> LOCAL_FACILITIES = new ArrayList<>();
    private static final List<GuestRoomBooking> LOCAL_GUEST_BOOKINGS = new ArrayList<>();
    private static final List<Room> LOCAL_GUEST_ROOMS = new ArrayList<>();

    private static final List<LocalFacilitySub> FACILITY_SUBS = new ArrayList<>();
    private static final List<LocalGuestSub> GUEST_SUBS = new ArrayList<>();
    private static final List<LocalFacilityDetailSub> FACILITY_DETAIL_SUBS = new ArrayList<>();
    private static final List<LocalGuestDetailSub> GUEST_DETAIL_SUBS = new ArrayList<>();
    private static final List<ResultCallback<List<Room>>> ROOM_SUBS = new ArrayList<>();

    private BookingSampleStore() {
    }

    /**
     * Builds realistic sample shared-facility appointments anchored around {@code baseDate}.
     */
    @NonNull
    public static List<FacilityAppointment> buildSampleFacilities(@NonNull String ownerId,
                                                                    @NonNull String ownerName,
                                                                    @NonNull LocalDate baseDate) {
        String cleanOwnerId = isBlank(ownerId) ? "22110001" : ownerId.trim();
        String cleanOwnerName = isBlank(ownerName) ? "Nguyễn Minh Tuấn" : ownerName.trim();
        String suffix = sanitizeId(cleanOwnerId);

        List<FacilityAppointment> list = new ArrayList<>();

        FacilityAppointment gym = new FacilityAppointment();
        gym.setAppointmentId("sample_fac_gym_" + suffix);
        gym.setStudentId(cleanOwnerId);
        gym.setStudentName(cleanOwnerName);
        gym.setType(Constants.FACILITY_GYM);
        gym.setDate(baseDate.toString());
        gym.setTime("08:00");
        gym.setDuration(60);
        gym.setStatus(Constants.STATUS_PENDING);
        list.add(gym);

        FacilityAppointment gymApproved = new FacilityAppointment();
        gymApproved.setAppointmentId("sample_fac_gym_shared");
        gymApproved.setStudentId("22110002");
        gymApproved.setStudentName("Trần Thảo Vy");
        gymApproved.setType(Constants.FACILITY_GYM);
        gymApproved.setDate(baseDate.toString());
        gymApproved.setTime("08:00");
        gymApproved.setDuration(60);
        gymApproved.setStatus(Constants.STATUS_APPROVED);
        gymApproved.setSupervisorId("SUP-01");
        list.add(gymApproved);

        FacilityAppointment study = new FacilityAppointment();
        study.setAppointmentId("sample_fac_study_" + suffix);
        study.setStudentId(cleanOwnerId);
        study.setStudentName(cleanOwnerName);
        study.setType(Constants.FACILITY_STUDY_HALL);
        study.setDate(baseDate.toString());
        study.setTime("14:00");
        study.setDuration(120);
        study.setStatus(Constants.STATUS_APPROVED);
        study.setSupervisorId("SUP-01");
        list.add(study);

        FacilityAppointment laundryApproved = new FacilityAppointment();
        laundryApproved.setAppointmentId("sample_fac_laundry_approved_shared");
        laundryApproved.setStudentId("22110002");
        laundryApproved.setStudentName("Trần Thảo Vy");
        laundryApproved.setType(Constants.FACILITY_LAUNDRY);
        laundryApproved.setDate(baseDate.plusDays(1).toString());
        laundryApproved.setTime("09:30");
        laundryApproved.setDuration(45);
        laundryApproved.setResourceLabel("Máy 01");
        laundryApproved.setStatus(Constants.STATUS_APPROVED);
        laundryApproved.setSupervisorId("SUP-01");
        list.add(laundryApproved);

        FacilityAppointment laundry = new FacilityAppointment();
        laundry.setAppointmentId("sample_fac_laundry_shared");
        laundry.setStudentId("22110003");
        laundry.setStudentName("Lê Hoàng Nam");
        laundry.setType(Constants.FACILITY_LAUNDRY);
        laundry.setDate(baseDate.plusDays(1).toString());
        laundry.setTime("09:30");
        laundry.setDuration(45);
        laundry.setResourceLabel("Máy 03");
        laundry.setStatus(Constants.STATUS_PENDING);
        list.add(laundry);

        FacilityAppointment sports = new FacilityAppointment();
        sports.setAppointmentId("sample_fac_sports_shared");
        sports.setStudentId("22110004");
        sports.setStudentName("Phạm Gia Huy");
        sports.setType(Constants.FACILITY_SPORTS);
        sports.setDate(baseDate.plusDays(2).toString());
        sports.setTime("17:00");
        sports.setDuration(90);
        sports.setResourceLabel("Sân 01 - Bóng chuyền");
        sports.setStatus(Constants.STATUS_REJECTED);
        sports.setSupervisorId("SUP-01");
        sports.setReviewReason("Sân bảo trì định kỳ");
        list.add(sports);

        sortFacilities(list);
        return list;
    }

    /**
     * Builds sample vacant guest rooms used for booking selection and allocation.
     */
    @NonNull
    public static List<Room> buildSampleGuestRooms() {
        List<Room> rooms = new ArrayList<>();
        rooms.add(new Room("G01-101", "G01", Constants.ROOM_TYPE_GUEST, 2, 0, Constants.ROOM_STATUS_VACANT));
        rooms.add(new Room("G01-102", "G01", Constants.ROOM_TYPE_GUEST, 2, 0, Constants.ROOM_STATUS_VACANT));
        return rooms;
    }

    /**
     * Builds sample guest-room bookings anchored around {@code baseDate}.
     */
    @NonNull
    public static List<GuestRoomBooking> buildSampleGuestBookings(@NonNull String requesterId,
                                                                  @NonNull String requesterName,
                                                                  @NonNull LocalDate baseDate) {
        String cleanRequesterId = isBlank(requesterId) ? "22110001" : requesterId.trim();
        String cleanRequesterName = isBlank(requesterName) ? "Nguyễn Minh Tuấn" : requesterName.trim();
        String suffix = sanitizeId(cleanRequesterId);

        List<GuestRoomBooking> list = new ArrayList<>();

        GuestRoomBooking pending = new GuestRoomBooking();
        pending.setBookingId("sample_guest_pending_" + suffix);
        pending.setRequesterId(cleanRequesterId);
        pending.setRequesterName(cleanRequesterName);
        pending.setRequestedRoomId("G01-101");
        pending.setBookingDate(baseDate.plusDays(1).toString());
        pending.setDuration(2);
        pending.setApprovalStatus(Constants.STATUS_PENDING);
        list.add(pending);

        GuestRoomBooking approved = new GuestRoomBooking();
        approved.setBookingId("sample_guest_approved_" + suffix);
        approved.setRequesterId(cleanRequesterId);
        approved.setRequesterName(cleanRequesterName);
        approved.setRequestedRoomId("G01-102");
        approved.setBookingDate(baseDate.plusDays(3).toString());
        approved.setDuration(3);
        approved.setApprovalStatus(Constants.STATUS_APPROVED);
        approved.setWardenId("WARDEN-01");
        list.add(approved);

        GuestRoomBooking allocated = new GuestRoomBooking();
        allocated.setBookingId("sample_guest_allocated_" + suffix);
        allocated.setRequesterId(cleanRequesterId);
        allocated.setRequesterName(cleanRequesterName);
        allocated.setRequestedRoomId("G01-101");
        allocated.setAllocatedRoomId("G01-101");
        allocated.setBookingDate(baseDate.plusDays(5).toString());
        allocated.setDuration(1);
        allocated.setApprovalStatus(Constants.STATUS_ALLOCATED);
        allocated.setWardenId("WARDEN-01");
        list.add(allocated);

        sortGuestBookings(list);
        return list;
    }

    public static void sortFacilities(@NonNull List<FacilityAppointment> list) {
        list.sort(FACILITY_ORDER);
    }

    public static void sortGuestBookings(@NonNull List<GuestRoomBooking> list) {
        list.sort(GUEST_BOOKING_ORDER);
    }

    @NonNull
    public static List<FacilityAppointment> filterFacilities(@NonNull List<FacilityAppointment> source,
                                                             @Nullable String type,
                                                             @Nullable String date,
                                                             @Nullable Set<String> studentIds,
                                                             @Nullable String status) {
        String cleanType = !isBlank(type) ? type.trim().toUpperCase(Locale.ROOT) : null;
        String cleanDate = !isBlank(date) ? date.trim() : null;
        String cleanStatus = !isBlank(status) ? status.trim().toUpperCase(Locale.ROOT) : null;

        List<FacilityAppointment> filtered = new ArrayList<>();
        for (FacilityAppointment appt : source) {
            if (appt == null || appt.getDate() == null || appt.getTime() == null) {
                continue;
            }
            if (cleanType != null && !cleanType.equalsIgnoreCase(appt.getType())) {
                continue;
            }
            if (cleanDate != null && !cleanDate.equals(appt.getDate())) {
                continue;
            }
            if (studentIds != null && !studentIds.isEmpty() && !studentIds.contains(appt.getStudentId())) {
                continue;
            }
            if (cleanStatus != null && !cleanStatus.equalsIgnoreCase(appt.getStatus())) {
                continue;
            }
            filtered.add(copyFacility(appt));
        }
        sortFacilities(filtered);
        return filtered;
    }

    @NonNull
    public static List<GuestRoomBooking> filterGuestBookings(@NonNull List<GuestRoomBooking> source,
                                                             @Nullable String approvalStatus,
                                                             @Nullable Set<String> requesterIds) {
        String cleanStatus = !isBlank(approvalStatus) ? approvalStatus.trim().toUpperCase(Locale.ROOT) : null;

        List<GuestRoomBooking> filtered = new ArrayList<>();
        for (GuestRoomBooking booking : source) {
            if (booking == null || booking.getBookingDate() == null) {
                continue;
            }
            if (cleanStatus != null && !cleanStatus.equalsIgnoreCase(booking.getApprovalStatus())) {
                continue;
            }
            if (requesterIds != null && !requesterIds.isEmpty()
                    && !requesterIds.contains(booking.getRequesterId())) {
                continue;
            }
            filtered.add(copyGuestBooking(booking));
        }
        sortGuestBookings(filtered);
        return filtered;
    }

    public static boolean markFacilitySeedAttempted(@NonNull String key) {
        synchronized (LOCK) {
            return ATTEMPTED_FACILITY_SEEDS.add(key);
        }
    }

    public static boolean markGuestSeedAttempted(@NonNull String key) {
        synchronized (LOCK) {
            return ATTEMPTED_GUEST_SEEDS.add(key);
        }
    }

    public static boolean markGuestRoomSeedAttempted(@NonNull String key) {
        synchronized (LOCK) {
            return ATTEMPTED_GUEST_ROOM_SEEDS.add(key);
        }
    }

    public static boolean isFallbackActive(@NonNull String sessionKey) {
        synchronized (LOCK) {
            ensureSessionLocked(sessionKey, sessionKey, "");
            return fallbackActive;
        }
    }

    /**
     * Activates the local fallback dataset when Firestore rejects read/write access.
     */
    public static void activateFallback(@NonNull String sessionKey,
                                        @NonNull String ownerId,
                                        @NonNull String ownerName) {
        synchronized (LOCK) {
            ensureSessionLocked(sessionKey, ownerId, ownerName);
            if (!fallbackActive) {
                fallbackActive = true;
                fallbackNoticePending = true;
            }
        }
    }

    public static boolean consumeFallbackNotice() {
        synchronized (LOCK) {
            if (!fallbackNoticePending) {
                return false;
            }
            fallbackNoticePending = false;
            return true;
        }
    }

    @NonNull
    public static ListenerRegistration observeLocalFacilityById(@NonNull String sessionKey,
                                                                @NonNull String ownerId,
                                                                @NonNull String ownerName,
                                                                @NonNull String appointmentId,
                                                                @NonNull ResultCallback<FacilityAppointment> cb) {
        final LocalFacilityDetailSub sub;
        final FacilityAppointment snapshot;
        synchronized (LOCK) {
            activateFallback(sessionKey, ownerId, ownerName);
            sub = new LocalFacilityDetailSub(appointmentId, cb);
            FACILITY_DETAIL_SUBS.add(sub);
            FacilityAppointment found = findFacilityLocked(appointmentId);
            snapshot = found != null ? copyFacility(found) : null;
        }
        if (snapshot != null) {
            cb.onSuccess(snapshot);
        } else {
            cb.onError(Constants.ERR_NOT_FOUND);
        }
        return () -> {
            synchronized (LOCK) {
                FACILITY_DETAIL_SUBS.remove(sub);
            }
        };
    }

    @NonNull
    public static ListenerRegistration observeLocalGuestBookingById(@NonNull String sessionKey,
                                                                    @NonNull String ownerId,
                                                                    @NonNull String ownerName,
                                                                    @NonNull String bookingId,
                                                                    @NonNull ResultCallback<GuestRoomBooking> cb) {
        final LocalGuestDetailSub sub;
        final GuestRoomBooking snapshot;
        synchronized (LOCK) {
            activateFallback(sessionKey, ownerId, ownerName);
            sub = new LocalGuestDetailSub(bookingId, cb);
            GUEST_DETAIL_SUBS.add(sub);
            GuestRoomBooking found = findGuestBookingLocked(bookingId);
            snapshot = found != null ? copyGuestBooking(found) : null;
        }
        if (snapshot != null) {
            cb.onSuccess(snapshot);
        } else {
            cb.onError(Constants.ERR_NOT_FOUND);
        }
        return () -> {
            synchronized (LOCK) {
                GUEST_DETAIL_SUBS.remove(sub);
            }
        };
    }

    @NonNull
    public static ListenerRegistration observeLocalFacilities(@NonNull String sessionKey,
                                                              @NonNull String ownerId,
                                                              @NonNull String ownerName,
                                                              @Nullable String type,
                                                              @Nullable String date,
                                                              @Nullable Set<String> studentIds,
                                                              @Nullable String status,
                                                              @NonNull ResultCallback<List<FacilityAppointment>> cb) {
        final LocalFacilitySub sub;
        final List<FacilityAppointment> snapshot;
        synchronized (LOCK) {
            activateFallback(sessionKey, ownerId, ownerName);
            sub = new LocalFacilitySub(type, date, studentIds, status, cb);
            FACILITY_SUBS.add(sub);
            snapshot = filterFacilities(LOCAL_FACILITIES, type, date, studentIds, status);
        }
        cb.onSuccess(snapshot);
        return () -> {
            synchronized (LOCK) {
                FACILITY_SUBS.remove(sub);
            }
        };
    }

    @NonNull
    public static ListenerRegistration observeLocalGuestBookings(@NonNull String sessionKey,
                                                                 @NonNull String ownerId,
                                                                 @NonNull String ownerName,
                                                                 @Nullable String approvalStatus,
                                                                 @Nullable Set<String> requesterIds,
                                                                 @NonNull ResultCallback<List<GuestRoomBooking>> cb) {
        final LocalGuestSub sub;
        final List<GuestRoomBooking> snapshot;
        synchronized (LOCK) {
            activateFallback(sessionKey, ownerId, ownerName);
            sub = new LocalGuestSub(approvalStatus, requesterIds, cb);
            GUEST_SUBS.add(sub);
            snapshot = filterGuestBookings(LOCAL_GUEST_BOOKINGS, approvalStatus, requesterIds);
        }
        cb.onSuccess(snapshot);
        return () -> {
            synchronized (LOCK) {
                GUEST_SUBS.remove(sub);
            }
        };
    }

    @NonNull
    public static ListenerRegistration observeLocalVacantGuestRooms(@NonNull String sessionKey,
                                                                    @NonNull String ownerId,
                                                                    @NonNull String ownerName,
                                                                    @NonNull ResultCallback<List<Room>> cb) {
        final List<Room> snapshot;
        synchronized (LOCK) {
            activateFallback(sessionKey, ownerId, ownerName);
            ROOM_SUBS.add(cb);
            snapshot = copyVacantGuestRoomsLocked();
        }
        cb.onSuccess(snapshot);
        return () -> {
            synchronized (LOCK) {
                ROOM_SUBS.remove(cb);
            }
        };
    }

    public static void addLocalFacility(@NonNull String sessionKey,
                                        @NonNull String ownerId,
                                        @NonNull String ownerName,
                                        @NonNull FacilityAppointment appt,
                                        @NonNull ResultCallback<Void> cb) {
        synchronized (LOCK) {
            activateFallback(sessionKey, ownerId, ownerName);
            List<FacilityAppointment> approvedSameSlot =
                    BookingFacilityCatalog.filterApprovedSameSlot(appt, LOCAL_FACILITIES);
            if (BookingFacilityCatalog.hasSlotConflict(appt, approvedSameSlot)) {
                cb.onError(Constants.ERR_SLOT_CONFLICT);
                return;
            }
            FacilityAppointment copy = copyFacility(appt);
            copy.setAppointmentId("local_fac_" + UUID.randomUUID().toString().substring(0, 8));
            copy.setStatus(Constants.STATUS_PENDING);
            copy.setSupervisorId(null);
            copy.setReviewReason(null);
            LOCAL_FACILITIES.add(copy);
            notifyFacilityObserversLocked();
        }
        cb.onSuccess(null);
    }

    public static void reviewLocalFacility(@NonNull String appointmentId,
                                           @NonNull String supervisorId,
                                           @NonNull String decision,
                                           @Nullable String reason,
                                           @NonNull ResultCallback<Void> cb) {
        synchronized (LOCK) {
            FacilityAppointment target = findFacilityLocked(appointmentId);
            if (target == null) {
                cb.onError(Constants.ERR_NOT_FOUND);
                return;
            }
            if (!Constants.STATUS_PENDING.equals(target.getStatus())) {
                cb.onError(Constants.ERR_ALREADY_REVIEWED);
                return;
            }
            if (Constants.STATUS_APPROVED.equals(decision)) {
                List<FacilityAppointment> approvedSameSlot =
                        BookingFacilityCatalog.filterApprovedSameSlot(target, LOCAL_FACILITIES);
                if (BookingFacilityCatalog.hasSlotConflict(target, approvedSameSlot)) {
                    cb.onError(Constants.ERR_SLOT_CONFLICT);
                    return;
                }
            }
            target.setStatus(decision);
            target.setSupervisorId(supervisorId);
            target.setReviewReason(!isBlank(reason) ? reason.trim() : null);
            notifyFacilityObserversLocked();
        }
        cb.onSuccess(null);
    }

    public static void cancelLocalFacility(@NonNull String appointmentId,
                                           @NonNull String role,
                                           @NonNull Set<String> ownIds,
                                           @NonNull ResultCallback<Void> cb) {
        synchronized (LOCK) {
            Iterator<FacilityAppointment> it = LOCAL_FACILITIES.iterator();
            while (it.hasNext()) {
                FacilityAppointment item = it.next();
                if (!appointmentId.equals(item.getAppointmentId())) {
                    continue;
                }
                if (Constants.ROLE_STUDENT.equals(role)) {
                    if (!ownIds.contains(item.getStudentId())) {
                        cb.onError(Constants.ERR_PERMISSION_DENIED);
                        return;
                    }
                    if (!Constants.STATUS_PENDING.equals(item.getStatus())) {
                        cb.onError(Constants.ERR_CANNOT_CANCEL_APPROVED);
                        return;
                    }
                } else if (!Constants.ROLE_ADMIN.equals(role)) {
                    cb.onError(Constants.ERR_PERMISSION_DENIED);
                    return;
                }
                it.remove();
                notifyFacilityObserversLocked();
                cb.onSuccess(null);
                return;
            }
        }
        cb.onError(Constants.ERR_NOT_FOUND);
    }

    public static void addLocalGuestBooking(@NonNull String sessionKey,
                                            @NonNull String ownerId,
                                            @NonNull String ownerName,
                                            @NonNull GuestRoomBooking booking,
                                            @NonNull ResultCallback<Void> cb) {
        synchronized (LOCK) {
            activateFallback(sessionKey, ownerId, ownerName);
            GuestRoomBooking copy = copyGuestBooking(booking);
            copy.setBookingId("local_guest_" + UUID.randomUUID().toString().substring(0, 8));
            copy.setApprovalStatus(Constants.STATUS_PENDING);
            copy.setAllocatedRoomId(null);
            copy.setWardenId(null);
            LOCAL_GUEST_BOOKINGS.add(copy);
            notifyGuestObserversLocked();
        }
        cb.onSuccess(null);
    }

    public static void reviewLocalGuestBooking(@NonNull String bookingId,
                                               @NonNull String wardenId,
                                               @NonNull String decision,
                                               @NonNull ResultCallback<Void> cb) {
        synchronized (LOCK) {
            GuestRoomBooking target = findGuestBookingLocked(bookingId);
            if (target == null) {
                cb.onError(Constants.ERR_NOT_FOUND);
                return;
            }
            if (!Constants.STATUS_PENDING.equals(target.getApprovalStatus())) {
                cb.onError(Constants.ERR_INVALID_STATE);
                return;
            }
            target.setApprovalStatus(decision);
            target.setWardenId(wardenId);
            notifyGuestObserversLocked();
        }
        cb.onSuccess(null);
    }

    public static void allocateLocalGuestRoom(@NonNull String bookingId,
                                              @NonNull String roomId,
                                              @NonNull ResultCallback<Void> cb) {
        synchronized (LOCK) {
            GuestRoomBooking target = findGuestBookingLocked(bookingId);
            Room room = findGuestRoomLocked(roomId);
            if (target == null || room == null) {
                cb.onError(Constants.ERR_NOT_FOUND);
                return;
            }
            if (!Constants.STATUS_APPROVED.equals(target.getApprovalStatus())) {
                cb.onError(Constants.ERR_BOOKING_NOT_APPROVED);
                return;
            }
            if (!Constants.ROOM_TYPE_GUEST.equals(room.getType())
                    || !Constants.ROOM_STATUS_VACANT.equals(room.getOccupancyStatus())) {
                cb.onError(Constants.ERR_GUEST_ROOM_UNAVAILABLE);
                return;
            }
            target.setAllocatedRoomId(roomId);
            target.setApprovalStatus(Constants.STATUS_ALLOCATED);
            room.setOccupancyStatus(Constants.ROOM_STATUS_FULL);
            room.setCurrentCount(room.getCapacity());
            notifyGuestObserversLocked();
            notifyRoomObserversLocked();
        }
        cb.onSuccess(null);
    }

    private static void ensureSessionLocked(@NonNull String sessionKey,
                                            @NonNull String ownerId,
                                            @NonNull String ownerName) {
        if (!sessionKey.equals(activeSessionKey)) {
            activeSessionKey = sessionKey;
            fallbackActive = false;
            fallbackNoticePending = false;
            LOCAL_FACILITIES.clear();
            LOCAL_GUEST_BOOKINGS.clear();
            LOCAL_GUEST_ROOMS.clear();
        }
        if (LOCAL_FACILITIES.isEmpty()) {
            LOCAL_FACILITIES.addAll(buildSampleFacilities(ownerId, ownerName, LocalDate.now()));
        }
        if (LOCAL_GUEST_ROOMS.isEmpty()) {
            LOCAL_GUEST_ROOMS.addAll(buildSampleGuestRooms());
        }
        if (LOCAL_GUEST_BOOKINGS.isEmpty()) {
            LOCAL_GUEST_BOOKINGS.addAll(buildSampleGuestBookings(ownerId, ownerName, LocalDate.now()));
        }
    }

    private static void notifyFacilityObserversLocked() {
        List<LocalFacilitySub> subs = new ArrayList<>(FACILITY_SUBS);
        for (LocalFacilitySub sub : subs) {
            sub.cb.onSuccess(filterFacilities(
                    LOCAL_FACILITIES, sub.type, sub.date, sub.studentIds, sub.status));
        }
        List<LocalFacilityDetailSub> detailSubs = new ArrayList<>(FACILITY_DETAIL_SUBS);
        for (LocalFacilityDetailSub sub : detailSubs) {
            FacilityAppointment found = findFacilityLocked(sub.appointmentId);
            if (found != null) {
                sub.cb.onSuccess(copyFacility(found));
            } else {
                sub.cb.onError(Constants.ERR_NOT_FOUND);
            }
        }
    }

    private static void notifyGuestObserversLocked() {
        List<LocalGuestSub> subs = new ArrayList<>(GUEST_SUBS);
        for (LocalGuestSub sub : subs) {
            sub.cb.onSuccess(filterGuestBookings(
                    LOCAL_GUEST_BOOKINGS, sub.approvalStatus, sub.requesterIds));
        }
        List<LocalGuestDetailSub> detailSubs = new ArrayList<>(GUEST_DETAIL_SUBS);
        for (LocalGuestDetailSub sub : detailSubs) {
            GuestRoomBooking found = findGuestBookingLocked(sub.bookingId);
            if (found != null) {
                sub.cb.onSuccess(copyGuestBooking(found));
            } else {
                sub.cb.onError(Constants.ERR_NOT_FOUND);
            }
        }
    }

    private static void notifyRoomObserversLocked() {
        List<Room> vacant = copyVacantGuestRoomsLocked();
        List<ResultCallback<List<Room>>> subs = new ArrayList<>(ROOM_SUBS);
        for (ResultCallback<List<Room>> cb : subs) {
            cb.onSuccess(vacant);
        }
    }

    @NonNull
    private static List<Room> copyVacantGuestRoomsLocked() {
        List<Room> list = new ArrayList<>();
        for (Room r : LOCAL_GUEST_ROOMS) {
            if (Constants.ROOM_TYPE_GUEST.equals(r.getType())
                    && Constants.ROOM_STATUS_VACANT.equals(r.getOccupancyStatus())) {
                list.add(new Room(r.getRoomId(), r.getWing(), r.getType(),
                        r.getCapacity(), r.getCurrentCount(), r.getOccupancyStatus()));
            }
        }
        return list;
    }

    @Nullable
    private static FacilityAppointment findFacilityLocked(@NonNull String appointmentId) {
        for (FacilityAppointment appt : LOCAL_FACILITIES) {
            if (appointmentId.equals(appt.getAppointmentId())) {
                return appt;
            }
        }
        return null;
    }

    @Nullable
    private static GuestRoomBooking findGuestBookingLocked(@NonNull String bookingId) {
        for (GuestRoomBooking booking : LOCAL_GUEST_BOOKINGS) {
            if (bookingId.equals(booking.getBookingId())) {
                return booking;
            }
        }
        return null;
    }

    @Nullable
    private static Room findGuestRoomLocked(@NonNull String roomId) {
        for (Room room : LOCAL_GUEST_ROOMS) {
            if (roomId.equals(room.getRoomId())) {
                return room;
            }
        }
        return null;
    }

    @NonNull
    private static FacilityAppointment copyFacility(@NonNull FacilityAppointment src) {
        FacilityAppointment copy = new FacilityAppointment();
        copy.setAppointmentId(src.getAppointmentId());
        copy.setStudentId(src.getStudentId());
        copy.setStudentName(src.getStudentName());
        copy.setType(src.getType());
        copy.setDate(src.getDate());
        copy.setTime(src.getTime());
        copy.setDuration(src.getDuration());
        copy.setResourceLabel(src.getResourceLabel());
        copy.setStatus(src.getStatus());
        copy.setSupervisorId(src.getSupervisorId());
        copy.setReviewReason(src.getReviewReason());
        return copy;
    }

    @NonNull
    private static GuestRoomBooking copyGuestBooking(@NonNull GuestRoomBooking src) {
        GuestRoomBooking copy = new GuestRoomBooking();
        copy.setBookingId(src.getBookingId());
        copy.setRequesterId(src.getRequesterId());
        copy.setRequesterName(src.getRequesterName());
        copy.setRequestedRoomId(src.getRequestedRoomId());
        copy.setAllocatedRoomId(src.getAllocatedRoomId());
        copy.setBookingDate(src.getBookingDate());
        copy.setDuration(src.getDuration());
        copy.setApprovalStatus(src.getApprovalStatus());
        copy.setWardenId(src.getWardenId());
        return copy;
    }

    @NonNull
    private static String sanitizeId(@NonNull String raw) {
        return raw.replaceAll("[^A-Za-z0-9_-]", "_");
    }

    private static boolean isBlank(@Nullable String val) {
        return val == null || val.trim().isEmpty();
    }

    private static boolean equalsStr(@Nullable String a, @Nullable String b) {
        return a != null && a.equals(b);
    }

    private static boolean equalsIgnoreCase(@Nullable String a, @Nullable String b) {
        return a != null && a.equalsIgnoreCase(b);
    }

    private static final class LocalFacilitySub {
        final @Nullable String type;
        final @Nullable String date;
        final @Nullable Set<String> studentIds;
        final @Nullable String status;
        final ResultCallback<List<FacilityAppointment>> cb;

        LocalFacilitySub(@Nullable String type,
                         @Nullable String date,
                         @Nullable Set<String> studentIds,
                         @Nullable String status,
                         ResultCallback<List<FacilityAppointment>> cb) {
            this.type = type;
            this.date = date;
            this.studentIds = studentIds != null ? Collections.unmodifiableSet(new HashSet<>(studentIds)) : null;
            this.status = status;
            this.cb = cb;
        }
    }

    private static final class LocalGuestSub {
        final @Nullable String approvalStatus;
        final @Nullable Set<String> requesterIds;
        final ResultCallback<List<GuestRoomBooking>> cb;

        LocalGuestSub(@Nullable String approvalStatus,
                      @Nullable Set<String> requesterIds,
                      ResultCallback<List<GuestRoomBooking>> cb) {
            this.approvalStatus = approvalStatus;
            this.requesterIds = requesterIds != null ? Collections.unmodifiableSet(new HashSet<>(requesterIds)) : null;
            this.cb = cb;
        }
    }

    private static final class LocalFacilityDetailSub {
        final String appointmentId;
        final ResultCallback<FacilityAppointment> cb;

        LocalFacilityDetailSub(@NonNull String appointmentId,
                               @NonNull ResultCallback<FacilityAppointment> cb) {
            this.appointmentId = appointmentId;
            this.cb = cb;
        }
    }

    private static final class LocalGuestDetailSub {
        final String bookingId;
        final ResultCallback<GuestRoomBooking> cb;

        LocalGuestDetailSub(@NonNull String bookingId,
                            @NonNull ResultCallback<GuestRoomBooking> cb) {
            this.bookingId = bookingId;
            this.cb = cb;
        }
    }
}

