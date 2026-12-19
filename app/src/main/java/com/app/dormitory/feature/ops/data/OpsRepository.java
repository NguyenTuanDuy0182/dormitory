package com.app.dormitory.feature.ops.data;

import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.app.dormitory.core.CloudinaryUploader;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.FirebaseProvider;
import com.app.dormitory.core.ResultCallback;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.model.Complaint;
import com.app.dormitory.model.HmcMember;
import com.app.dormitory.model.StaffMember;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public class OpsRepository {

    private static final String TAG = "OpsRepository";

    private static final Set<String> VALID_COMPLAINT_TYPES = new HashSet<>(Arrays.asList(
            Constants.COMPLAINT_TYPE_ELECTRICAL,
            Constants.COMPLAINT_TYPE_PLUMBING,
            Constants.COMPLAINT_TYPE_FURNITURE,
            Constants.COMPLAINT_TYPE_CLEANING,
            Constants.COMPLAINT_TYPE_WIFI,
            Constants.COMPLAINT_TYPE_OTHER
    ));

    private static final Set<String> VALID_UPDATE_STATUSES = new HashSet<>(Arrays.asList(
            Constants.COMPLAINT_STATUS_ASSIGNED,
            Constants.COMPLAINT_STATUS_IN_PROGRESS,
            Constants.COMPLAINT_STATUS_RESOLVED,
            Constants.COMPLAINT_STATUS_CLOSED
    ));

    private static final Set<String> VALID_ROLE_FILTERS = new HashSet<>(Arrays.asList(
            Constants.ROLE_ADMIN,
            Constants.ROLE_SUPERVISOR,
            Constants.ROLE_WARDEN,
            Constants.ROLE_MAINTENANCE,
            Constants.ROLE_HMC
    ));

    private static final Set<String> VALID_SHIFTS = new HashSet<>(Arrays.asList(
            Constants.SHIFT_MORNING,
            Constants.SHIFT_AFTERNOON,
            Constants.SHIFT_NIGHT
    ));

    private final FirebaseFirestore db;

    public OpsRepository() {
        this.db = FirebaseProvider.getInstance().getFirestore();
    }

    // Observe complaints realtime filtered by studentId, staffMemberId, and status
    @Nullable
    public ListenerRegistration observeComplaints(@Nullable String studentId,
                                                  @Nullable String staffMemberId,
                                                  @Nullable String status,
                                                  @NonNull ResultCallback<List<Complaint>> cb) {
        SessionManager session = SessionManager.getInstance();
        String currentRole = session.getRole();
        if (Constants.ROLE_STUDENT.equals(currentRole)) {
            if (TextUtils.isEmpty(studentId) || !isOwnUserId(studentId)) {
                cb.onError(Constants.ERR_PERMISSION_DENIED);
                return null;
            }
        }

        String sessionKey = resolveSessionKey();
        SampleContext sampleCtx = resolveSampleContext();
        Set<String> studentFilterIds = resolveFilterIds(studentId);
        Set<String> staffFilterIds = resolveFilterIds(staffMemberId);

        if (OpsSampleStore.isFallbackActive(sessionKey)) {
            return OpsSampleStore.observeLocalComplaints(
                    sessionKey, sampleCtx.studentId, sampleCtx.studentName, sampleCtx.roomId,
                    sampleCtx.staffId, sampleCtx.staffName, studentFilterIds, staffFilterIds, status, cb);
        }

        Query q = db.collection(Constants.COLLECTION_COMPLAINTS);
        if (!TextUtils.isEmpty(studentId)) {
            q = q.whereEqualTo("studentId", studentId.trim());
        }
        if (!TextUtils.isEmpty(staffMemberId)) {
            q = q.whereEqualTo("staffMemberId", staffMemberId.trim());
        }
        if (!TextUtils.isEmpty(status)) {
            q = q.whereEqualTo("status", status.trim());
        }

        boolean canAutoSeed = TextUtils.isEmpty(status);
        AtomicBoolean removed = new AtomicBoolean(false);
        AtomicReference<ListenerRegistration> fallbackReg = new AtomicReference<>();

        ListenerRegistration firestoreReg = q.addSnapshotListener((snap, err) -> {
            if (removed.get()) {
                return;
            }
            if (err != null) {
                Log.e(TAG, "observeComplaints failed", err);
                String errCode = mapFirestoreError(err);
                if (Constants.ERR_PERMISSION_DENIED.equals(errCode)) {
                    switchToLocalComplaintFallback(
                            removed, fallbackReg, sessionKey, sampleCtx,
                            studentFilterIds, staffFilterIds, status, cb);
                    return;
                }
                cb.onError(errCode);
                return;
            }
            List<Complaint> list = new ArrayList<>();
            if (snap != null) {
                for (DocumentSnapshot doc : snap.getDocuments()) {
                    try {
                        Complaint item = doc.toObject(Complaint.class);
                        if (item != null) {
                            if (TextUtils.isEmpty(item.getComplaintId())) {
                                item.setComplaintId(doc.getId());
                            }
                            list.add(item);
                        }
                    } catch (RuntimeException ex) {
                        Log.e(TAG, "Failed to parse complaint " + doc.getId(), ex);
                    }
                }
            }
            if (list.isEmpty() && canAutoSeed && OpsSampleStore.markComplaintSeedAttempted(sessionKey)) {
                seedSampleComplaintsToFirestore(sessionKey, sampleCtx, () -> {
                    if (!removed.get()) {
                        switchToLocalComplaintFallback(
                                removed, fallbackReg, sessionKey, sampleCtx,
                                studentFilterIds, staffFilterIds, status, cb);
                    }
                }, cb);
                return;
            }
            // Sort client-side after Firestore equality filters so no composite index is required.
            OpsSampleStore.sortComplaints(list);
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

    private void switchToLocalComplaintFallback(@NonNull AtomicBoolean removed,
                                                @NonNull AtomicReference<ListenerRegistration> fallbackReg,
                                                @NonNull String sessionKey,
                                                @NonNull SampleContext ctx,
                                                @Nullable Set<String> studentIds,
                                                @Nullable Set<String> staffIds,
                                                @Nullable String status,
                                                @NonNull ResultCallback<List<Complaint>> cb) {
        if (removed.get() || fallbackReg.get() != null) {
            return;
        }
        ListenerRegistration local = OpsSampleStore.observeLocalComplaints(
                sessionKey, ctx.studentId, ctx.studentName, ctx.roomId,
                ctx.staffId, ctx.staffName, studentIds, staffIds, status, cb);
        if (!fallbackReg.compareAndSet(null, local) || removed.get()) {
            local.remove();
        }
    }

    private void seedSampleComplaintsToFirestore(@NonNull String sessionKey,
                                                 @NonNull SampleContext ctx,
                                                 @NonNull Runnable onPermissionDenied,
                                                 @NonNull ResultCallback<List<Complaint>> cb) {
        String role = SessionManager.getInstance().getRole();
        if (Constants.ROLE_STUDENT.equals(role) && !TextUtils.isEmpty(ctx.studentId)) {
            db.collection(Constants.COLLECTION_STUDENTS)
                    .document(ctx.studentId)
                    .get()
                    .addOnSuccessListener(doc -> {
                        String name = doc.exists() && !TextUtils.isEmpty(doc.getString("name"))
                                ? doc.getString("name") : ctx.studentName;
                        String room = doc.exists() && !TextUtils.isEmpty(doc.getString("roomId"))
                                ? doc.getString("roomId") : ctx.roomId;
                        commitComplaintSeedBatch(
                                new SampleContext(ctx.studentId, name, room, ctx.staffId, ctx.staffName),
                                onPermissionDenied, cb);
                    })
                    .addOnFailureListener(ex -> commitComplaintSeedBatch(ctx, onPermissionDenied, cb));
        } else {
            commitComplaintSeedBatch(ctx, onPermissionDenied, cb);
        }
    }

    private void commitComplaintSeedBatch(@NonNull SampleContext ctx,
                                          @NonNull Runnable onPermissionDenied,
                                          @NonNull ResultCallback<List<Complaint>> cb) {
        List<Complaint> samples = OpsSampleStore.buildSampleComplaints(
                ctx.studentId, ctx.studentName, ctx.roomId,
                ctx.staffId, ctx.staffName, System.currentTimeMillis());
        WriteBatch batch = db.batch();
        for (Complaint complaint : samples) {
            DocumentReference ref = db.collection(Constants.COLLECTION_COMPLAINTS)
                    .document(complaint.getComplaintId());
            batch.set(ref, complaint);
        }
        batch.commit().addOnFailureListener(ex -> {
            Log.e(TAG, "commitComplaintSeedBatch failed", ex);
            String errCode = mapFirestoreError(ex);
            if (Constants.ERR_PERMISSION_DENIED.equals(errCode)) {
                onPermissionDenied.run();
            } else {
                cb.onError(errCode);
            }
        });
    }

    // Fetch single complaint detail by document ID
    public void getComplaintById(@NonNull String complaintId, @NonNull ResultCallback<Complaint> cb) {
        if (TextUtils.isEmpty(complaintId)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }
        String trimmedId = complaintId.trim();
        String sessionKey = resolveSessionKey();
        if (OpsSampleStore.isFallbackActive(sessionKey) || trimmedId.startsWith("local_complaint_")) {
            Complaint local = OpsSampleStore.getLocalComplaintById(sessionKey, trimmedId);
            if (local != null) {
                cb.onSuccess(local);
            } else {
                cb.onError(Constants.ERR_VALIDATION);
            }
            return;
        }
        db.collection(Constants.COLLECTION_COMPLAINTS)
                .document(trimmedId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        cb.onError(Constants.ERR_VALIDATION);
                        return;
                    }
                    try {
                        Complaint item = doc.toObject(Complaint.class);
                        if (item == null) {
                            cb.onError(Constants.ERR_VALIDATION);
                            return;
                        }
                        if (TextUtils.isEmpty(item.getComplaintId())) {
                            item.setComplaintId(doc.getId());
                        }
                        cb.onSuccess(item);
                    } catch (RuntimeException ex) {
                        Log.e(TAG, "Failed to parse complaint " + trimmedId, ex);
                        cb.onError(Constants.ERR_VALIDATION);
                    }
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "getComplaintById failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    // Spec overload without image attachment
    public void raiseComplaint(@NonNull Complaint complaint, @NonNull ResultCallback<Void> cb) {
        raiseComplaint(complaint, null, cb);
    }

    // Create new complaint for STUDENT with optional Cloudinary evidence photo
    public void raiseComplaint(@NonNull Complaint complaint, @Nullable byte[] evidenceBytes,
                               @NonNull ResultCallback<Void> cb) {
        SessionManager session = SessionManager.getInstance();
        if (!Constants.ROLE_STUDENT.equals(session.getRole())) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }

        String type = complaint.getType() != null ? complaint.getType().trim() : "";
        String desc = complaint.getDescription() != null ? complaint.getDescription().trim() : "";
        if (!VALID_COMPLAINT_TYPES.contains(type) || desc.length() < 10) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        String studentId = !TextUtils.isEmpty(complaint.getStudentId())
                ? complaint.getStudentId()
                : session.getUid();
        if (TextUtils.isEmpty(studentId)) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }

        complaint.setStudentId(studentId);
        complaint.setType(type);
        complaint.setDescription(desc);

        String sessionKey = resolveSessionKey();
        if (OpsSampleStore.isFallbackActive(sessionKey)) {
            complaint.setStudentName(!TextUtils.isEmpty(session.getName()) ? session.getName() : "Sinh viên KTX");
            complaint.setRoomId(!TextUtils.isEmpty(complaint.getRoomId()) ? complaint.getRoomId() : "D02-302");
            OpsSampleStore.addLocalComplaint(sessionKey, complaint, cb);
            return;
        }

        // Fetch studentName & roomId from students/{studentId}
        db.collection(Constants.COLLECTION_STUDENTS)
                .document(studentId)
                .get()
                .addOnSuccessListener(studentDoc -> {
                    String studentName = studentDoc.exists() ? studentDoc.getString("name") : null;
                    String roomId = studentDoc.exists() ? studentDoc.getString("roomId") : null;
                    if (TextUtils.isEmpty(studentName)) {
                        studentName = session.getName() != null ? session.getName() : "";
                    }
                    complaint.setStudentName(studentName);
                    complaint.setRoomId(roomId != null ? roomId : "");

                    if (evidenceBytes != null && evidenceBytes.length > 0) {
                        String fileName = "complaint_" + System.currentTimeMillis() + ".jpg";
                        CloudinaryUploader.uploadImage(evidenceBytes, fileName, new ResultCallback<String>() {
                            @Override
                            public void onSuccess(@Nullable String url) {
                                complaint.setEvidenceImageUrl(url);
                                saveComplaintDocument(complaint, cb);
                            }

                            @Override
                            public void onError(@NonNull String errorMessage) {
                                cb.onError(errorMessage);
                            }
                        });
                    } else {
                        saveComplaintDocument(complaint, cb);
                    }
                })
                .addOnFailureListener(ex -> {
                    Log.w(TAG, "Failed to fetch student for complaint, using session fallback", ex);
                    complaint.setStudentName(session.getName() != null ? session.getName() : "");
                    complaint.setRoomId("");
                    saveComplaintDocument(complaint, cb);
                });
    }

    private void saveComplaintDocument(@NonNull Complaint complaint, @NonNull ResultCallback<Void> cb) {
        DocumentReference ref = db.collection(Constants.COLLECTION_COMPLAINTS).document();
        complaint.setComplaintId(ref.getId());
        complaint.setStatus(Constants.COMPLAINT_STATUS_OPEN);
        complaint.setComplaintDate(Timestamp.now());
        complaint.setStaffMemberId(null);
        complaint.setStaffName(null);

        ref.set(complaint)
                .addOnSuccessListener(unused -> cb.onSuccess(null))
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "Failed to save complaint", ex);
                    String code = mapFirestoreError(ex);
                    if (Constants.ERR_PERMISSION_DENIED.equals(code)) {
                        OpsSampleStore.addLocalComplaint(resolveSessionKey(), complaint, cb);
                    } else {
                        cb.onError(code);
                    }
                });
    }

    // Assign maintenance staff and/or update complaint status & resolution note
    public void assignOrUpdateComplaint(@NonNull String complaintId,
                                        @Nullable String staffMemberId,
                                        @NonNull String newStatus,
                                        @Nullable String resolutionNote,
                                        @NonNull ResultCallback<Void> cb) {
        if (TextUtils.isEmpty(complaintId) || !VALID_UPDATE_STATUSES.contains(newStatus)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        SessionManager session = SessionManager.getInstance();
        String currentRole = session.getRole();
        if (Constants.ROLE_STUDENT.equals(currentRole)) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }

        String trimmedId = complaintId.trim();
        String sessionKey = resolveSessionKey();
        if (OpsSampleStore.isFallbackActive(sessionKey) || trimmedId.startsWith("local_complaint_")) {
            OpsSampleStore.updateLocalComplaint(
                    trimmedId, staffMemberId, null, newStatus, resolutionNote, cb);
            return;
        }

        DocumentReference complaintRef = db.collection(Constants.COLLECTION_COMPLAINTS).document(trimmedId);
        complaintRef.get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        cb.onError(Constants.ERR_VALIDATION);
                        return;
                    }

                    String currentStatus = doc.getString("status");
                    if (Constants.COMPLAINT_STATUS_CLOSED.equals(currentStatus)) {
                        cb.onError(Constants.ERR_ALREADY_CLOSED);
                        return;
                    }

                    if (Constants.ROLE_MAINTENANCE.equals(currentRole)) {
                        String assignedStaffId = doc.getString("staffMemberId");
                        String myUid = session.getUid();
                        String myProfileId = session.getProfileId();
                        boolean isMine = !TextUtils.isEmpty(assignedStaffId)
                                && (assignedStaffId.equals(myUid) || assignedStaffId.equals(myProfileId));
                        if (!isMine) {
                            cb.onError(Constants.ERR_PERMISSION_DENIED);
                            return;
                        }
                    }

                    Map<String, Object> updates = new HashMap<>();
                    updates.put("status", newStatus);
                    if (resolutionNote != null) {
                        updates.put("resolutionNote", resolutionNote.trim());
                    }

                    if (!TextUtils.isEmpty(staffMemberId)) {
                        String trimmedStaffId = staffMemberId.trim();
                        db.collection(Constants.COLLECTION_STAFF)
                                .document(trimmedStaffId)
                                .get()
                                .addOnSuccessListener(staffDoc -> {
                                    if (!staffDoc.exists()) {
                                        cb.onError(Constants.ERR_STAFF_NOT_FOUND);
                                        return;
                                    }
                                    String staffName = staffDoc.getString("name");
                                    updates.put("staffMemberId", trimmedStaffId);
                                    updates.put("staffName", staffName != null ? staffName : "");
                                    commitComplaintUpdate(complaintRef, updates, cb);
                                })
                                .addOnFailureListener(ex -> {
                                    Log.e(TAG, "Failed to verify staff " + trimmedStaffId, ex);
                                    cb.onError(mapFirestoreError(ex));
                                });
                    } else {
                        commitComplaintUpdate(complaintRef, updates, cb);
                    }
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "Failed to read complaint " + complaintId, ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    private void commitComplaintUpdate(@NonNull DocumentReference complaintRef,
                                       @NonNull Map<String, Object> updates,
                                       @NonNull ResultCallback<Void> cb) {
        complaintRef.update(updates)
                .addOnSuccessListener(unused -> cb.onSuccess(null))
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "Failed to update complaint", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    // Observe staff (4 roles) or HMC members normalized into List<StaffMember>
    @Nullable
    public ListenerRegistration observeStaffOrHmc(@NonNull String roleFilter,
                                                  @Nullable String dormitoryOrWing,
                                                  @NonNull ResultCallback<List<StaffMember>> cb) {
        if (!VALID_ROLE_FILTERS.contains(roleFilter)) {
            cb.onError(Constants.ERR_INVALID_ROLE_FILTER);
            return null;
        }

        String areaFilter = dormitoryOrWing != null ? dormitoryOrWing.trim() : "";

        if (Constants.ROLE_HMC.equals(roleFilter)) {
            Query q = db.collection(Constants.COLLECTION_HMC_MEMBERS).orderBy("wing");
            if (!TextUtils.isEmpty(areaFilter)) {
                q = q.whereEqualTo("wing", areaFilter);
            }
            return q.addSnapshotListener((snap, err) -> {
                if (err != null) {
                    Log.e(TAG, "observeStaffOrHmc (HMC) failed", err);
                    cb.onError(mapFirestoreError(err));
                    return;
                }
                List<StaffMember> list = new ArrayList<>();
                if (snap != null) {
                    for (DocumentSnapshot doc : snap.getDocuments()) {
                        try {
                            HmcMember hmc = doc.toObject(HmcMember.class);
                            if (hmc != null) {
                                if (TextUtils.isEmpty(hmc.getMemberId())) {
                                    hmc.setMemberId(doc.getId());
                                }
                                list.add(hmc.toStaffMember());
                            }
                        } catch (RuntimeException ex) {
                            Log.e(TAG, "Failed to parse hmc_member " + doc.getId(), ex);
                        }
                    }
                }
                cb.onSuccess(list);
            });
        }

        Query q = db.collection(Constants.COLLECTION_STAFF).whereEqualTo("role", roleFilter);
        if (!TextUtils.isEmpty(areaFilter)) {
            q = q.whereEqualTo("dormitoryAssigned", areaFilter);
        }
        return q.addSnapshotListener((snap, err) -> {
            if (err != null) {
                Log.e(TAG, "observeStaffOrHmc (staff) failed", err);
                cb.onError(mapFirestoreError(err));
                return;
            }
            List<StaffMember> list = new ArrayList<>();
            if (snap != null) {
                for (DocumentSnapshot doc : snap.getDocuments()) {
                    try {
                        StaffMember staff = doc.toObject(StaffMember.class);
                        if (staff != null) {
                            if (TextUtils.isEmpty(staff.getId())) {
                                staff.setId(doc.getId());
                            }
                            list.add(staff);
                        }
                    } catch (RuntimeException ex) {
                        Log.e(TAG, "Failed to parse staff " + doc.getId(), ex);
                    }
                }
            }
            cb.onSuccess(list);
        });
    }

    // Create a new Staff member in staff/{id} or appoint a Student into hmc_members/{id}
    public void createStaffOrHmc(@NonNull String targetRole, @NonNull StaffMember member,
                                 @NonNull ResultCallback<Void> cb) {
        String currentRole = SessionManager.getInstance().getRole();
        boolean canCreate = Constants.ROLE_ADMIN.equals(currentRole)
                || Constants.ROLE_SUPERVISOR.equals(currentRole)
                || Constants.ROLE_WARDEN.equals(currentRole);
        if (!canCreate) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }
        if (!VALID_ROLE_FILTERS.contains(targetRole)) {
            cb.onError(Constants.ERR_INVALID_ROLE_FILTER);
            return;
        }

        if (Constants.ROLE_HMC.equals(targetRole)) {
            createHmcMember(member, cb);
            return;
        }

        if (TextUtils.isEmpty(member.getName()) || TextUtils.isEmpty(member.getContact())) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        if (Constants.ROLE_MAINTENANCE.equals(targetRole)) {
            if (!VALID_SHIFTS.contains(member.getShift()) || TextUtils.isEmpty(member.getSpecialty())) {
                cb.onError(Constants.ERR_VALIDATION);
                return;
            }
            saveStaffDocument(targetRole, member, cb);
            return;
        }

        if (Constants.ROLE_SUPERVISOR.equals(targetRole) || Constants.ROLE_WARDEN.equals(targetRole)) {
            if (TextUtils.isEmpty(member.getManagerId()) || TextUtils.isEmpty(member.getDormitoryAssigned())) {
                cb.onError(Constants.ERR_VALIDATION);
                return;
            }
            String managerId = member.getManagerId().trim();
            db.collection(Constants.COLLECTION_STAFF)
                    .document(managerId)
                    .get()
                    .addOnSuccessListener(managerDoc -> {
                        if (!managerDoc.exists()) {
                            cb.onError(Constants.ERR_MANAGER_NOT_FOUND);
                            return;
                        }
                        member.setManagerId(managerId);
                        saveStaffDocument(targetRole, member, cb);
                    })
                    .addOnFailureListener(ex -> {
                        Log.e(TAG, "Failed to verify managerId " + managerId, ex);
                        cb.onError(mapFirestoreError(ex));
                    });
            return;
        }

        // ADMIN role
        saveStaffDocument(targetRole, member, cb);
    }

    private void createHmcMember(@NonNull StaffMember input, @NonNull ResultCallback<Void> cb) {
        if (TextUtils.isEmpty(input.getStudentId())
                || TextUtils.isEmpty(input.getManagerId())
                || TextUtils.isEmpty(input.getWing())
                || TextUtils.isEmpty(input.getFloor())
                || TextUtils.isEmpty(input.getContact())) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        String rawStudentKey = input.getStudentId().trim();
        String wardenId = input.getManagerId().trim();

        // Check students/{uid} first, fallback to matching studentId (MSSV) field
        db.collection(Constants.COLLECTION_STUDENTS)
                .document(rawStudentKey)
                .get()
                .addOnSuccessListener(studentDoc -> {
                    if (studentDoc.exists()) {
                        verifyWardenAndSaveHmc(studentDoc.getId(), studentDoc.getString("name"), wardenId, input, cb);
                    } else {
                        db.collection(Constants.COLLECTION_STUDENTS)
                                .whereEqualTo("studentId", rawStudentKey)
                                .limit(1)
                                .get()
                                .addOnSuccessListener(querySnap -> {
                                    if (querySnap.isEmpty()) {
                                        cb.onError(Constants.ERR_STUDENT_NOT_FOUND);
                                        return;
                                    }
                                    DocumentSnapshot matched = querySnap.getDocuments().get(0);
                                    verifyWardenAndSaveHmc(matched.getId(), matched.getString("name"), wardenId, input, cb);
                                })
                                .addOnFailureListener(ex -> {
                                    Log.e(TAG, "Failed to lookup student by MSSV", ex);
                                    cb.onError(mapFirestoreError(ex));
                                });
                    }
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "Failed to verify student " + rawStudentKey, ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    private void verifyWardenAndSaveHmc(@NonNull String resolvedStudentId, @Nullable String studentName,
                                        @NonNull String wardenId, @NonNull StaffMember input,
                                        @NonNull ResultCallback<Void> cb) {
        db.collection(Constants.COLLECTION_STAFF)
                .document(wardenId)
                .get()
                .addOnSuccessListener(wardenDoc -> {
                    if (!wardenDoc.exists()) {
                        cb.onError(Constants.ERR_MANAGER_NOT_FOUND);
                        return;
                    }
                    DocumentReference ref = db.collection(Constants.COLLECTION_HMC_MEMBERS).document();
                    HmcMember hmc = new HmcMember();
                    hmc.setMemberId(ref.getId());
                    hmc.setStudentId(resolvedStudentId);
                    hmc.setStudentName(studentName != null ? studentName : resolvedStudentId);
                    hmc.setWardenId(wardenId);
                    hmc.setWing(input.getWing().trim());
                    hmc.setFloor(input.getFloor().trim());
                    hmc.setContact(input.getContact().trim());

                    ref.set(hmc)
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "Failed to save hmc_member", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "Failed to verify warden " + wardenId, ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    private void saveStaffDocument(@NonNull String targetRole, @NonNull StaffMember member,
                                   @NonNull ResultCallback<Void> cb) {
        DocumentReference ref = db.collection(Constants.COLLECTION_STAFF).document();
        member.setId(ref.getId());
        member.setRole(targetRole);
        ref.set(member)
                .addOnSuccessListener(unused -> cb.onSuccess(null))
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "Failed to save staff member", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    @NonNull
    private String resolveSessionKey() {
        SessionManager session = SessionManager.getInstance();
        if (!TextUtils.isEmpty(session.getUid())) {
            return session.getUid();
        }
        return !TextUtils.isEmpty(session.getProfileId()) ? session.getProfileId() : "__ops__";
    }

    @NonNull
    private SampleContext resolveSampleContext() {
        SessionManager session = SessionManager.getInstance();
        String role = session.getRole();
        String studentId = Constants.ROLE_STUDENT.equals(role) && !TextUtils.isEmpty(session.getUid())
                ? session.getUid() : "22110001";
        String studentName = Constants.ROLE_STUDENT.equals(role) && !TextUtils.isEmpty(session.getName())
                ? session.getName().trim() : "Nguyễn Minh Tuấn";
        String staffId = Constants.ROLE_MAINTENANCE.equals(role)
                ? (!TextUtils.isEmpty(session.getProfileId()) ? session.getProfileId()
                : (!TextUtils.isEmpty(session.getUid()) ? session.getUid() : "STAFF-MAINT-01"))
                : "STAFF-MAINT-01";
        String staffName = Constants.ROLE_MAINTENANCE.equals(role) && !TextUtils.isEmpty(session.getName())
                ? session.getName().trim() : "Trần Văn Minh (Kỹ thuật)";
        return new SampleContext(studentId, studentName, "D02-302", staffId, staffName);
    }

    private boolean isOwnUserId(@Nullable String id) {
        if (TextUtils.isEmpty(id)) {
            return false;
        }
        SessionManager session = SessionManager.getInstance();
        String trimmed = id.trim();
        return trimmed.equals(session.getUid()) || trimmed.equals(session.getProfileId());
    }

    @Nullable
    private Set<String> resolveFilterIds(@Nullable String targetId) {
        if (TextUtils.isEmpty(targetId)) {
            return null;
        }
        String trimmed = targetId.trim();
        if (isOwnUserId(trimmed)) {
            SessionManager session = SessionManager.getInstance();
            Set<String> ids = new LinkedHashSet<>();
            if (!TextUtils.isEmpty(session.getUid())) {
                ids.add(session.getUid().trim());
            }
            if (!TextUtils.isEmpty(session.getProfileId())) {
                ids.add(session.getProfileId().trim());
            }
            return ids.isEmpty() ? Collections.singleton(trimmed) : ids;
        }
        return Collections.singleton(trimmed);
    }

    private static final class SampleContext {
        final String studentId;
        final String studentName;
        final String roomId;
        final String staffId;
        final String staffName;

        SampleContext(@NonNull String studentId,
                      @NonNull String studentName,
                      @NonNull String roomId,
                      @NonNull String staffId,
                      @NonNull String staffName) {
            this.studentId = studentId;
            this.studentName = studentName;
            this.roomId = roomId;
            this.staffId = staffId;
            this.staffName = staffName;
        }
    }

    @NonNull
    private String mapFirestoreError(@Nullable Exception ex) {
        if (ex instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) ex).getCode();
            if (code == FirebaseFirestoreException.Code.FAILED_PRECONDITION) {
                return Constants.ERR_FAILED_PRECONDITION;
            }
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                return Constants.ERR_PERMISSION_DENIED;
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
}
