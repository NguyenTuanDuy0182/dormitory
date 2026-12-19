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
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public class BookingRepository {

    private static final String TAG = "BookingRepository";
    private static final String TIME_REGEX = "^([01]\\d|2[0-3]):[0-5]\\d$";
    private static final int DEFAULT_FACILITY_DURATION_MINUTES = 60;
    private static final Set<String> VALID_FACILITY_TYPES = new HashSet<>(Arrays.asList(
            Constants.FACILITY_GYM,
            Constants.FACILITY_LAUNDRY,
            Constants.FACILITY_STUDY_HALL,
            Constants.FACILITY_SPORTS));

    private static final Comparator<FacilityAppointment> FACILITY_SCHEDULE_COMPARATOR = (a, b) -> {
        String dateA = a.getDate() != null ? a.getDate() : "";
        String dateB = b.getDate() != null ? b.getDate() : "";
        int dateCmp = dateA.compareTo(dateB);
        if (dateCmp != 0) {
            return dateCmp;
        }
        String timeA = a.getTime() != null ? a.getTime() : "";
        String timeB = b.getTime() != null ? b.getTime() : "";
        int timeCmp = timeA.compareTo(timeB);
        if (timeCmp != 0) {
            return timeCmp;
        }
        String idA = a.getAppointmentId() != null ? a.getAppointmentId() : "";
        String idB = b.getAppointmentId() != null ? b.getAppointmentId() : "";
        return idA.compareTo(idB);
    };

    private static final Comparator<GuestRoomBooking> GUEST_BOOKING_DESC_COMPARATOR = (a, b) -> {
        String dateA = a.getBookingDate() != null ? a.getBookingDate() : "";
        String dateB = b.getBookingDate() != null ? b.getBookingDate() : "";
        int dateCmp = dateB.compareTo(dateA);
        if (dateCmp != 0) {
            return dateCmp;
        }
        String idA = a.getBookingId() != null ? a.getBookingId() : "";
        String idB = b.getBookingId() != null ? b.getBookingId() : "";
        return idB.compareTo(idA);
    };

    private final FirebaseFirestore firestore;

    public BookingRepository() {
        this.firestore = FirebaseProvider.getInstance().getFirestore();
    }

    // BKG-01: Theo doi lich dat tien ich chung realtime (sort client-side de tranh
    // loi thieu Composite Index o moi to hop filter)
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

        return query.addSnapshotListener((snap, e) -> {
            if (e != null) {
                Log.e(TAG, "observeFacilities failed", e);
                cb.onError(mapFirestoreError(e));
                return;
            }
            List<FacilityAppointment> list = new ArrayList<>();
            if (snap != null) {
                for (DocumentSnapshot doc : snap.getDocuments()) {
                    FacilityAppointment appt = parseAppointment(doc);
                    if (appt != null) {
                        list.add(appt);
                    }
                }
            }
            list.sort(FACILITY_SCHEDULE_COMPARATOR);
            cb.onSuccess(list);
        });
    }

    // Theo doi rieng cac lich tien ich dang PENDING de Supervisor/Admin duyet
    public ListenerRegistration observePendingFacilities(
            @NonNull ResultCallback<List<FacilityAppointment>> cb) {
        String sessionKey = resolveSessionKey();
        SampleOwner owner = resolveSampleOwner();

        if (BookingSampleStore.isFallbackActive(sessionKey)) {
            return BookingSampleStore.observeLocalFacilities(
                    sessionKey, owner.id, owner.name, null, null, null, Constants.STATUS_PENDING, cb);
        }

        Query query = firestore.collection(Constants.COLLECTION_SHARED_FACILITIES)
                .whereEqualTo("status", Constants.STATUS_PENDING);

        return query.addSnapshotListener((snap, e) -> {
            if (e != null) {
                Log.e(TAG, "Facility schedule query failed", e);
                String errCode = mapFirestoreError(e);
                if (Constants.ERR_PERMISSION_DENIED.equals(errCode)) {
                    switchToLocalFacilityFallback(
                            removed, fallbackReg, sessionKey, owner, type, date, studentIds, statusFilter, cb);
                    return;
                }
                cb.onError(errCode);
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
            list.sort(FACILITY_SCHEDULE_COMPARATOR);
            cb.onSuccess(list);
        });

        return () -> {
            removed.set(true);
            firestoreReg.remove();
            ListenerRegistration local = fallbackReg.getAndSet(null);
            if (local != null) {
                local.remove();
            }
        };
    }

    private void switchToLocalFacilityFallback(@NonNull AtomicBoolean removed,
            @NonNull AtomicReference<ListenerRegistration> fallbackReg,
            @NonNull String sessionKey,
            @NonNull SampleOwner owner,
            @Nullable String type,
            @Nullable String date,
            @Nullable Set<String> studentIds,
            @Nullable String statusFilter,
            @NonNull ResultCallback<List<FacilityAppointment>> cb) {
        if (removed.get() || fallbackReg.get() != null) {
            return;
        }
        ListenerRegistration local = BookingSampleStore.observeLocalFacilities(
                sessionKey, owner.id, owner.name, type, date, studentIds, statusFilter, cb);
        if (!fallbackReg.compareAndSet(null, local) || removed.get()) {
            local.remove();
        }
    }

    private void seedSampleFacilitiesToFirestore(@NonNull String sessionKey,
            @NonNull SampleOwner owner,
            @NonNull Runnable onPermissionDenied,
            @NonNull ResultCallback<List<FacilityAppointment>> cb) {
        List<FacilityAppointment> samples = BookingSampleStore.buildSampleFacilities(owner.id, owner.name,
                LocalDate.now());
        WriteBatch batch = firestore.batch();
        for (FacilityAppointment appt : samples) {
            DocumentReference ref = firestore
                    .collection(Constants.COLLECTION_SHARED_FACILITIES)
                    .document(appt.getAppointmentId());
            batch.set(ref, appt);
        }
        batch.commit().addOnFailureListener(ex -> {
            Log.e(TAG, "seedSampleFacilitiesToFirestore failed", ex);
            String errCode = mapFirestoreError(ex);
            if (Constants.ERR_PERMISSION_DENIED.equals(errCode)) {
                onPermissionDenied.run();
            } else {
                cb.onError(errCode);
            }
        });
    }

    // BKG-02: Dat lich tien ich chung (check role STUDENT + thoi gian + chong trung
    // khoang thoi luong APPROVED)
    public void requestFacility(@NonNull FacilityAppointment appt, @NonNull ResultCallback<Void> cb) {
        SessionManager session = SessionManager.getInstance();
        if (!session.hasSession()) {
            cb.onError(Constants.ERR_UNAUTHENTICATED);
            return;
        }
        if (!Constants.ROLE_STUDENT.equals(session.getRole())) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }

        String type = appt.getType() != null ? appt.getType().trim().toUpperCase(Locale.ROOT) : "";
        String date = appt.getDate() != null ? appt.getDate().trim() : "";
        String time = appt.getTime() != null ? appt.getTime().trim() : "";

        if (!VALID_FACILITY_TYPES.contains(type) || !time.matches(TIME_REGEX)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }
        LocalDate parsedDate = parseIsoDate(date);
        LocalTime parsedTime = parseIsoTime(time);
        if (parsedDate == null || parsedTime == null) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }
        if (LocalDateTime.of(parsedDate, parsedTime).isBefore(LocalDateTime.now())) {
            cb.onError(Constants.ERR_PAST_DATE);
            return;
        }
        if (appt.getDuration() < 30 || appt.getDuration() > 240) {
            cb.onError(Constants.ERR_INVALID_DURATION);
            return;
        }
        String resourceLabel = appt.getResourceLabel() != null ? appt.getResourceLabel().trim() : "";
        if (BookingFacilityCatalog.isUnitBased(type) && resourceLabel.isEmpty()) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        String studentId = !TextUtils.isEmpty(appt.getStudentId())
                ? appt.getStudentId().trim()
                : getCanonicalUserId();
        String studentName = !TextUtils.isEmpty(appt.getStudentName())
                ? appt.getStudentName().trim()
                : session.getName();
        int requestedStartMinutes = parsedTime.getHour() * 60 + parsedTime.getMinute();

        firestore.collection(Constants.COLLECTION_SHARED_FACILITIES)
                .whereEqualTo("type", type)
                .whereEqualTo("date", date)
                .whereEqualTo("status", Constants.STATUS_APPROVED)
                .get()
                .addOnSuccessListener(snap -> {
                    if (hasTimeSlotConflict(snap, null, requestedStartMinutes, appt.getDuration())) {
                        cb.onError(Constants.ERR_SLOT_CONFLICT);
                        return;
                    }
                    DocumentReference ref = firestore
                            .collection(Constants.COLLECTION_SHARED_FACILITIES).document();
                    appt.setAppointmentId(ref.getId());
                    appt.setStudentId(studentId);
                    appt.setStudentName(Objects.requireNonNullElse(studentName, ""));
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
                                String code = mapFirestoreError(ex);
                                if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
                                    BookingSampleStore.addLocalFacility(
                                            sessionKey, owner.id, owner.name, appt, cb);
                                } else {
                                    cb.onError(code);
                                }
                            });
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "requestFacility conflict check failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    // BKG-03: Supervisor/Admin duyet hoac tu choi lich tien ich (check trung khoang
    // thoi gian + transaction cap nhat trang thai)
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
        String trimmedId = appointmentId.trim();
        String trimmedSupervisor = supervisorId.trim();
        String cleanDecision = decision.trim().toUpperCase(Locale.ROOT);
        if (trimmedId.isEmpty() || trimmedSupervisor.isEmpty()
                || (!Constants.STATUS_APPROVED.equals(cleanDecision)
                && !Constants.STATUS_REJECTED.equals(cleanDecision))) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        String trimmedId = appointmentId.trim();
        String sessionKey = resolveSessionKey();
        if (BookingSampleStore.isFallbackActive(sessionKey) || trimmedId.startsWith("local_fac_")) {
            BookingSampleStore.reviewLocalFacility(trimmedId, supervisorId.trim(), cleanDecision, reason, cb);
            return;
        }

        DocumentReference ref = firestore
                .collection(Constants.COLLECTION_SHARED_FACILITIES).document(trimmedId);
                .collection(Constants.COLLECTION_SHARED_FACILITIES).document(trimmedId);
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
                        int startMinutes = parseTimeToMinutes(appt.getTime());
                        int duration = appt.getDuration() > 0
                                ? appt.getDuration() : DEFAULT_FACILITY_DURATION_MINUTES;
                        firestore.collection(Constants.COLLECTION_SHARED_FACILITIES)
                                .whereEqualTo("type", appt.getType())
                                .whereEqualTo("date", appt.getDate())
                                .whereEqualTo("status", Constants.STATUS_APPROVED)
                                .get()
                                .addOnSuccessListener(conflictSnap -> {
                                    if (startMinutes >= 0 && hasTimeSlotConflict(
                                            conflictSnap, trimmedId, startMinutes, duration)) {
                                        cb.onError(Constants.ERR_SLOT_CONFLICT);
                                        return;
                                    }
                                    applyFacilityReview(ref, trimmedSupervisor, cleanDecision, reason, cb);
                                })
                                .addOnFailureListener(ex -> {
                                    Log.e(TAG, "reviewFacility conflict check failed", ex);
                                    cb.onError(mapFirestoreError(ex));
                                });
                    } else {
                        applyFacilityReview(ref, trimmedSupervisor, cleanDecision, reason, cb);
                    }
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "reviewFacility get failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    private void applyFacilityReview(@NonNull DocumentReference ref,
            @NonNull String supervisorId,
            @NonNull String decision,
            @Nullable String reason,
            @NonNull ResultCallback<Void> cb) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", decision);
        updates.put("supervisorId", supervisorId);
        String trimmedReason = reason != null ? reason.trim() : null;
        updates.put("reviewReason", TextUtils.isEmpty(trimmedReason) ? null : trimmedReason);

        firestore.runTransaction(tx -> {
            DocumentSnapshot current = tx.get(ref);
            if (!current.exists()) {
                throw new IllegalStateException(Constants.ERR_NOT_FOUND);
            }
            if (!Constants.STATUS_PENDING.equals(current.getString("status"))) {
                throw new IllegalStateException(Constants.ERR_ALREADY_REVIEWED);
            }
            tx.update(ref, updates);
            return null;
        }).addOnSuccessListener(unused -> cb.onSuccess(null))
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "reviewFacility transaction failed", ex);
                    cb.onError(extractTransactionError(ex));
                });
    }

    // BKG-04: Huy lich tien ich (SV chi huy lich cua minh khi PENDING)
    public void cancelFacility(@NonNull String appointmentId, @NonNull ResultCallback<Void> cb) {
        if (TextUtils.isEmpty(appointmentId) || appointmentId.trim().isEmpty()) {
            cb.onError(Constants.ERR_NOT_FOUND);
            return;
        }
        String trimmedId = appointmentId.trim();
        String sessionKey = resolveSessionKey();
        String role = SessionManager.getInstance().getRole();
        if (BookingSampleStore.isFallbackActive(sessionKey) || trimmedId.startsWith("local_fac_")) {
            BookingSampleStore.cancelLocalFacility(trimmedId, role, resolveOwnUserIds(), cb);
            return;
        }

        DocumentReference ref = firestore
                .collection(Constants.COLLECTION_SHARED_FACILITIES).document(trimmedId);
        ref.get()
                .addOnSuccessListener(doc -> {
                    if (doc == null || !doc.exists()) {
                        cb.onError(Constants.ERR_NOT_FOUND);
                        return;
                    }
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
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "cancelFacility get failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    // BKG-05: Theo doi don dat phong khach realtime (sort client-side de tranh loi
    // thieu Composite Index 3 truong cho SV)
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

        boolean canAutoSeed = TextUtils.isEmpty(approvalStatus);
        AtomicBoolean removed = new AtomicBoolean(false);
        AtomicReference<ListenerRegistration> fallbackReg = new AtomicReference<>();

        ListenerRegistration firestoreReg = query.addSnapshotListener((snap, e) -> {
            if (removed.get()) {
                return;
            }
            if (e != null) {
                Log.e(TAG, "observeGuestBookings failed", e);
                String errCode = mapFirestoreError(e);
                if (Constants.ERR_PERMISSION_DENIED.equals(errCode)) {
                    switchToLocalGuestFallback(
                            removed, fallbackReg, sessionKey, owner, approvalStatus, requesterFilterIds, cb);
                    return;
                }
                cb.onError(errCode);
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
            list.sort(GUEST_BOOKING_DESC_COMPARATOR);
            cb.onSuccess(list);
        });

        return () -> {
            removed.set(true);
            firestoreReg.remove();
            ListenerRegistration local = fallbackReg.getAndSet(null);
            if (local != null) {
                local.remove();
            }
        };
    }

    private void switchToLocalGuestFallback(@NonNull AtomicBoolean removed,
            @NonNull AtomicReference<ListenerRegistration> fallbackReg,
            @NonNull String sessionKey,
            @NonNull SampleOwner owner,
            @Nullable String approvalStatus,
            @Nullable Set<String> requesterIds,
            @NonNull ResultCallback<List<GuestRoomBooking>> cb) {
        if (removed.get() || fallbackReg.get() != null) {
            return;
        }
        ListenerRegistration local = BookingSampleStore.observeLocalGuestBookings(
                sessionKey, owner.id, owner.name, approvalStatus, requesterIds, cb);
        if (!fallbackReg.compareAndSet(null, local) || removed.get()) {
            local.remove();
        }
    }

    private void seedSampleGuestBookingsToFirestore(@NonNull String sessionKey,
            @NonNull SampleOwner owner,
            @NonNull Runnable onPermissionDenied,
            @NonNull ResultCallback<List<GuestRoomBooking>> cb) {
        List<GuestRoomBooking> samples = BookingSampleStore.buildSampleGuestBookings(owner.id, owner.name,
                LocalDate.now());
        WriteBatch batch = firestore.batch();
        for (GuestRoomBooking booking : samples) {
            DocumentReference ref = firestore
                    .collection(Constants.COLLECTION_GUEST_ROOMS)
                    .document(booking.getBookingId());
            batch.set(ref, booking);
        }
        batch.commit().addOnFailureListener(ex -> {
            Log.e(TAG, "seedSampleGuestBookingsToFirestore failed", ex);
            String errCode = mapFirestoreError(ex);
            if (Constants.ERR_PERMISSION_DENIED.equals(errCode)) {
                onPermissionDenied.run();
            } else {
                cb.onError(errCode);
            }
        });
    }

    /**
     * Observes a single guest-room booking in realtime by its ID, with local
     * fallback.
     */
    public ListenerRegistration observeGuestBookingById(@NonNull String bookingId,
            @NonNull ResultCallback<GuestRoomBooking> cb) {
        if (TextUtils.isEmpty(bookingId)) {
            cb.onError(Constants.ERR_NOT_FOUND);
            return () -> {
            };
        }
        String trimmedId = bookingId.trim();
        String sessionKey = resolveSessionKey();
        SampleOwner owner = resolveSampleOwner();

        if (BookingSampleStore.isFallbackActive(sessionKey) || trimmedId.startsWith("local_guest_")) {
            return BookingSampleStore.observeLocalGuestBookingById(
                    sessionKey, owner.id, owner.name, trimmedId, cb);
        }

        AtomicBoolean removed = new AtomicBoolean(false);
        AtomicReference<ListenerRegistration> fallbackReg = new AtomicReference<>();

        ListenerRegistration firestoreReg = firestore
                .collection(Constants.COLLECTION_GUEST_ROOMS)
                .document(trimmedId)
                .addSnapshotListener((doc, e) -> {
                    if (removed.get()) {
                        return;
                    }
                    if (e != null) {
                        Log.e(TAG, "observeGuestBookingById failed", e);
                        String errCode = mapFirestoreError(e);
                        if (Constants.ERR_PERMISSION_DENIED.equals(errCode)) {
                            ListenerRegistration local = BookingSampleStore.observeLocalGuestBookingById(
                                    sessionKey, owner.id, owner.name, trimmedId, cb);
                            if (!fallbackReg.compareAndSet(null, local) || removed.get()) {
                                local.remove();
                            }
                            return;
                        }
                        cb.onError(errCode);
                        return;
                    }
                    GuestRoomBooking booking = parseGuestBooking(doc);
                    if (booking == null) {
                        cb.onError(Constants.ERR_NOT_FOUND);
                        return;
                    }
                    cb.onSuccess(booking);
                });

        return () -> {
            removed.set(true);
            firestoreReg.remove();
            ListenerRegistration local = fallbackReg.getAndSet(null);
            if (local != null) {
                local.remove();
            }
        };
    }

    // BKG-06: Gui don dat phong khach
    public void requestGuestRoom(@NonNull GuestRoomBooking booking, @NonNull ResultCallback<Void> cb) {
        SessionManager session = SessionManager.getInstance();
        if (!session.hasSession()) {
            cb.onError(Constants.ERR_UNAUTHENTICATED);
            return;
        }
        String date = booking.getBookingDate() != null ? booking.getBookingDate().trim() : "";
        LocalDate parsedDate = parseIsoDate(date);
        if (parsedDate == null) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }
        if (parsedDate.isBefore(LocalDate.now())) {
            cb.onError(Constants.ERR_PAST_DATE);
            return;
        }
        if (booking.getDuration() < 1 || booking.getDuration() > 14) {
            cb.onError(Constants.ERR_INVALID_DURATION);
            return;
        }

        booking.setRequesterId(!TextUtils.isEmpty(booking.getRequesterId())
                ? booking.getRequesterId().trim()
                : getCanonicalUserId());
        booking.setRequesterName(!TextUtils.isEmpty(booking.getRequesterName())
                ? booking.getRequesterName().trim()
                : Objects.requireNonNullElse(session.getName(), ""));
        booking.setBookingDate(date);
        if (booking.getRequestedRoomId() != null) {
            String trimmedRoom = booking.getRequestedRoomId().trim();
            booking.setRequestedRoomId(trimmedRoom.isEmpty() ? null : trimmedRoom);
        }

        String sessionKey = resolveSessionKey();
        SampleOwner owner = resolveSampleOwner();
        if (BookingSampleStore.isFallbackActive(sessionKey)) {
            BookingSampleStore.addLocalGuestBooking(sessionKey, owner.id, owner.name, booking, cb);
            return;
        }

        DocumentReference ref = firestore.collection(Constants.COLLECTION_GUEST_ROOMS).document();
        booking.setBookingId(ref.getId());
        booking.setApprovalStatus(Constants.STATUS_PENDING);
        booking.setAllocatedRoomId(null);
        booking.setWardenId(null);

        ref.set(booking)
                .addOnSuccessListener(unused -> cb.onSuccess(null))
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "requestGuestRoom write failed", ex);
                    String code = mapFirestoreError(ex);
                    if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
                        BookingSampleStore.addLocalGuestBooking(sessionKey, owner.id, owner.name, booking, cb);
                    } else {
                        cb.onError(code);
                    }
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
        String trimmedId = bookingId.trim();
        String trimmedWarden = wardenId.trim();
        String cleanDecision = decision.trim().toUpperCase(Locale.ROOT);
        if (trimmedId.isEmpty() || trimmedWarden.isEmpty()
                || (!Constants.STATUS_APPROVED.equals(cleanDecision)
                        && !Constants.STATUS_REJECTED.equals(cleanDecision))) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        String trimmedId = bookingId.trim();
        String sessionKey = resolveSessionKey();
        if (BookingSampleStore.isFallbackActive(sessionKey) || trimmedId.startsWith("local_guest_")) {
            BookingSampleStore.reviewLocalGuestBooking(trimmedId, wardenId.trim(), cleanDecision, cb);
            return;
        }

        DocumentReference ref = firestore
                .collection(Constants.COLLECTION_GUEST_ROOMS).document(trimmedId);
        Map<String, Object> updates = new HashMap<>();
        updates.put("approvalStatus", cleanDecision);
        updates.put("wardenId", trimmedWarden);

        firestore.runTransaction(tx -> {
            DocumentSnapshot doc = tx.get(ref);
            if (!doc.exists()) {
                throw new IllegalStateException(Constants.ERR_NOT_FOUND);
            }
            if (!Constants.STATUS_PENDING.equals(doc.getString("approvalStatus"))) {
                throw new IllegalStateException(Constants.ERR_INVALID_STATE);
            }
            tx.update(ref, updates);
            return null;
        }).addOnSuccessListener(unused -> cb.onSuccess(null))
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "reviewGuestBooking failed", ex);
                    cb.onError(extractTransactionError(ex));
                });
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
        if (TextUtils.isEmpty(bookingId) || TextUtils.isEmpty(roomId)
                || bookingId.trim().isEmpty() || roomId.trim().isEmpty()) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        String trimmedRoomId = roomId.trim();
        DocumentReference bookingRef = firestore
                .collection(Constants.COLLECTION_GUEST_ROOMS).document(trimmedBookingId);
        DocumentReference roomRef = firestore
                .collection(Constants.COLLECTION_ROOMS).document(trimmedRoomId);
                .collection(Constants.COLLECTION_ROOMS).document(trimmedRoomId);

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

            int capacity = room.getCapacity() > 0 ? room.getCapacity() : 1;
            tx.update(bookingRef,
                    "allocatedRoomId", trimmedRoomId,
                    "allocatedRoomId", trimmedRoomId,
                    "approvalStatus", Constants.STATUS_ALLOCATED);
            tx.update(roomRef,
                    "occupancyStatus", Constants.ROOM_STATUS_FULL,
                    "currentCount", capacity);
            return null;
        }).addOnSuccessListener(unused -> cb.onSuccess(null))
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "allocateGuestRoom transaction failed", ex);
                    cb.onError(extractTransactionError(ex));
                });
    }

    // Tai danh sach phong GUEST dang VACANT de chon khi dat hoac cap phong
    public ListenerRegistration observeVacantGuestRooms(@NonNull ResultCallback<List<Room>> cb) {
        String sessionKey = resolveSessionKey();
        SampleOwner owner = resolveSampleOwner();

        if (BookingSampleStore.isFallbackActive(sessionKey)) {
            return BookingSampleStore.observeLocalVacantGuestRooms(sessionKey, owner.id, owner.name, cb);
        }

        AtomicBoolean removed = new AtomicBoolean(false);
        AtomicReference<ListenerRegistration> fallbackReg = new AtomicReference<>();

        ListenerRegistration firestoreReg = firestore.collection(Constants.COLLECTION_ROOMS)
                .whereEqualTo("type", Constants.ROOM_TYPE_GUEST)
                .whereEqualTo("occupancyStatus", Constants.ROOM_STATUS_VACANT)
                .addSnapshotListener((snap, e) -> {
                    if (removed.get()) {
                        return;
                    }
                    if (e != null) {
                        Log.e(TAG, "observeVacantGuestRooms failed", e);
                        String code = mapFirestoreError(e);
                        if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
                            ListenerRegistration local = BookingSampleStore.observeLocalVacantGuestRooms(
                                    sessionKey, owner.id, owner.name, cb);
                            if (!fallbackReg.compareAndSet(null, local) || removed.get()) {
                                local.remove();
                            }
                            return;
                        }
                        cb.onError(code);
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
                    rooms.sort((r1, r2) -> {
                        String id1 = r1.getRoomId() != null ? r1.getRoomId() : "";
                        String id2 = r2.getRoomId() != null ? r2.getRoomId() : "";
                        return id1.compareTo(id2);
                    });
                    cb.onSuccess(rooms);
                });
    }

    private boolean hasTimeSlotConflict(@Nullable QuerySnapshot snapshot,
            @Nullable String excludeAppointmentId,
            int candidateStartMinutes,
            int candidateDurationMinutes) {
        if (snapshot == null || snapshot.isEmpty()) {
            return false;
        }
        int candidateEnd = candidateStartMinutes + Math.max(1, candidateDurationMinutes);
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            if (excludeAppointmentId != null && Objects.equals(excludeAppointmentId, doc.getId())) {
                continue;
            }
            FacilityAppointment existing = parseAppointment(doc);
            if (existing == null) {
                continue;
            }
            int existingStart = parseTimeToMinutes(existing.getTime());
            if (existingStart < 0) {
                continue;
            }
            int existingDur = existing.getDuration() > 0
                    ? existing.getDuration()
                    : DEFAULT_FACILITY_DURATION_MINUTES;
            int existingEnd = existingStart + existingDur;
            if (candidateStartMinutes < existingEnd && existingStart < candidateEnd) {
                return true;
            }
        }
        return false;
    }

    private int parseTimeToMinutes(@Nullable String hhmm) {
        if (TextUtils.isEmpty(hhmm)) {
            return -1;
        }
        LocalTime parsed = parseIsoTime(hhmm.trim());
        return parsed != null ? parsed.getHour() * 60 + parsed.getMinute() : -1;
    }

    @Nullable
    private LocalDate parseIsoDate(@NonNull String isoDate) {
        if (isoDate.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(isoDate);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    @Nullable
    private LocalTime parseIsoTime(@NonNull String hhmm) {
        if (hhmm.isEmpty()) {
            return null;
        }
        try {
            return LocalTime.parse(hhmm);
        } catch (DateTimeParseException ex) {
            return null;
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

    @NonNull
    private String resolveSessionKey() {
        SessionManager session = SessionManager.getInstance();
        if (!TextUtils.isEmpty(session.getUid())) {
            return session.getUid();
        }
        return !TextUtils.isEmpty(session.getProfileId()) ? session.getProfileId() : "__guest__";
    }

    @NonNull
    private SampleOwner resolveSampleOwner() {
        SessionManager session = SessionManager.getInstance();
        if (Constants.ROLE_STUDENT.equals(session.getRole())) {
            String id = getCanonicalUserId();
            String name = !TextUtils.isEmpty(session.getName()) ? session.getName().trim() : "Sinh viên KTX";
            return new SampleOwner(!TextUtils.isEmpty(id) ? id : "22110001", name);
        }
        return new SampleOwner("22110001", "Nguyễn Minh Tuấn");
    }

    @NonNull
    private Set<String> resolveOwnUserIds() {
        SessionManager session = SessionManager.getInstance();
        Set<String> ids = new LinkedHashSet<>();
        if (!TextUtils.isEmpty(session.getProfileId())) {
            ids.add(session.getProfileId().trim());
        }
        if (!TextUtils.isEmpty(session.getUid())) {
            ids.add(session.getUid().trim());
        }
        return ids;
    }

    @Nullable
    private Set<String> resolveFilterIds(@Nullable String targetId) {
        if (TextUtils.isEmpty(targetId)) {
            return null;
        }
        String trimmed = targetId.trim();
        if (isOwnUserId(trimmed)) {
            Set<String> own = resolveOwnUserIds();
            return own.isEmpty() ? java.util.Collections.singleton(trimmed) : own;
        }
        return java.util.Collections.singleton(trimmed);
    }

    private boolean isOwnUserId(@Nullable String id) {
        if (TextUtils.isEmpty(id)) {
            return false;
        }
        SessionManager session = SessionManager.getInstance();
        String trimmed = id.trim();
        return trimmed.equals(session.getProfileId()) || trimmed.equals(session.getUid());
    }

    @NonNull
    private List<FacilityAppointment> parseAppointments(
            @Nullable com.google.firebase.firestore.QuerySnapshot snap) {
        List<FacilityAppointment> list = new ArrayList<>();
        if (snap != null) {
            for (DocumentSnapshot doc : snap.getDocuments()) {
                FacilityAppointment item = parseAppointment(doc);
                if (item != null) {
                    list.add(item);
                }
            }
        }
        return list;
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
            if (msg.contains(Constants.ERR_ALREADY_REVIEWED)) {
                return Constants.ERR_ALREADY_REVIEWED;
            }
            if (msg.contains(Constants.ERR_INVALID_STATE)) {
                return Constants.ERR_INVALID_STATE;
            }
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
        if (ex instanceof FirebaseNetworkException) {
            return Constants.ERR_NETWORK;
        }
        if (ex instanceof FirebaseFirestoreException firestoreEx) {
            FirebaseFirestoreException.Code code = firestoreEx.getCode();
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                return Constants.ERR_PERMISSION_DENIED;
            }
            if (code == FirebaseFirestoreException.Code.FAILED_PRECONDITION) {
                return Constants.ERR_FAILED_PRECONDITION;
            }
            if (code == FirebaseFirestoreException.Code.NOT_FOUND) {
                return Constants.ERR_NOT_FOUND;
            }
            if (code == FirebaseFirestoreException.Code.UNAUTHENTICATED) {
                return Constants.ERR_UNAUTHENTICATED;
            }
            if (code == FirebaseFirestoreException.Code.UNAVAILABLE
                    || code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED) {
                return Constants.ERR_NETWORK;
            }
        }
        return ex != null && ex.getLocalizedMessage() != null
                ? ex.getLocalizedMessage()
                : Constants.ERR_NETWORK;
    }

    private static final class SampleOwner {
        final String id;
        final String name;

        SampleOwner(@NonNull String id, @NonNull String name) {
            this.id = id;
            this.name = name;
        }
    }
}
