package com.app.dormitory.feature.booking.data;

import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.app.dormitory.core.Constants;
import com.app.dormitory.core.FirebaseProvider;
import com.app.dormitory.core.ResultCallback;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.model.FacilityAppointment;
import com.app.dormitory.model.GuestRoomBooking;
import com.app.dormitory.model.Room;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class BookingRepository {

    private static final String TAG = "BookingRepository";
    private static final String TIME_REGEX = "^([01]\\d|2[0-3]):[0-5]\\d$";
    private static final Comparator<FacilityAppointment> FACILITY_ORDER =
            Comparator.comparing(FacilityAppointment::getDate)
                    .thenComparing(FacilityAppointment::getTime);
    private static final Comparator<GuestRoomBooking> GUEST_BOOKING_ORDER =
            Comparator.comparing(GuestRoomBooking::getBookingDate).reversed();
    private static final Set<String> VALID_FACILITY_TYPES = new HashSet<>(Arrays.asList(
            Constants.FACILITY_GYM,
            Constants.FACILITY_LAUNDRY,
            Constants.FACILITY_STUDY_HALL,
            Constants.FACILITY_SPORTS
    ));

    private final FirebaseFirestore firestore;

    public BookingRepository() {
        this.firestore = FirebaseProvider.getInstance().getFirestore();
    }

    // BKG-01: Theo doi lich dat tien ich chung realtime
    public ListenerRegistration observeFacilities(@Nullable String type,
                                                  @Nullable String date,
                                                  @Nullable String studentId,
                                                  @NonNull ResultCallback<List<FacilityAppointment>> cb) {
        Query query = firestore.collection(Constants.COLLECTION_SHARED_FACILITIES);
        if (!TextUtils.isEmpty(type)) {
            query = query.whereEqualTo("type", type.trim().toUpperCase(Locale.ROOT));
        }
        if (!TextUtils.isEmpty(date)) {
            query = query.whereEqualTo("date", date.trim());
        }
        if (!TextUtils.isEmpty(studentId)) {
            query = query.whereEqualTo("studentId", studentId.trim());
        }

        return observeFacilityQuery(query, cb);
    }

    // Theo doi rieng cac lich tien ich dang PENDING de Supervisor/Admin duyet
    public ListenerRegistration observePendingFacilities(
            @NonNull ResultCallback<List<FacilityAppointment>> cb) {
        Query query = firestore.collection(Constants.COLLECTION_SHARED_FACILITIES)
                .whereEqualTo("status", Constants.STATUS_PENDING);
        return observeFacilityQuery(query, cb);
    }

    private ListenerRegistration observeFacilityQuery(
            @NonNull Query query, @NonNull ResultCallback<List<FacilityAppointment>> cb) {
        return query.addSnapshotListener((snap, e) -> {
            if (e != null) {
                Log.e(TAG, "Facility schedule query failed", e);
                cb.onError(mapFirestoreError(e));
                return;
            }
            List<FacilityAppointment> list = new ArrayList<>();
            if (snap != null) {
                for (DocumentSnapshot doc : snap.getDocuments()) {
                    FacilityAppointment appt = parseAppointment(doc);
                    if (appt != null && appt.getDate() != null && appt.getTime() != null) {
                        list.add(appt);
                    }
                }
            }
            // Sort after applying Firestore equality filters so the list needs no composite index.
            list.sort(FACILITY_ORDER);
            cb.onSuccess(list);
        });
    }

    // BKG-02: Dat lich tien ich chung (check trung khung gio APPROVED)
    public void requestFacility(@NonNull FacilityAppointment appt, @NonNull ResultCallback<Void> cb) {
        SessionManager session = SessionManager.getInstance();
        if (!session.hasSession()) {
            cb.onError(Constants.ERR_UNAUTHENTICATED);
            return;
        }
        String type = appt.getType() != null ? appt.getType().trim().toUpperCase(Locale.ROOT) : "";
        String date = appt.getDate() != null ? appt.getDate().trim() : "";
        String time = appt.getTime() != null ? appt.getTime().trim() : "";

        if (!VALID_FACILITY_TYPES.contains(type) || !time.matches(TIME_REGEX)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }
        if (!isDateTodayOrFuture(date)) {
            cb.onError(Constants.ERR_PAST_DATE);
            return;
        }
        if (appt.getDuration() < 30 || appt.getDuration() > 240) {
            cb.onError(Constants.ERR_INVALID_DURATION);
            return;
        }

        String studentId = !TextUtils.isEmpty(appt.getStudentId())
                ? appt.getStudentId().trim() : getCanonicalUserId();
        String studentName = !TextUtils.isEmpty(appt.getStudentName())
                ? appt.getStudentName().trim() : session.getName();

        firestore.collection(Constants.COLLECTION_SHARED_FACILITIES)
                .whereEqualTo("type", type)
                .whereEqualTo("date", date)
                .whereEqualTo("time", time)
                .whereEqualTo("status", Constants.STATUS_APPROVED)
                .limit(1)
                .get()
                .addOnSuccessListener(snap -> {
                    if (!snap.isEmpty()) {
                        cb.onError(Constants.ERR_SLOT_CONFLICT);
                        return;
                    }
                    DocumentReference ref = firestore
                            .collection(Constants.COLLECTION_SHARED_FACILITIES).document();
                    appt.setAppointmentId(ref.getId());
                    appt.setStudentId(studentId);
                    appt.setStudentName(studentName != null ? studentName : "");
                    appt.setType(type);
                    appt.setDate(date);
                    appt.setTime(time);
                    appt.setStatus(Constants.STATUS_PENDING);
                    appt.setSupervisorId(null);
                    appt.setReviewReason(null);

                    ref.set(appt)
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "requestFacility write failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> cb.onError(mapFirestoreError(ex)));
    }

    // BKG-03: Supervisor/Admin duyet hoac tu choi lich tien ich
    public void reviewFacility(@NonNull String appointmentId,
                               @NonNull String supervisorId,
                               @NonNull String decision,
                               @Nullable String reason,
                               @NonNull ResultCallback<Void> cb) {
        String role = SessionManager.getInstance().getRole();
        if (!Constants.ROLE_SUPERVISOR.equals(role) && !Constants.ROLE_ADMIN.equals(role)) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }
        String cleanDecision = decision.trim().toUpperCase(Locale.ROOT);
        if (!Constants.STATUS_APPROVED.equals(cleanDecision)
                && !Constants.STATUS_REJECTED.equals(cleanDecision)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        DocumentReference ref = firestore
                .collection(Constants.COLLECTION_SHARED_FACILITIES).document(appointmentId.trim());
        ref.get()
                .addOnSuccessListener(doc -> {
                    FacilityAppointment appt = parseAppointment(doc);
                    if (appt == null) {
                        cb.onError(Constants.ERR_NOT_FOUND);
                        return;
                    }
                    if (!Constants.STATUS_PENDING.equals(appt.getStatus())) {
                        cb.onError(Constants.ERR_ALREADY_REVIEWED);
                        return;
                    }

                    if (Constants.STATUS_APPROVED.equals(cleanDecision)) {
                        firestore.collection(Constants.COLLECTION_SHARED_FACILITIES)
                                .whereEqualTo("type", appt.getType())
                                .whereEqualTo("date", appt.getDate())
                                .whereEqualTo("time", appt.getTime())
                                .whereEqualTo("status", Constants.STATUS_APPROVED)
                                .limit(1)
                                .get()
                                .addOnSuccessListener(conflictSnap -> {
                                    if (!conflictSnap.isEmpty()) {
                                        cb.onError(Constants.ERR_SLOT_CONFLICT);
                                        return;
                                    }
                                    applyFacilityReview(ref, supervisorId, cleanDecision, reason, cb);
                                })
                                .addOnFailureListener(ex -> cb.onError(mapFirestoreError(ex)));
                    } else {
                        applyFacilityReview(ref, supervisorId, cleanDecision, reason, cb);
                    }
                })
                .addOnFailureListener(ex -> cb.onError(mapFirestoreError(ex)));
    }

    private void applyFacilityReview(@NonNull DocumentReference ref,
                                     @NonNull String supervisorId,
                                     @NonNull String decision,
                                     @Nullable String reason,
                                     @NonNull ResultCallback<Void> cb) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", decision);
        updates.put("supervisorId", supervisorId.trim());
        if (!TextUtils.isEmpty(reason)) {
            updates.put("reviewReason", reason.trim());
        }
        ref.update(updates)
                .addOnSuccessListener(unused -> cb.onSuccess(null))
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "reviewFacility update failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    // BKG-04: Huy lich tien ich (SV chi huy lich cua minh khi PENDING)
    public void cancelFacility(@NonNull String appointmentId, @NonNull ResultCallback<Void> cb) {
        if (TextUtils.isEmpty(appointmentId)) {
            cb.onError(Constants.ERR_NOT_FOUND);
            return;
        }
        DocumentReference ref = firestore
                .collection(Constants.COLLECTION_SHARED_FACILITIES).document(appointmentId.trim());
        ref.get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        cb.onError(Constants.ERR_NOT_FOUND);
                        return;
                    }
                    String role = SessionManager.getInstance().getRole();
                    String ownerId = doc.getString("studentId");
                    String status = doc.getString("status");

                    if (Constants.ROLE_STUDENT.equals(role)) {
                        if (!isOwnUserId(ownerId)) {
                            cb.onError(Constants.ERR_PERMISSION_DENIED);
                            return;
                        }
                        if (!Constants.STATUS_PENDING.equals(status)) {
                            cb.onError(Constants.ERR_CANNOT_CANCEL_APPROVED);
                            return;
                        }
                    } else if (!Constants.ROLE_ADMIN.equals(role)) {
                        cb.onError(Constants.ERR_PERMISSION_DENIED);
                        return;
                    }

                    ref.delete()
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "cancelFacility delete failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> cb.onError(mapFirestoreError(ex)));
    }

    // BKG-05: Theo doi don dat phong khach realtime
    public ListenerRegistration observeGuestBookings(@Nullable String approvalStatus,
                                                     @Nullable String requesterId,
                                                     @NonNull ResultCallback<List<GuestRoomBooking>> cb) {
        if (Constants.ROLE_STUDENT.equals(SessionManager.getInstance().getRole())
                && !isOwnUserId(requesterId)) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return () -> {
            };
        }

        Query query = firestore.collection(Constants.COLLECTION_GUEST_ROOMS);
        if (!TextUtils.isEmpty(approvalStatus)) {
            query = query.whereEqualTo("approvalStatus", approvalStatus.trim().toUpperCase(Locale.ROOT));
        }
        if (!TextUtils.isEmpty(requesterId)) {
            query = query.whereEqualTo("requesterId", requesterId.trim());
        }

        return query.addSnapshotListener((snap, e) -> {
            if (e != null) {
                Log.e(TAG, "observeGuestBookings failed", e);
                cb.onError(mapFirestoreError(e));
                return;
            }
            List<GuestRoomBooking> list = new ArrayList<>();
            if (snap != null) {
                for (DocumentSnapshot doc : snap.getDocuments()) {
                    GuestRoomBooking booking = parseGuestBooking(doc);
                    if (booking != null && booking.getBookingDate() != null) {
                        list.add(booking);
                    }
                }
            }
            list.sort(GUEST_BOOKING_ORDER);
            cb.onSuccess(list);
        });
    }

    // BKG-06: Gui don dat phong khach
    public void requestGuestRoom(@NonNull GuestRoomBooking booking, @NonNull ResultCallback<Void> cb) {
        SessionManager session = SessionManager.getInstance();
        if (!session.hasSession()) {
            cb.onError(Constants.ERR_UNAUTHENTICATED);
            return;
        }
        String date = booking.getBookingDate() != null ? booking.getBookingDate().trim() : "";
        if (!isDateTodayOrFuture(date)) {
            cb.onError(Constants.ERR_PAST_DATE);
            return;
        }
        if (booking.getDuration() < 1 || booking.getDuration() > 14) {
            cb.onError(Constants.ERR_INVALID_DURATION);
            return;
        }

        DocumentReference ref = firestore.collection(Constants.COLLECTION_GUEST_ROOMS).document();
        booking.setBookingId(ref.getId());
        booking.setRequesterId(!TextUtils.isEmpty(booking.getRequesterId())
                ? booking.getRequesterId().trim() : getCanonicalUserId());
        booking.setRequesterName(!TextUtils.isEmpty(booking.getRequesterName())
                ? booking.getRequesterName().trim() : session.getName());
        booking.setBookingDate(date);
        if (booking.getRequestedRoomId() != null) {
            String trimmedRoom = booking.getRequestedRoomId().trim();
            booking.setRequestedRoomId(trimmedRoom.isEmpty() ? null : trimmedRoom);
        }
        booking.setApprovalStatus(Constants.STATUS_PENDING);
        booking.setAllocatedRoomId(null);
        booking.setWardenId(null);

        ref.set(booking)
                .addOnSuccessListener(unused -> cb.onSuccess(null))
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "requestGuestRoom write failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    // BKG-07: Warden/Admin duyet hoac tu choi don phong khach
    public void reviewGuestBooking(@NonNull String bookingId,
                                   @NonNull String wardenId,
                                   @NonNull String decision,
                                   @NonNull ResultCallback<Void> cb) {
        String role = SessionManager.getInstance().getRole();
        if (!Constants.ROLE_WARDEN.equals(role) && !Constants.ROLE_ADMIN.equals(role)) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }
        String cleanDecision = decision.trim().toUpperCase(Locale.ROOT);
        if (!Constants.STATUS_APPROVED.equals(cleanDecision)
                && !Constants.STATUS_REJECTED.equals(cleanDecision)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        DocumentReference ref = firestore
                .collection(Constants.COLLECTION_GUEST_ROOMS).document(bookingId.trim());
        ref.get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        cb.onError(Constants.ERR_NOT_FOUND);
                        return;
                    }
                    if (!Constants.STATUS_PENDING.equals(doc.getString("approvalStatus"))) {
                        cb.onError(Constants.ERR_INVALID_STATE);
                        return;
                    }
                    Map<String, Object> updates = new HashMap<>();
                    updates.put("approvalStatus", cleanDecision);
                    updates.put("wardenId", wardenId.trim());

                    ref.update(updates)
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "reviewGuestBooking failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> cb.onError(mapFirestoreError(ex)));
    }

    // BKG-08: Cap phong khach nguyen tu bang Transaction (guest_rooms + rooms)
    public void allocateGuestRoom(@NonNull String bookingId,
                                  @NonNull String roomId,
                                  @NonNull ResultCallback<Void> cb) {
        String role = SessionManager.getInstance().getRole();
        if (!Constants.ROLE_WARDEN.equals(role) && !Constants.ROLE_ADMIN.equals(role)) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }
        if (TextUtils.isEmpty(bookingId) || TextUtils.isEmpty(roomId)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        DocumentReference bookingRef = firestore
                .collection(Constants.COLLECTION_GUEST_ROOMS).document(bookingId.trim());
        DocumentReference roomRef = firestore
                .collection(Constants.COLLECTION_ROOMS).document(roomId.trim());

        firestore.runTransaction(tx -> {
            DocumentSnapshot bkgSnap = tx.get(bookingRef);
            DocumentSnapshot roomSnap = tx.get(roomRef);

            if (!bkgSnap.exists() || !roomSnap.exists()) {
                throw new IllegalStateException(Constants.ERR_NOT_FOUND);
            }
            if (!Constants.STATUS_APPROVED.equals(bkgSnap.getString("approvalStatus"))) {
                throw new IllegalStateException(Constants.ERR_BOOKING_NOT_APPROVED);
            }

            Room room = roomSnap.toObject(Room.class);
            if (room == null
                    || !Constants.ROOM_TYPE_GUEST.equals(room.getType())
                    || !Constants.ROOM_STATUS_VACANT.equals(room.getOccupancyStatus())) {
                throw new IllegalStateException(Constants.ERR_GUEST_ROOM_UNAVAILABLE);
            }

            tx.update(bookingRef,
                    "allocatedRoomId", roomId.trim(),
                    "approvalStatus", Constants.STATUS_ALLOCATED);
            tx.update(roomRef,
                    "occupancyStatus", Constants.ROOM_STATUS_FULL,
                    "currentCount", room.getCapacity());
            return null;
        }).addOnSuccessListener(unused -> cb.onSuccess(null))
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "allocateGuestRoom transaction failed", ex);
                    cb.onError(extractTransactionError(ex));
                });
    }

    // Tai danh sach phong GUEST dang VACANT de chon khi dat hoac cap phong
    public ListenerRegistration observeVacantGuestRooms(@NonNull ResultCallback<List<Room>> cb) {
        return firestore.collection(Constants.COLLECTION_ROOMS)
                .whereEqualTo("type", Constants.ROOM_TYPE_GUEST)
                .whereEqualTo("occupancyStatus", Constants.ROOM_STATUS_VACANT)
                .addSnapshotListener((snap, e) -> {
                    if (e != null) {
                        Log.e(TAG, "observeVacantGuestRooms failed", e);
                        cb.onError(mapFirestoreError(e));
                        return;
                    }
                    List<Room> rooms = new ArrayList<>();
                    if (snap != null) {
                        for (DocumentSnapshot doc : snap.getDocuments()) {
                            Room room = doc.toObject(Room.class);
                            if (room != null) {
                                if (TextUtils.isEmpty(room.getRoomId())) {
                                    room.setRoomId(doc.getId());
                                }
                                rooms.add(room);
                            }
                        }
                    }
                    cb.onSuccess(rooms);
                });
    }

    private boolean isDateTodayOrFuture(@NonNull String isoDate) {
        try {
            LocalDate parsed = LocalDate.parse(isoDate);
            return !parsed.isBefore(LocalDate.now());
        } catch (DateTimeParseException ex) {
            return false;
        }
    }

    @NonNull
    private String getCanonicalUserId() {
        SessionManager session = SessionManager.getInstance();
        if (!TextUtils.isEmpty(session.getProfileId())) {
            return session.getProfileId();
        }
        return session.getUid() != null ? session.getUid() : "";
    }

    private boolean isOwnUserId(@Nullable String id) {
        if (TextUtils.isEmpty(id)) {
            return false;
        }
        SessionManager session = SessionManager.getInstance();
        String trimmed = id.trim();
        return trimmed.equals(session.getProfileId()) || trimmed.equals(session.getUid());
    }

    @Nullable
    private FacilityAppointment parseAppointment(@Nullable DocumentSnapshot doc) {
        if (doc == null || !doc.exists()) {
            return null;
        }
        try {
            FacilityAppointment appt = doc.toObject(FacilityAppointment.class);
            if (appt != null && TextUtils.isEmpty(appt.getAppointmentId())) {
                appt.setAppointmentId(doc.getId());
            }
            return appt;
        } catch (RuntimeException ex) {
            Log.e(TAG, "Failed to parse facility appointment " + doc.getId(), ex);
            return null;
        }
    }

    @Nullable
    private GuestRoomBooking parseGuestBooking(@Nullable DocumentSnapshot doc) {
        if (doc == null || !doc.exists()) {
            return null;
        }
        try {
            GuestRoomBooking bkg = doc.toObject(GuestRoomBooking.class);
            if (bkg != null && TextUtils.isEmpty(bkg.getBookingId())) {
                bkg.setBookingId(doc.getId());
            }
            return bkg;
        } catch (RuntimeException ex) {
            Log.e(TAG, "Failed to parse guest booking " + doc.getId(), ex);
            return null;
        }
    }

    @NonNull
    private String extractTransactionError(@Nullable Exception ex) {
        if (ex != null && ex.getMessage() != null) {
            String msg = ex.getMessage();
            if (msg.contains(Constants.ERR_BOOKING_NOT_APPROVED)) {
                return Constants.ERR_BOOKING_NOT_APPROVED;
            }
            if (msg.contains(Constants.ERR_GUEST_ROOM_UNAVAILABLE)) {
                return Constants.ERR_GUEST_ROOM_UNAVAILABLE;
            }
            if (msg.contains(Constants.ERR_NOT_FOUND)) {
                return Constants.ERR_NOT_FOUND;
            }
        }
        return mapFirestoreError(ex);
    }

    @NonNull
    private String mapFirestoreError(@Nullable Exception ex) {
        if (ex instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) ex).getCode();
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                return Constants.ERR_PERMISSION_DENIED;
            }
            if (code == FirebaseFirestoreException.Code.FAILED_PRECONDITION) {
                return Constants.ERR_FAILED_PRECONDITION;
            }
            if (code == FirebaseFirestoreException.Code.NOT_FOUND) {
                return Constants.ERR_NOT_FOUND;
            }
            if (code == FirebaseFirestoreException.Code.UNAVAILABLE
                    || code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED) {
                return Constants.ERR_NETWORK;
            }
        }
        return ex != null && ex.getLocalizedMessage() != null
                ? ex.getLocalizedMessage() : Constants.ERR_NETWORK;
    }
}
