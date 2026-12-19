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
import com.google.firebase.firestore.WriteBatch;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public class BookingRepository {

    private static final String TAG = "BookingRepository";
    private static final String TIME_REGEX = "^([01]\\d|2[0-3]):[0-5]\\d$";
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
        String sessionKey = resolveSessionKey();
        SampleOwner owner = resolveSampleOwner();
        Set<String> studentFilterIds = resolveFilterIds(studentId);

        if (BookingSampleStore.isFallbackActive(sessionKey)) {
            return BookingSampleStore.observeLocalFacilities(
                    sessionKey, owner.id, owner.name, type, date, studentFilterIds, null, cb);
        }

        Query query = firestore.collection(Constants.COLLECTION_SHARED_FACILITIES);
        if (!TextUtils.isEmpty(type)) {
            query = query.whereEqualTo("type", type.trim().toUpperCase(Locale.ROOT));
        }
        if (!TextUtils.isEmpty(date)) {
            query = query.whereEqualTo("date", date.trim());
        }
        if (!TextUtils.isEmpty(studentId)) {
            if (studentFilterIds.size() > 1) {
                query = query.whereIn("studentId", new ArrayList<>(studentFilterIds));
            } else {
                query = query.whereEqualTo("studentId", studentId.trim());
            }
        }

        boolean canAutoSeed = TextUtils.isEmpty(type) && TextUtils.isEmpty(date) && TextUtils.isEmpty(studentId);
        return observeFacilityQuery(
                query, sessionKey, owner, type, date, studentFilterIds, null, canAutoSeed, cb);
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
        return observeFacilityQuery(
                query, sessionKey, owner, null, null, null, Constants.STATUS_PENDING, true, cb);
    }

    /**
     * Observes a single shared-facility appointment in realtime by its ID, with local fallback.
     */
    public ListenerRegistration observeFacilityById(@NonNull String appointmentId,
                                                    @NonNull ResultCallback<FacilityAppointment> cb) {
        if (TextUtils.isEmpty(appointmentId)) {
            cb.onError(Constants.ERR_NOT_FOUND);
            return () -> {
            };
        }
        String trimmedId = appointmentId.trim();
        String sessionKey = resolveSessionKey();
        SampleOwner owner = resolveSampleOwner();

        if (BookingSampleStore.isFallbackActive(sessionKey) || trimmedId.startsWith("local_fac_")) {
            return BookingSampleStore.observeLocalFacilityById(
                    sessionKey, owner.id, owner.name, trimmedId, cb);
        }

        AtomicBoolean removed = new AtomicBoolean(false);
        AtomicReference<ListenerRegistration> fallbackReg = new AtomicReference<>();

        ListenerRegistration firestoreReg = firestore
                .collection(Constants.COLLECTION_SHARED_FACILITIES)
                .document(trimmedId)
                .addSnapshotListener((doc, e) -> {
                    if (removed.get()) {
                        return;
                    }
                    if (e != null) {
                        Log.e(TAG, "observeFacilityById failed", e);
                        String errCode = mapFirestoreError(e);
                        if (Constants.ERR_PERMISSION_DENIED.equals(errCode)) {
                            ListenerRegistration local = BookingSampleStore.observeLocalFacilityById(
                                    sessionKey, owner.id, owner.name, trimmedId, cb);
                            if (!fallbackReg.compareAndSet(null, local) || removed.get()) {
                                local.remove();
                            }
                            return;
                        }
                        cb.onError(errCode);
                        return;
                    }
                    FacilityAppointment appt = parseAppointment(doc);
                    if (appt == null) {
                        cb.onError(Constants.ERR_NOT_FOUND);
                        return;
                    }
                    cb.onSuccess(appt);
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

    private ListenerRegistration observeFacilityQuery(@NonNull Query query,
                                                      @NonNull String sessionKey,
                                                      @NonNull SampleOwner owner,
                                                      @Nullable String type,
                                                      @Nullable String date,
                                                      @Nullable Set<String> studentIds,
                                                      @Nullable String statusFilter,
                                                      boolean canAutoSeed,
                                                      @NonNull ResultCallback<List<FacilityAppointment>> cb) {
        AtomicBoolean removed = new AtomicBoolean(false);
        AtomicReference<ListenerRegistration> fallbackReg = new AtomicReference<>();

        ListenerRegistration firestoreReg = query.addSnapshotListener((snap, e) -> {
            if (removed.get()) {
                return;
            }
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
            if (list.isEmpty() && canAutoSeed && BookingSampleStore.markFacilitySeedAttempted(sessionKey)) {
                seedSampleFacilitiesToFirestore(sessionKey, owner, () -> {
                    if (!removed.get()) {
                        switchToLocalFacilityFallback(
                                removed, fallbackReg, sessionKey, owner, type, date, studentIds, statusFilter, cb);
                    }
                }, cb);
                return;
            }
            // Sort after applying Firestore equality filters so the list needs no composite index.
            BookingSampleStore.sortFacilities(list);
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
        List<FacilityAppointment> samples =
                BookingSampleStore.buildSampleFacilities(owner.id, owner.name, LocalDate.now());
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
        String resourceLabel = appt.getResourceLabel() != null ? appt.getResourceLabel().trim() : "";
        if (BookingFacilityCatalog.isUnitBased(type) && resourceLabel.isEmpty()) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        String studentId = !TextUtils.isEmpty(appt.getStudentId())
                ? appt.getStudentId().trim() : getCanonicalUserId();
        String studentName = !TextUtils.isEmpty(appt.getStudentName())
                ? appt.getStudentName().trim() : session.getName();
        appt.setStudentId(studentId);
        appt.setStudentName(studentName != null ? studentName : "");
        appt.setType(type);
        appt.setDate(date);
        appt.setTime(time);
        appt.setResourceLabel(resourceLabel.isEmpty() ? null : resourceLabel);

        String sessionKey = resolveSessionKey();
        SampleOwner owner = resolveSampleOwner();
        if (BookingSampleStore.isFallbackActive(sessionKey)) {
            BookingSampleStore.addLocalFacility(sessionKey, owner.id, owner.name, appt, cb);
            return;
        }

        firestore.collection(Constants.COLLECTION_SHARED_FACILITIES)
                .whereEqualTo("type", type)
                .whereEqualTo("date", date)
                .whereEqualTo("time", time)
                .whereEqualTo("status", Constants.STATUS_APPROVED)
                .get()
                .addOnSuccessListener(snap -> {
                    List<FacilityAppointment> approved = parseAppointments(snap);
                    if (BookingFacilityCatalog.hasSlotConflict(appt, approved)) {
                        cb.onError(Constants.ERR_SLOT_CONFLICT);
                        return;
                    }
                    DocumentReference ref = firestore
                            .collection(Constants.COLLECTION_SHARED_FACILITIES).document();
                    appt.setAppointmentId(ref.getId());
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
                    String code = mapFirestoreError(ex);
                    if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
                        BookingSampleStore.addLocalFacility(sessionKey, owner.id, owner.name, appt, cb);
                    } else {
                        cb.onError(code);
                    }
                });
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
        String trimmedId = appointmentId.trim();
        String trimmedSupervisor = supervisorId.trim();
        String cleanDecision = decision.trim().toUpperCase(Locale.ROOT);
        if (trimmedId.isEmpty() || trimmedSupervisor.isEmpty()
                || (!Constants.STATUS_APPROVED.equals(cleanDecision)
                && !Constants.STATUS_REJECTED.equals(cleanDecision))) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        String sessionKey = resolveSessionKey();
        if (BookingSampleStore.isFallbackActive(sessionKey) || trimmedId.startsWith("local_fac_")) {
            BookingSampleStore.reviewLocalFacility(trimmedId, trimmedSupervisor, cleanDecision, reason, cb);
            return;
        }

        DocumentReference ref = firestore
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
                        firestore.collection(Constants.COLLECTION_SHARED_FACILITIES)
                                .whereEqualTo("type", appt.getType())
                                .whereEqualTo("date", appt.getDate())
                                .whereEqualTo("time", appt.getTime())
                                .whereEqualTo("status", Constants.STATUS_APPROVED)
                                .get()
                                .addOnSuccessListener(conflictSnap -> {
                                    List<FacilityAppointment> approved = parseAppointments(conflictSnap);
                                    if (BookingFacilityCatalog.hasSlotConflict(appt, approved)) {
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
                    if (!doc.exists()) {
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

        String sessionKey = resolveSessionKey();
        SampleOwner owner = resolveSampleOwner();
        Set<String> requesterFilterIds = resolveFilterIds(requesterId);

        if (BookingSampleStore.isFallbackActive(sessionKey)) {
            return BookingSampleStore.observeLocalGuestBookings(
                    sessionKey, owner.id, owner.name, approvalStatus, requesterFilterIds, cb);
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
            if (list.isEmpty() && canAutoSeed && BookingSampleStore.markGuestSeedAttempted(sessionKey)) {
                seedSampleGuestBookingsToFirestore(sessionKey, owner, () -> {
                    if (!removed.get()) {
                        switchToLocalGuestFallback(
                                removed, fallbackReg, sessionKey, owner, approvalStatus, requesterFilterIds, cb);
                    }
                }, cb);
                return;
            }
            BookingSampleStore.sortGuestBookings(list);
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
        List<GuestRoomBooking> samples =
                BookingSampleStore.buildSampleGuestBookings(owner.id, owner.name, LocalDate.now());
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
     * Observes a single guest-room booking in realtime by its ID, with local fallback.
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
        if (!isDateTodayOrFuture(date)) {
            cb.onError(Constants.ERR_PAST_DATE);
            return;
        }
        if (booking.getDuration() < 1 || booking.getDuration() > 14) {
            cb.onError(Constants.ERR_INVALID_DURATION);
            return;
        }

        booking.setRequesterId(!TextUtils.isEmpty(booking.getRequesterId())
                ? booking.getRequesterId().trim() : getCanonicalUserId());
        booking.setRequesterName(!TextUtils.isEmpty(booking.getRequesterName())
                ? booking.getRequesterName().trim() : session.getName());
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
        String cleanDecision = decision.trim().toUpperCase(Locale.ROOT);
        if (!Constants.STATUS_APPROVED.equals(cleanDecision)
                && !Constants.STATUS_REJECTED.equals(cleanDecision)) {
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

        String trimmedBookingId = bookingId.trim();
        String trimmedRoomId = roomId.trim();
        String sessionKey = resolveSessionKey();
        if (BookingSampleStore.isFallbackActive(sessionKey) || trimmedBookingId.startsWith("local_guest_")) {
            BookingSampleStore.allocateLocalGuestRoom(trimmedBookingId, trimmedRoomId, cb);
            return;
        }

        DocumentReference bookingRef = firestore
                .collection(Constants.COLLECTION_GUEST_ROOMS).document(trimmedBookingId);
        DocumentReference roomRef = firestore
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

            tx.update(bookingRef,
                    "allocatedRoomId", trimmedRoomId,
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
                    if (rooms.isEmpty()
                            && Constants.ROLE_ADMIN.equals(SessionManager.getInstance().getRole())
                            && BookingSampleStore.markGuestRoomSeedAttempted(sessionKey)) {
                        seedSampleGuestRoomsToFirestore(rooms, cb);
                        return;
                    }
                    cb.onSuccess(rooms);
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

    private void seedSampleGuestRoomsToFirestore(@NonNull List<Room> emptyFallback,
                                                 @NonNull ResultCallback<List<Room>> cb) {
        List<Room> samples = BookingSampleStore.buildSampleGuestRooms();
        WriteBatch batch = firestore.batch();
        for (Room room : samples) {
            DocumentReference ref = firestore.collection(Constants.COLLECTION_ROOMS).document(room.getRoomId());
            batch.set(ref, room);
        }
        batch.commit().addOnFailureListener(ex -> {
            Log.w(TAG, "seedSampleGuestRoomsToFirestore skipped or denied", ex);
            cb.onSuccess(emptyFallback);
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

    private static final class SampleOwner {
        final String id;
        final String name;

        SampleOwner(@NonNull String id, @NonNull String name) {
            this.id = id;
            this.name = name;
        }
    }
}
