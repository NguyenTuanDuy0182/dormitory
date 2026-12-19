package com.app.dormitory.feature.ops.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.app.dormitory.core.Constants;
import com.app.dormitory.core.ResultCallback;
import com.app.dormitory.model.Complaint;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Provides deterministic sample complaint records for Firestore seeding and an in-session
 * local fallback store when Firestore denies access.
 */
public final class OpsSampleStore {

    private static final long HOUR_MS = 60L * 60L * 1000L;
    private static final long DAY_MS = 24L * HOUR_MS;
    private static final String DEFAULT_ROOM = "D02-302";

    private static final Object LOCK = new Object();
    private static final Set<String> ATTEMPTED_COMPLAINT_SEEDS = new HashSet<>();

    private static String activeSessionKey = "";
    private static boolean fallbackActive = false;
    private static boolean fallbackNoticePending = false;
    private static final List<Complaint> LOCAL_COMPLAINTS = new ArrayList<>();
    private static final List<LocalComplaintSub> COMPLAINT_SUBS = new ArrayList<>();

    private OpsSampleStore() {
    }

    /**
     * Builds realistic sample complaints tied to {@code studentId} and optionally {@code staffId}.
     */
    @NonNull
    public static List<Complaint> buildSampleComplaints(@NonNull String studentId,
                                                        @NonNull String studentName,
                                                        @Nullable String roomId,
                                                        @Nullable String staffId,
                                                        @Nullable String staffName,
                                                        long nowMillis) {
        String cleanStudentId = isBlank(studentId) ? "22110001" : studentId.trim();
        String cleanStudentName = isBlank(studentName) ? "Nguyễn Minh Tuấn" : studentName.trim();
        String cleanRoom = isBlank(roomId) ? DEFAULT_ROOM : roomId.trim();
        String cleanStaffId = isBlank(staffId) ? "STAFF-MAINT-01" : staffId.trim();
        String cleanStaffName = isBlank(staffName) ? "Trần Văn Minh (Kỹ thuật)" : staffName.trim();
        String suffix = sanitizeId(cleanStudentId + "_" + cleanStaffId);

        List<Complaint> list = new ArrayList<>();

        Complaint open = new Complaint();
        open.setComplaintId("sample_complaint_open_" + suffix);
        open.setStudentId(cleanStudentId);
        open.setStudentName(cleanStudentName);
        open.setRoomId(cleanRoom);
        open.setType(Constants.COMPLAINT_TYPE_ELECTRICAL);
        open.setDescription("Đèn tuýp bàn học bị chập chờn và phát ra tiếng rè khi bật công tắc.");
        open.setComplaintDate(new Timestamp(new Date(nowMillis - 2 * HOUR_MS)));
        open.setStatus(Constants.COMPLAINT_STATUS_OPEN);
        list.add(open);

        Complaint inProgress = new Complaint();
        inProgress.setComplaintId("sample_complaint_progress_" + suffix);
        inProgress.setStudentId(cleanStudentId);
        inProgress.setStudentName(cleanStudentName);
        inProgress.setRoomId(cleanRoom);
        inProgress.setType(Constants.COMPLAINT_TYPE_WIFI);
        inProgress.setDescription("Sóng Wi-Fi cuối hành lang yếu và hay mất kết nối vào buổi tối.");
        inProgress.setComplaintDate(new Timestamp(new Date(nowMillis - DAY_MS)));
        inProgress.setStatus(Constants.COMPLAINT_STATUS_IN_PROGRESS);
        inProgress.setStaffMemberId(cleanStaffId);
        inProgress.setStaffName(cleanStaffName);
        inProgress.setResolutionNote("Đang kiểm tra bộ phát Wi-Fi khu vực tầng.");
        list.add(inProgress);

        Complaint resolved = new Complaint();
        resolved.setComplaintId("sample_complaint_resolved_" + suffix);
        resolved.setStudentId(cleanStudentId);
        resolved.setStudentName(cleanStudentName);
        resolved.setRoomId(cleanRoom);
        resolved.setType(Constants.COMPLAINT_TYPE_PLUMBING);
        resolved.setDescription("Vòi nước bồn rửa phòng tắm bị rỉ nhẹ ở khớp nối ống.");
        resolved.setComplaintDate(new Timestamp(new Date(nowMillis - 3 * DAY_MS)));
        resolved.setStatus(Constants.COMPLAINT_STATUS_RESOLVED);
        resolved.setStaffMemberId(cleanStaffId);
        resolved.setStaffName(cleanStaffName);
        resolved.setResolutionNote("Đã thay ron cao su và kiểm tra lại đường ống.");
        list.add(resolved);

        sortComplaints(list);
        return list;
    }

