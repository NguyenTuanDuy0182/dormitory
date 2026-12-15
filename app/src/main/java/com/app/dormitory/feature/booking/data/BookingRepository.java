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
import com.app.dormitory.model.UserSession;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Repository implementing Member 3 methods (BKG-01 to BKG-08) for Shared Facilities and Guest Rooms.
 */
public class BookingRepository {

    private static final String TAG = "BookingRepository";
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm", Locale.US);

    private final FirebaseFirestore firestore;

    public BookingRepository() {
        this.firestore = FirebaseProvider.getInstance().getFirestore();
    }

    /**
     * BKG-01: Observe shared facility appointments in real time with optional filters.
     */
    @NonNull
    public ListenerRegistration observeFacilities(
            @Nullable String type,
            @Nullable String date,
            @Nullable String studentId,
            @NonNull ResultCallback<List<FacilityAppointment>> cb
    ) {
        Query query = firestore.collection(Constants.COLLECTION_FACILITY_APPOINTMENTS)
                .orderBy(BookingConstants.FIELD_DATE, Query.Direction.ASCENDING)
                .orderBy(BookingConstants.FIELD_TIME, Query.Direction.ASCENDING);

        String normalizedType = normalizeUpper(type);
        if (normalizedType != null) {
            query = query.whereEqualTo(BookingConstants.FIELD_TYPE, normalizedType);
        }
        String normalizedDate = normalizeTrim(date);
        if (normalizedDate != null) {
            query = query.whereEqualTo(BookingConstants.FIELD_DATE, normalizedDate);
        }
        String normalizedStudentId = normalizeTrim(studentId);
        if (normalizedStudentId != null) {
            query = query.whereEqualTo(BookingConstants.FIELD_STUDENT_ID, normalizedStudentId);
        }

        return query.addSnapshotListener((snapshot, error) -> {
            if (error != null) {
                Log.e(TAG, "observeFacilities failed", error);
                cb.onError(mapFirestoreError(error));
                return;
            }
            if (snapshot == null) {
                cb.onSuccess(Collections.emptyList());
                return;
            }

            List<FacilityAppointment> result = new ArrayList<>();
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                FacilityAppointment item = parseFacilityAppointment(doc);
                if (item != null) {
                    result.add(item);
                }
            }
            cb.onSuccess(result);
        });
    }

    /**
     * BKG-02: Request a new shared facility appointment after validating input and slot conflicts.
     */
    public void requestFacility(
            @NonNull FacilityAppointment appt,
            @NonNull ResultCallback<Void> cb
    ) {
        UserSession session = getSessionSafely();
        String studentId = normalizeTrim(appt.getStudentId());
        if (studentId == null && session != null) {
            studentId = normalizeTrim(session.getProfileId());
        }
        if (studentId == null) {
            cb.onError(Constants.ERR_UNAUTHENTICATED);
            return;
        }

        String studentName = normalizeTrim(appt.getStudentName());
        if (studentName == null && session != null) {
            studentName = normalizeTrim(session.getName());
        }

        String normalizedType = normalizeUpper(appt.getType());
        if (normalizedType == null || !BookingConstants.VALID_FACILITY_TYPES.contains(normalizedType)) {
            cb.onError(BookingConstants.ERR_VALIDATION);
            return;
        }

        String trimmedDate = normalizeTrim(appt.getDate());
        LocalDate parsedDate = parseDate(trimmedDate);
        if (parsedDate == null) {
            cb.onError(BookingConstants.ERR_VALIDATION);
            return;
        }
        if (parsedDate.isBefore(LocalDate.now())) {
            cb.onError(BookingConstants.ERR_PAST_DATE);
            return;
        }

        String trimmedTime = normalizeTrim(appt.getTime());
        if (parseTime(trimmedTime) == null) {
            cb.onError(BookingConstants.ERR_VALIDATION);
            return;
        }

        int duration = appt.getDuration();
        if (duration < BookingConstants.MIN_FACILITY_DURATION_MINUTES
                || duration > BookingConstants.MAX_FACILITY_DURATION_MINUTES) {
            cb.onError(BookingConstants.ERR_INVALID_DURATION);
            return;
        }

        final String finalStudentId = studentId;
        final String finalStudentName = studentName;

        firestore.collection(Constants.COLLECTION_FACILITY_APPOINTMENTS)
                .whereEqualTo(BookingConstants.FIELD_TYPE, normalizedType)
                .whereEqualTo(BookingConstants.FIELD_DATE, trimmedDate)
                .whereEqualTo(BookingConstants.FIELD_TIME, trimmedTime)
                .whereEqualTo(BookingConstants.FIELD_STATUS, Constants.STATUS_APPROVED)
                .get()
                .addOnSuccessListener(conflictSnap -> {
                    if (conflictSnap != null && !conflictSnap.isEmpty()) {
                        cb.onError(BookingConstants.ERR_SLOT_CONFLICT);
                        return;
                    }

                    DocumentReference ref = firestore.collection(Constants.COLLECTION_FACILITY_APPOINTMENTS)
                            .document();

                    FacilityAppointment toSave = new FacilityAppointment(
                            ref.getId(),
                            finalStudentId,
                            finalStudentName,
                            normalizedType,
                            trimmedDate,
                            trimmedTime,
                            duration,
                            Constants.STATUS_PENDING,
                            null,
                            null
                    );

                    ref.set(toSave)
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "requestFacility set failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "requestFacility conflict check failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    /**
     * BKG-03: Approve or reject a pending shared facility appointment.
     */
    public void reviewFacility(
            @NonNull String appointmentId,
            @NonNull String supervisorId,
            @NonNull String decision,
            @Nullable String reason,
            @NonNull ResultCallback<Void> cb
    ) {
        String trimmedId = normalizeTrim(appointmentId);
        String trimmedSupervisorId = normalizeTrim(supervisorId);
        String normalizedDecision = normalizeUpper(decision);

        if (trimmedId == null || trimmedSupervisorId == null
                || (!Constants.STATUS_APPROVED.equals(normalizedDecision)
                && !Constants.STATUS_REJECTED.equals(normalizedDecision))) {
            cb.onError(BookingConstants.ERR_VALIDATION);
            return;
        }

        if (!canReviewFacility()) {
            cb.onError(BookingConstants.ERR_PERMISSION_DENIED);
            return;
        }

        DocumentReference docRef = firestore.collection(Constants.COLLECTION_FACILITY_APPOINTMENTS)
                .document(trimmedId);

        docRef.get()
                .addOnSuccessListener(doc -> {
                    if (doc == null || !doc.exists()) {
                        cb.onError(BookingConstants.ERR_NOT_FOUND);
                        return;
                    }
                    FacilityAppointment existing = parseFacilityAppointment(doc);
                    if (existing == null) {
                        cb.onError(BookingConstants.ERR_NOT_FOUND);
                        return;
                    }
                    if (!Constants.STATUS_PENDING.equals(existing.getStatus())) {
                        cb.onError(BookingConstants.ERR_ALREADY_REVIEWED);
                        return;
                    }

                    if (Constants.STATUS_APPROVED.equals(normalizedDecision)) {
                        firestore.collection(Constants.COLLECTION_FACILITY_APPOINTMENTS)
                                .whereEqualTo(BookingConstants.FIELD_TYPE, existing.getType())
                                .whereEqualTo(BookingConstants.FIELD_DATE, existing.getDate())
                                .whereEqualTo(BookingConstants.FIELD_TIME, existing.getTime())
                                .whereEqualTo(BookingConstants.FIELD_STATUS, Constants.STATUS_APPROVED)
                                .get()
                                .addOnSuccessListener(conflictSnap -> {
                                    if (hasConflictOtherThan(conflictSnap, trimmedId)) {
                                        cb.onError(BookingConstants.ERR_SLOT_CONFLICT);
                                        return;
                                    }
                                    applyFacilityReviewUpdate(docRef, normalizedDecision, trimmedSupervisorId, reason, cb);
                                })
                                .addOnFailureListener(ex -> {
                                    Log.e(TAG, "reviewFacility conflict check failed", ex);
                                    cb.onError(mapFirestoreError(ex));
                                });
                    } else {
                        applyFacilityReviewUpdate(docRef, normalizedDecision, trimmedSupervisorId, reason, cb);
                    }
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "reviewFacility get failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    /**
     * BKG-04: Cancel (delete) a facility appointment. Students can only cancel their own PENDING bookings.
     */
    public void cancelFacility(
            @NonNull String appointmentId,
            @NonNull ResultCallback<Void> cb
    ) {
        String trimmedId = normalizeTrim(appointmentId);
        if (trimmedId == null) {
            cb.onError(BookingConstants.ERR_VALIDATION);
            return;
        }

        DocumentReference docRef = firestore.collection(Constants.COLLECTION_FACILITY_APPOINTMENTS)
                .document(trimmedId);

        docRef.get()
                .addOnSuccessListener(doc -> {
                    if (doc == null || !doc.exists()) {
                        cb.onError(BookingConstants.ERR_NOT_FOUND);
                        return;
                    }
                    FacilityAppointment existing = parseFacilityAppointment(doc);
                    if (existing == null) {
                        cb.onError(BookingConstants.ERR_NOT_FOUND);
                        return;
                    }

                    UserSession session = getSessionSafely();
                    if (session != null && Constants.ROLE_STUDENT.equals(session.getRole())) {
                        String currentProfileId = normalizeTrim(session.getProfileId());
                        if (currentProfileId == null || !currentProfileId.equals(existing.getStudentId())) {
                            cb.onError(BookingConstants.ERR_PERMISSION_DENIED);
                            return;
                        }
                        if (!Constants.STATUS_PENDING.equals(existing.getStatus())) {
                            cb.onError(BookingConstants.ERR_CANNOT_CANCEL_APPROVED);
                            return;
                        }
                    }

                    docRef.delete()
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "cancelFacility delete failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "cancelFacility get failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    /**
     * BKG-05: Observe guest room bookings in real time with optional status/requester filters.
     */
    @NonNull
    public ListenerRegistration observeGuestBookings(
            @Nullable String approvalStatus,
            @Nullable String requesterId,
            @NonNull ResultCallback<List<GuestRoomBooking>> cb
    ) {
        Query query = firestore.collection(Constants.COLLECTION_GUEST_ROOM_BOOKINGS)
                .orderBy(BookingConstants.FIELD_BOOKING_DATE, Query.Direction.DESCENDING);

        String normalizedStatus = normalizeUpper(approvalStatus);
        if (normalizedStatus != null) {
            query = query.whereEqualTo(BookingConstants.FIELD_APPROVAL_STATUS, normalizedStatus);
        }
        String normalizedRequesterId = normalizeTrim(requesterId);
        if (normalizedRequesterId != null) {
            query = query.whereEqualTo(BookingConstants.FIELD_REQUESTER_ID, normalizedRequesterId);
        }

        return query.addSnapshotListener((snapshot, error) -> {
            if (error != null) {
                Log.e(TAG, "observeGuestBookings failed", error);
                cb.onError(mapFirestoreError(error));
                return;
            }
            if (snapshot == null) {
                cb.onSuccess(Collections.emptyList());
                return;
            }

            List<GuestRoomBooking> result = new ArrayList<>();
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                GuestRoomBooking item = parseGuestRoomBooking(doc);
                if (item != null) {
                    result.add(item);
                }
            }
            cb.onSuccess(result);
        });
    }

    /**
     * BKG-06: Submit a new guest room booking request.
     */
    public void requestGuestRoom(
            @NonNull GuestRoomBooking booking,
            @NonNull ResultCallback<Void> cb
    ) {
        UserSession session = getSessionSafely();
        String requesterId = normalizeTrim(booking.getRequesterId());
        if (requesterId == null && session != null) {
            requesterId = normalizeTrim(session.getProfileId());
            if (requesterId == null) {
                requesterId = normalizeTrim(session.getUid());
            }
        }
        if (requesterId == null) {
            cb.onError(Constants.ERR_UNAUTHENTICATED);
            return;
        }

        String requesterName = normalizeTrim(booking.getRequesterName());
        if (requesterName == null && session != null) {
            requesterName = normalizeTrim(session.getName());
        }

        String trimmedDate = normalizeTrim(booking.getBookingDate());
        LocalDate parsedDate = parseDate(trimmedDate);
        if (parsedDate == null) {
            cb.onError(BookingConstants.ERR_VALIDATION);
            return;
        }
        if (parsedDate.isBefore(LocalDate.now())) {
            cb.onError(BookingConstants.ERR_PAST_DATE);
            return;
        }

        int duration = booking.getDuration();
        if (duration < BookingConstants.MIN_GUEST_DURATION_DAYS
                || duration > BookingConstants.MAX_GUEST_DURATION_DAYS) {
            cb.onError(BookingConstants.ERR_INVALID_DURATION);
            return;
        }

        String requestedRoomId = normalizeTrim(booking.getRequestedRoomId());
        DocumentReference ref = firestore.collection(Constants.COLLECTION_GUEST_ROOM_BOOKINGS).document();

        GuestRoomBooking toSave = new GuestRoomBooking(
                ref.getId(),
                requesterId,
                requesterName,
                requestedRoomId,
                null,
                trimmedDate,
                duration,
                Constants.STATUS_PENDING,
                null
        );

        ref.set(toSave)
                .addOnSuccessListener(unused -> cb.onSuccess(null))
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "requestGuestRoom set failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    /**
     * BKG-07: Approve or reject a pending guest room booking (Warden / Admin).
     */
    public void reviewGuestBooking(
            @NonNull String bookingId,
            @NonNull String wardenId,
            @NonNull String decision,
            @NonNull ResultCallback<Void> cb
    ) {
        String trimmedId = normalizeTrim(bookingId);
        String trimmedWardenId = normalizeTrim(wardenId);
        String normalizedDecision = normalizeUpper(decision);

        if (trimmedId == null || trimmedWardenId == null
                || (!Constants.STATUS_APPROVED.equals(normalizedDecision)
                && !Constants.STATUS_REJECTED.equals(normalizedDecision))) {
            cb.onError(BookingConstants.ERR_VALIDATION);
            return;
        }

        if (!canManageGuestRooms()) {
            cb.onError(BookingConstants.ERR_PERMISSION_DENIED);
            return;
        }

        DocumentReference docRef = firestore.collection(Constants.COLLECTION_GUEST_ROOM_BOOKINGS)
                .document(trimmedId);

        docRef.get()
                .addOnSuccessListener(doc -> {
                    if (doc == null || !doc.exists()) {
                        cb.onError(BookingConstants.ERR_NOT_FOUND);
                        return;
                    }
                    GuestRoomBooking existing = parseGuestRoomBooking(doc);
                    if (existing == null) {
                        cb.onError(BookingConstants.ERR_NOT_FOUND);
                        return;
                    }
                    if (!Constants.STATUS_PENDING.equals(existing.getApprovalStatus())) {
                        cb.onError(BookingConstants.ERR_INVALID_STATE);
                        return;
                    }

                    Map<String, Object> updates = new HashMap<>();
                    updates.put(BookingConstants.FIELD_APPROVAL_STATUS, normalizedDecision);
                    updates.put(BookingConstants.FIELD_WARDEN_ID, trimmedWardenId);

                    docRef.update(updates)
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "reviewGuestBooking update failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "reviewGuestBooking get failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    /**
     * BKG-08: Atomically allocate a vacant GUEST room to an APPROVED guest room booking.
     */
    public void allocateGuestRoom(
            @NonNull String bookingId,
            @NonNull String roomId,
            @NonNull ResultCallback<Void> cb
    ) {
        String trimmedBookingId = normalizeTrim(bookingId);
        String trimmedRoomId = normalizeTrim(roomId);
        if (trimmedBookingId == null || trimmedRoomId == null) {
            cb.onError(BookingConstants.ERR_VALIDATION);
            return;
        }

        if (!canManageGuestRooms()) {
            cb.onError(BookingConstants.ERR_PERMISSION_DENIED);
            return;
        }

        DocumentReference bookingRef = firestore.collection(Constants.COLLECTION_GUEST_ROOM_BOOKINGS)
                .document(trimmedBookingId);
        DocumentReference roomRef = firestore.collection(Constants.COLLECTION_ROOMS)
                .document(trimmedRoomId);

        firestore.runTransaction(transaction -> {
            DocumentSnapshot bookingSnap = transaction.get(bookingRef);
            DocumentSnapshot roomSnap = transaction.get(roomRef);

            if (!bookingSnap.exists() || !roomSnap.exists()) {
                throw new BookingDomainException(BookingConstants.ERR_NOT_FOUND);
            }

            String currentStatus = bookingSnap.getString(BookingConstants.FIELD_APPROVAL_STATUS);
            if (!Constants.STATUS_APPROVED.equals(currentStatus)) {
                throw new BookingDomainException(BookingConstants.ERR_BOOKING_NOT_APPROVED);
            }

            String roomType = roomSnap.getString(BookingConstants.FIELD_TYPE);
            String occupancyStatus = roomSnap.getString(BookingConstants.FIELD_OCCUPANCY_STATUS);
            if (!BookingConstants.ROOM_TYPE_GUEST.equals(roomType)
                    || !BookingConstants.ROOM_OCCUPANCY_VACANT.equals(occupancyStatus)) {
                throw new BookingDomainException(BookingConstants.ERR_GUEST_ROOM_UNAVAILABLE);
            }

            Long capacityValue = roomSnap.getLong(BookingConstants.FIELD_CAPACITY);
            int capacity = (capacityValue != null && capacityValue > 0) ? capacityValue.intValue() : 1;

            transaction.update(
                    bookingRef,
                    BookingConstants.FIELD_ALLOCATED_ROOM_ID, trimmedRoomId,
                    BookingConstants.FIELD_APPROVAL_STATUS, BookingConstants.STATUS_ALLOCATED
            );
            transaction.update(
                    roomRef,
                    BookingConstants.FIELD_OCCUPANCY_STATUS, BookingConstants.ROOM_OCCUPANCY_FULL,
                    BookingConstants.FIELD_CURRENT_COUNT, capacity
            );
            return null;
        }).addOnSuccessListener(unused -> cb.onSuccess(null))
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "allocateGuestRoom transaction failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    /**
     * Helper for Guest Room UI dialogs to list vacant rooms with type == GUEST.
     */
    public void loadVacantGuestRoomIds(@NonNull ResultCallback<List<String>> cb) {
        firestore.collection(Constants.COLLECTION_ROOMS)
                .whereEqualTo(BookingConstants.FIELD_TYPE, BookingConstants.ROOM_TYPE_GUEST)
                .whereEqualTo(BookingConstants.FIELD_OCCUPANCY_STATUS, BookingConstants.ROOM_OCCUPANCY_VACANT)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot == null) {
                        cb.onSuccess(Collections.emptyList());
                        return;
                    }
                    List<String> roomIds = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        String roomId = doc.getString(BookingConstants.FIELD_ROOM_ID);
                        if (TextUtils.isEmpty(roomId)) {
                            roomId = doc.getId();
                        }
                        if (!TextUtils.isEmpty(roomId)) {
                            roomIds.add(roomId);
                        }
                    }
                    Collections.sort(roomIds);
                    cb.onSuccess(roomIds);
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "loadVacantGuestRoomIds failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    private void applyFacilityReviewUpdate(
            @NonNull DocumentReference docRef,
            @NonNull String decision,
            @NonNull String supervisorId,
            @Nullable String reason,
            @NonNull ResultCallback<Void> cb
    ) {
        Map<String, Object> updates = new HashMap<>();
        updates.put(BookingConstants.FIELD_STATUS, decision);
        updates.put(BookingConstants.FIELD_SUPERVISOR_ID, supervisorId);
        updates.put(BookingConstants.FIELD_REVIEW_REASON, normalizeTrim(reason));

        docRef.update(updates)
                .addOnSuccessListener(unused -> cb.onSuccess(null))
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "reviewFacility update failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    private boolean hasConflictOtherThan(
            @Nullable com.google.firebase.firestore.QuerySnapshot snapshot,
            @NonNull String currentAppointmentId
    ) {
        if (snapshot == null || snapshot.isEmpty()) {
            return false;
        }
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            if (!currentAppointmentId.equals(doc.getId())) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private FacilityAppointment parseFacilityAppointment(@NonNull DocumentSnapshot doc) {
        try {
            FacilityAppointment item = doc.toObject(FacilityAppointment.class);
            if (item == null) {
                return null;
            }
            if (TextUtils.isEmpty(item.getAppointmentId())) {
                item.setAppointmentId(doc.getId());
            }
            return item;
        } catch (RuntimeException ex) {
            Log.e(TAG, "Failed to parse FacilityAppointment: " + doc.getId(), ex);
            return null;
        }
    }

    @Nullable
    private GuestRoomBooking parseGuestRoomBooking(@NonNull DocumentSnapshot doc) {
        try {
            GuestRoomBooking item = doc.toObject(GuestRoomBooking.class);
            if (item == null) {
                return null;
            }
            if (TextUtils.isEmpty(item.getBookingId())) {
                item.setBookingId(doc.getId());
            }
            return item;
        } catch (RuntimeException ex) {
            Log.e(TAG, "Failed to parse GuestRoomBooking: " + doc.getId(), ex);
            return null;
        }
    }

    private boolean canReviewFacility() {
        UserSession session = getSessionSafely();
        if (session == null || TextUtils.isEmpty(session.getRole())) {
            return false;
        }
        String role = session.getRole();
        return Constants.ROLE_SUPERVISOR.equals(role) || Constants.ROLE_ADMIN.equals(role);
    }

    private boolean canManageGuestRooms() {
        UserSession session = getSessionSafely();
        if (session == null || TextUtils.isEmpty(session.getRole())) {
            return false;
        }
        String role = session.getRole();
        return Constants.ROLE_WARDEN.equals(role) || Constants.ROLE_ADMIN.equals(role);
    }

    @Nullable
    private UserSession getSessionSafely() {
        try {
            return SessionManager.getInstance().getSession();
        } catch (IllegalStateException ex) {
            Log.e(TAG, "SessionManager not initialized", ex);
            return null;
        }
    }

    @Nullable
    private LocalDate parseDate(@Nullable String rawDate) {
        if (rawDate == null) {
            return null;
        }
        try {
            return LocalDate.parse(rawDate, DATE_FORMATTER);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    @Nullable
    private LocalTime parseTime(@Nullable String rawTime) {
        if (rawTime == null) {
            return null;
        }
        try {
            return LocalTime.parse(rawTime, TIME_FORMATTER);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    @Nullable
    private String normalizeTrim(@Nullable String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    @Nullable
    private String normalizeUpper(@Nullable String value) {
        String trimmed = normalizeTrim(value);
        return trimmed == null ? null : trimmed.toUpperCase(Locale.ROOT);
    }

    @NonNull
    private String mapFirestoreError(@Nullable Exception exception) {
        if (exception instanceof BookingDomainException) {
            return ((BookingDomainException) exception).getErrorCode();
        }
        if (exception != null && exception.getCause() instanceof BookingDomainException) {
            return ((BookingDomainException) exception.getCause()).getErrorCode();
        }
        if (exception instanceof FirebaseNetworkException) {
            return Constants.ERR_NETWORK;
        }
        if (exception instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) exception).getCode();
            switch (code) {
                case PERMISSION_DENIED:
                    return BookingConstants.ERR_PERMISSION_DENIED;
                case FAILED_PRECONDITION:
                    return BookingConstants.ERR_FAILED_PRECONDITION;
                case NOT_FOUND:
                    return BookingConstants.ERR_NOT_FOUND;
                case UNAVAILABLE:
                case DEADLINE_EXCEEDED:
                    return Constants.ERR_NETWORK;
                case UNAUTHENTICATED:
                    return Constants.ERR_UNAUTHENTICATED;
                default:
                    return code.name();
            }
        }
        return exception != null && exception.getLocalizedMessage() != null
                ? exception.getLocalizedMessage()
                : Constants.ERR_NETWORK;
    }

    private static final class BookingDomainException extends RuntimeException {
        @NonNull
        private final String errorCode;

        BookingDomainException(@NonNull String errorCode) {
            super(errorCode);
            this.errorCode = errorCode;
        }

        @NonNull
        String getErrorCode() {
            return errorCode;
        }
    }
}