    public static void sortComplaints(@NonNull List<Complaint> list) {
        list.sort((a, b) -> Long.compare(b.getComplaintTimeMillis(), a.getComplaintTimeMillis()));
    }

    @NonNull
    public static List<Complaint> filterComplaints(@NonNull List<Complaint> source,
                                                   @Nullable Set<String> studentIds,
                                                   @Nullable Set<String> staffIds,
                                                   @Nullable String status) {
        String cleanStatus = !isBlank(status) ? status.trim() : null;
        List<Complaint> result = new ArrayList<>();
        for (Complaint item : source) {
            if (item == null) {
                continue;
            }
            if (studentIds != null && !studentIds.isEmpty()
                    && !studentIds.contains(item.getStudentId())) {
                continue;
            }
            if (staffIds != null && !staffIds.isEmpty()
                    && !staffIds.contains(item.getStaffMemberId())) {
                continue;
            }
            if (cleanStatus != null && !cleanStatus.equals(item.getStatus())) {
                continue;
            }
            result.add(copyComplaint(item));
        }
        sortComplaints(result);
        return result;
    }

    public static boolean markComplaintSeedAttempted(@NonNull String seedKey) {
        synchronized (LOCK) {
            return ATTEMPTED_COMPLAINT_SEEDS.add(seedKey);
        }
    }

    public static boolean isFallbackActive(@NonNull String sessionKey) {
        synchronized (LOCK) {
            ensureSessionLocked(sessionKey, sessionKey, "", DEFAULT_ROOM, null, null);
            return fallbackActive;
        }
    }

    public static void activateFallback(@NonNull String sessionKey,
                                        @NonNull String studentId,
                                        @NonNull String studentName,
                                        @Nullable String roomId,
                                        @Nullable String staffId,
                                        @Nullable String staffName) {
        synchronized (LOCK) {
            ensureSessionLocked(sessionKey, studentId, studentName, roomId, staffId, staffName);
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
    public static ListenerRegistration observeLocalComplaints(@NonNull String sessionKey,
                                                              @NonNull String defaultStudentId,
                                                              @NonNull String defaultStudentName,
                                                              @Nullable String defaultRoomId,
                                                              @Nullable String defaultStaffId,
                                                              @Nullable String defaultStaffName,
                                                              @Nullable Set<String> studentIds,
                                                              @Nullable Set<String> staffIds,
                                                              @Nullable String status,
                                                              @NonNull ResultCallback<List<Complaint>> cb) {
        final LocalComplaintSub sub;
        final List<Complaint> snapshot;
        synchronized (LOCK) {
            activateFallback(sessionKey, defaultStudentId, defaultStudentName,
                    defaultRoomId, defaultStaffId, defaultStaffName);
            sub = new LocalComplaintSub(studentIds, staffIds, status, cb);
            COMPLAINT_SUBS.add(sub);
            snapshot = filterComplaints(LOCAL_COMPLAINTS, studentIds, staffIds, status);
        }
        cb.onSuccess(snapshot);
        return () -> {
            synchronized (LOCK) {
                COMPLAINT_SUBS.remove(sub);
            }
        };
    }

    @Nullable
    public static Complaint getLocalComplaintById(@NonNull String sessionKey, @NonNull String complaintId) {
        synchronized (LOCK) {
            if (!sessionKey.equals(activeSessionKey)) {
                return null;
            }
            for (Complaint item : LOCAL_COMPLAINTS) {
                if (complaintId.equals(item.getComplaintId())) {
                    return copyComplaint(item);
                }
            }
            return null;
        }
    }

    public static void addLocalComplaint(@NonNull String sessionKey,
                                         @NonNull Complaint complaint,
                                         @NonNull ResultCallback<Void> cb) {
        synchronized (LOCK) {
            activateFallback(sessionKey,
                    complaint.getStudentId() != null ? complaint.getStudentId() : sessionKey,
                    complaint.getStudentName() != null ? complaint.getStudentName() : "Sinh viên KTX",
                    complaint.getRoomId(), null, null);
            Complaint copy = copyComplaint(complaint);
            copy.setComplaintId("local_complaint_" + UUID.randomUUID().toString().substring(0, 8));
            copy.setStatus(Constants.COMPLAINT_STATUS_OPEN);
            copy.setComplaintDate(Timestamp.now());
            copy.setStaffMemberId(null);
            copy.setStaffName(null);
            LOCAL_COMPLAINTS.add(copy);
            notifyObserversLocked();
        }
        cb.onSuccess(null);
    }

    public static void updateLocalComplaint(@NonNull String complaintId,
                                            @Nullable String staffMemberId,
                                            @Nullable String staffName,
                                            @NonNull String newStatus,
                                            @Nullable String resolutionNote,
                                            @NonNull ResultCallback<Void> cb) {
        synchronized (LOCK) {
            for (Complaint item : LOCAL_COMPLAINTS) {
                if (!complaintId.equals(item.getComplaintId())) {
                    continue;
                }
                if (Constants.COMPLAINT_STATUS_CLOSED.equals(item.getStatus())) {
                    cb.onError(Constants.ERR_ALREADY_CLOSED);
                    return;
                }
                item.setStatus(newStatus);
                if (!isBlank(staffMemberId)) {
                    item.setStaffMemberId(staffMemberId.trim());
                    item.setStaffName(!isBlank(staffName) ? staffName.trim() : staffMemberId.trim());
                }
                if (resolutionNote != null) {
                    item.setResolutionNote(resolutionNote.trim());
                }
                notifyObserversLocked();
                cb.onSuccess(null);
                return;
            }
        }
        cb.onError(Constants.ERR_VALIDATION);
    }

    private static void ensureSessionLocked(@NonNull String sessionKey,
                                            @NonNull String studentId,
                                            @NonNull String studentName,
                                            @Nullable String roomId,
                                            @Nullable String staffId,
                                            @Nullable String staffName) {
        if (!sessionKey.equals(activeSessionKey)) {
            activeSessionKey = sessionKey;
            fallbackActive = false;
            fallbackNoticePending = false;
            LOCAL_COMPLAINTS.clear();
        }
        if (LOCAL_COMPLAINTS.isEmpty()) {
            LOCAL_COMPLAINTS.addAll(buildSampleComplaints(
                    studentId, studentName, roomId, staffId, staffName, System.currentTimeMillis()));
        }
    }

    private static void notifyObserversLocked() {
        List<LocalComplaintSub> subs = new ArrayList<>(COMPLAINT_SUBS);
        for (LocalComplaintSub sub : subs) {
            sub.cb.onSuccess(filterComplaints(
                    LOCAL_COMPLAINTS, sub.studentIds, sub.staffIds, sub.status));
        }
    }

    @NonNull
    private static Complaint copyComplaint(@NonNull Complaint src) {
        Complaint copy = new Complaint();
        copy.setComplaintId(src.getComplaintId());
        copy.setStudentId(src.getStudentId());
        copy.setStudentName(src.getStudentName());
        copy.setRoomId(src.getRoomId());
        copy.setType(src.getType());
        copy.setDescription(src.getDescription());
        copy.setComplaintDate(src.getComplaintDate());
        copy.setStatus(src.getStatus());
        copy.setStaffMemberId(src.getStaffMemberId());
        copy.setStaffName(src.getStaffName());
        copy.setResolutionNote(src.getResolutionNote());
        copy.setEvidenceImageUrl(src.getEvidenceImageUrl());
        return copy;
    }

    @NonNull
    private static String sanitizeId(@NonNull String raw) {
        return raw.replaceAll("[^A-Za-z0-9_-]", "_");
    }

    private static boolean isBlank(@Nullable String val) {
        return val == null || val.trim().isEmpty();
    }

    private static final class LocalComplaintSub {
        final @Nullable Set<String> studentIds;
        final @Nullable Set<String> staffIds;
        final @Nullable String status;
        final ResultCallback<List<Complaint>> cb;

        LocalComplaintSub(@Nullable Set<String> studentIds,
                          @Nullable Set<String> staffIds,
                          @Nullable String status,
                          ResultCallback<List<Complaint>> cb) {
            this.studentIds = studentIds != null ? Collections.unmodifiableSet(new HashSet<>(studentIds)) : null;
            this.staffIds = staffIds != null ? Collections.unmodifiableSet(new HashSet<>(staffIds)) : null;
            this.status = status;
            this.cb = cb;
        }
    }
}

