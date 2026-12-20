package com.app.dormitory.feature.residence.data;

import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.app.dormitory.core.AcademicCohortUtils;
import com.app.dormitory.core.Constants;
import com.app.dormitory.core.FirebaseProvider;
import com.app.dormitory.core.FormatUtils;
import com.app.dormitory.core.ResultCallback;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.model.Fee;
import com.app.dormitory.model.FeeLineItem;
import com.app.dormitory.model.Room;
import com.app.dormitory.model.Student;
import com.app.dormitory.model.StudentDetail;
import com.app.dormitory.model.Vehicle;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class ResidenceRepository {

    private static final String TAG = "ResidenceRepository";
    private static final String PLATE_CLAIMS = "residence_vehicle_plates";
    private static final String STUDENT_ID_REGEX = "^[A-Z0-9-]+$";
    private static final String DATE_REGEX = "^\\d{4}-\\d{2}-\\d{2}$";
    private static final Set<String> ALLOWED_STUDENT_SELF_FIELDS =
            new HashSet<>(Arrays.asList("contact", "address"));
    private static final Set<String> VALID_ROOM_TYPES = new HashSet<>(Arrays.asList(
            Constants.ROOM_TYPE_6_STUDENTS,
            Constants.ROOM_TYPE_8_STUDENTS,
            Constants.ROOM_TYPE_SERVICE_4,
            Constants.ROOM_TYPE_GUEST
    ));

    private final FirebaseFirestore firestore;

    public ResidenceRepository() {
        this.firestore = FirebaseProvider.getInstance().getFirestore();
    }

    // RES-01: Theo doi danh sach sinh vien realtime + loc roomId & keyword
    public ListenerRegistration observeStudents(@Nullable String roomId,
                                                @Nullable String keyword,
                                                @NonNull ResultCallback<List<Student>> cb) {
        String role = SessionManager.getInstance().getRole();
        if (Constants.ROLE_STUDENT.equals(role)) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return () -> {
            };
        }

        Query query = firestore.collection(Constants.COLLECTION_STUDENTS).orderBy("name");
        if (!TextUtils.isEmpty(roomId)) {
            query = query.whereEqualTo("roomId", roomId.trim());
        }

        String normalizedKeyword = keyword != null ? keyword.trim().toLowerCase(Locale.ROOT) : "";

        return query.addSnapshotListener((snap, e) -> {
            if (e != null) {
                Log.e(TAG, "observeStudents failed", e);
                cb.onError(mapFirestoreError(e));
                return;
            }
            List<Student> result = new ArrayList<>();
            if (snap != null) {
                for (DocumentSnapshot doc : snap.getDocuments()) {
                    Student student = parseStudent(doc);
                    if (student == null) {
                        continue;
                    }
                    if (!normalizedKeyword.isEmpty()) {
                        String name = student.getName() != null ? student.getName().toLowerCase(Locale.ROOT) : "";
                        String id = student.getStudentId() != null ? student.getStudentId().toLowerCase(Locale.ROOT) : "";
                        if (!name.contains(normalizedKeyword) && !id.contains(normalizedKeyword)) {
                            continue;
                        }
                    }
                    result.add(student);
                }
            }
            cb.onSuccess(result);
        });
    }

    // Theo doi roomId cua sinh vien hien tai theo thoi gian thuc de chuyen sang Dashboard ngay khi vao phong
    public ListenerRegistration observeCurrentStudentRoomId(@NonNull String uid,
                                                            @NonNull ResultCallback<String> cb) {
        if (TextUtils.isEmpty(uid)) {
            cb.onSuccess(null);
            return () -> {
            };
        }
        return firestore.collection(Constants.COLLECTION_STUDENTS)
                .document(uid.trim())
                .addSnapshotListener((snap, e) -> {
                    if (e != null) {
                        Log.w(TAG, "observeCurrentStudentRoomId failed", e);
                        cb.onError(mapFirestoreError(e));
                        return;
                    }
                    if (snap != null && snap.exists()) {
                        String roomId = snap.getString("roomId");
                        cb.onSuccess(!TextUtils.isEmpty(roomId) ? roomId.trim() : null);
                        return;
                    }
                    String profileId = SessionManager.getInstance().getProfileId();
                    if (!TextUtils.isEmpty(profileId) && !profileId.trim().equals(uid.trim())) {
                        firestore.collection(Constants.COLLECTION_STUDENTS)
                                .document(profileId.trim())
                                .get()
                                .addOnSuccessListener(altDoc -> {
                                    String roomId = altDoc != null && altDoc.exists()
                                            ? altDoc.getString("roomId") : null;
                                    cb.onSuccess(!TextUtils.isEmpty(roomId) ? roomId.trim() : null);
                                })
                                .addOnFailureListener(err -> cb.onSuccess(null));
                    } else {
                        cb.onSuccess(null);
                    }
                });
    }

    // Theo doi danh sach ban cung phong theo roomId (cho phep ca sinh vien noi tru xem phong minh)
    public ListenerRegistration observeRoommates(@NonNull String roomId,
                                                 @NonNull ResultCallback<List<Student>> cb) {
        if (TextUtils.isEmpty(roomId)) {
            cb.onSuccess(Collections.emptyList());
            return () -> {
            };
        }
        return firestore.collection(Constants.COLLECTION_STUDENTS)
                .whereEqualTo("roomId", roomId.trim())
                .addSnapshotListener((snap, e) -> {
                    if (e != null) {
                        Log.e(TAG, "observeRoommates failed", e);
                        cb.onError(mapFirestoreError(e));
                        return;
                    }
                    List<Student> result = new ArrayList<>();
                    if (snap != null) {
                        for (DocumentSnapshot doc : snap.getDocuments()) {
                            Student student = parseStudent(doc);
                            if (student != null) {
                                result.add(student);
                            }
                        }
                    }
                    result.sort((a, b) -> {
                        String nameA = a.getName() != null ? a.getName() : "";
                        String nameB = b.getName() != null ? b.getName() : "";
                        return nameA.compareToIgnoreCase(nameB);
                    });
                    cb.onSuccess(result);
                });
    }

    // RES-02: Tao ho so sinh vien moi (chi ADMIN)
    public void createStudent(@NonNull Student student, @NonNull ResultCallback<Void> cb) {
        if (!Constants.ROLE_ADMIN.equals(SessionManager.getInstance().getRole())) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }

        String studentId = student.getStudentId() != null
                ? student.getStudentId().trim().toUpperCase(Locale.ROOT) : "";
        if (studentId.isEmpty() || !studentId.matches(STUDENT_ID_REGEX)
                || TextUtils.isEmpty(trimOrEmpty(student.getName()))
                || TextUtils.isEmpty(trimOrEmpty(student.getGender()))
                || TextUtils.isEmpty(trimOrEmpty(student.getProgram()))
                || TextUtils.isEmpty(trimOrEmpty(student.getContact()))
                || TextUtils.isEmpty(trimOrEmpty(student.getAddress()))) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        // Thong nhat nam nhap hoc, nam ket thuc khoa va nam hoc so (1..6)
        int entryYear = student.getEntryYear();
        int graduationYear = student.getGraduationYear();
        int studyYear = student.getYear();

        if (entryYear > 0 || graduationYear > 0) {
            if (!AcademicCohortUtils.isValidCohort(entryYear, graduationYear)) {
                cb.onError(Constants.ERR_VALIDATION);
                return;
            }
            AcademicCohortUtils.CohortInfo info =
                    AcademicCohortUtils.fromEntryAndGraduation(entryYear, graduationYear);
            student.setEntryYear(info.entryYear);
            student.setGraduationYear(info.graduationYear);
            student.setAcademicYear(info.academicYear);
            if (studyYear < 1 || studyYear > 6) {
                studyYear = info.studyYear;
            }
        } else {
            if (studyYear < 1 || studyYear > 6) {
                cb.onError(Constants.ERR_VALIDATION);
                return;
            }
            AcademicCohortUtils.CohortInfo info = AcademicCohortUtils.fromStudyYear(studyYear);
            student.setEntryYear(info.entryYear);
            student.setGraduationYear(info.graduationYear);
            student.setAcademicYear(info.academicYear);
        }

        if (studyYear < 1 || studyYear > 6) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        student.setStudentId(studentId);
        student.setName(student.getName().trim());
        student.setGender(student.getGender().trim());
        student.setProgram(student.getProgram().trim());
        student.setContact(student.getContact().trim());
        student.setAddress(student.getAddress().trim());
        student.setYear(studyYear);
        student.setRoomId(null);

        DocumentReference docRef = firestore.collection(Constants.COLLECTION_STUDENTS).document(studentId);
        firestore.collection(Constants.COLLECTION_STUDENTS)
                .whereEqualTo("studentId", studentId).limit(1).get()
                .addOnSuccessListener(existing -> {
                    if (existing.isEmpty()) {
                        createIfAbsent(docRef, student, Constants.ERR_DUPLICATE_STUDENT_ID, cb);
                    } else {
                        cb.onError(Constants.ERR_DUPLICATE_STUDENT_ID);
                    }
                })
                .addOnFailureListener(error -> cb.onError(mapFirestoreError(error)));
    }

    // RES-03: Doc chi tiet sinh vien + ghep song song Room & Vehicle
    public void getStudentDetail(@NonNull String studentId, @NonNull ResultCallback<StudentDetail> cb) {
        if (TextUtils.isEmpty(studentId)) {
            cb.onError(Constants.ERR_STUDENT_NOT_FOUND);
            return;
        }

        resolveStudentDocument(studentId.trim(), new ResultCallback<DocumentSnapshot>() {
            @Override
            public void onSuccess(DocumentSnapshot doc) {
                Student student = parseStudent(doc);
                if (student == null) {
                    cb.onError(Constants.ERR_STUDENT_NOT_FOUND);
                    return;
                }
                if (!canAccessStudent(student)) {
                    cb.onError(Constants.ERR_PERMISSION_DENIED);
                    return;
                }

                String docId = doc.getId();
                String altVehicleId = !TextUtils.isEmpty(student.getStudentId())
                        ? student.getStudentId() : docId;

                Task<DocumentSnapshot> tVehPrimary = firestore
                        .collection(Constants.COLLECTION_VEHICLES)
                        .document(docId)
                        .get();
                Task<QuerySnapshot> tVehByStudent = firestore
                        .collection(Constants.COLLECTION_VEHICLES)
                        .whereEqualTo("studentId", docId)
                        .limit(1)
                        .get();
                Task<DocumentSnapshot> tRoom = !TextUtils.isEmpty(student.getRoomId())
                        ? firestore.collection(Constants.COLLECTION_ROOMS).document(student.getRoomId()).get()
                        : Tasks.forResult(null);

                Tasks.whenAllSuccess(tVehPrimary, tVehByStudent, tRoom)
                        .addOnSuccessListener(results -> {
                            Vehicle vehicle = parseVehicle((DocumentSnapshot) results.get(0));
                            if (vehicle == null) {
                                QuerySnapshot vehSnap = (QuerySnapshot) results.get(1);
                                if (vehSnap != null && !vehSnap.isEmpty()) {
                                    vehicle = parseVehicle(vehSnap.getDocuments().get(0));
                                }
                            }
                            Room room = parseRoom((DocumentSnapshot) results.get(2));
                            cb.onSuccess(new StudentDetail(student, room, vehicle));
                        })
                        .addOnFailureListener(ex -> {
                            Log.e(TAG, "getStudentDetail whenAll failed", ex);
                            cb.onError(mapFirestoreError(ex));
                        });
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                cb.onError(errorMessage);
            }
        });
    }

    // RES-04: Cap nhat thong tin sinh vien (Student chi sua contact/address)
    public void updateStudent(@NonNull String studentId,
                              @NonNull Map<String, Object> fields,
                              @NonNull ResultCallback<Void> cb) {
        if (TextUtils.isEmpty(studentId)) {
            cb.onError(Constants.ERR_NOT_FOUND);
            return;
        }
        if (fields.isEmpty()) {
            cb.onError(Constants.ERR_EMPTY_UPDATE);
            return;
        }
        if (fields.containsKey("studentId") || fields.containsKey("roomId")) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }

        String role = SessionManager.getInstance().getRole();
        boolean isAdmin = Constants.ROLE_ADMIN.equals(role);
        boolean isStudent = Constants.ROLE_STUDENT.equals(role);
        if (!isAdmin && !isStudent) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }
        if (isStudent) {
            for (String key : fields.keySet()) {
                if (!ALLOWED_STUDENT_SELF_FIELDS.contains(key)) {
                    cb.onError(Constants.ERR_PERMISSION_DENIED);
                    return;
                }
            }
        }

        Map<String, Object> safeFields = new HashMap<>(fields);
        if (safeFields.containsKey("entryYear") && safeFields.containsKey("graduationYear")) {
            int entry = toInt(safeFields.get("entryYear"), 0);
            int grad = toInt(safeFields.get("graduationYear"), 0);
            if (!AcademicCohortUtils.isValidCohort(entry, grad)) {
                cb.onError(Constants.ERR_VALIDATION);
                return;
            }
            AcademicCohortUtils.CohortInfo info =
                    AcademicCohortUtils.fromEntryAndGraduation(entry, grad);
            safeFields.put("academicYear", info.academicYear);
            if (!safeFields.containsKey("year")) {
                safeFields.put("year", info.studyYear);
            }
        }
        if (safeFields.containsKey("year")) {
            int studyYear = toInt(safeFields.get("year"), -1);
            if (studyYear < 1 || studyYear > 6) {
                cb.onError(Constants.ERR_VALIDATION);
                return;
            }
            safeFields.put("year", studyYear);
        }

        resolveStudentDocument(studentId.trim(), new ResultCallback<DocumentSnapshot>() {
            @Override
            public void onSuccess(DocumentSnapshot doc) {
                Student existing = parseStudent(doc);
                if (existing == null) {
                    cb.onError(Constants.ERR_NOT_FOUND);
                    return;
                }
                if (isStudent && !isOwnStudent(existing)) {
                    cb.onError(Constants.ERR_PERMISSION_DENIED);
                    return;
                }
                doc.getReference().update(safeFields)
                        .addOnSuccessListener(unused -> cb.onSuccess(null))
                        .addOnFailureListener(ex -> {
                            Log.e(TAG, "updateStudent failed", ex);
                            cb.onError(mapFirestoreError(ex));
                        });
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                cb.onError(Constants.ERR_STUDENT_NOT_FOUND.equals(errorMessage)
                        ? Constants.ERR_NOT_FOUND : errorMessage);
            }
        });
    }

    // RES-05: Theo doi danh sach phong KTX realtime
    public ListenerRegistration observeRooms(@Nullable String wing,
                                             @Nullable String type,
                                             boolean availableOnly,
                                             @NonNull ResultCallback<List<Room>> cb) {
        Query query = firestore.collection(Constants.COLLECTION_ROOMS).orderBy("roomId");
        if (!TextUtils.isEmpty(wing)) {
            query = query.whereEqualTo("wing", wing.trim());
        }
        if (!TextUtils.isEmpty(type)) {
            query = query.whereEqualTo("type", type.trim().toUpperCase(Locale.ROOT));
        }

        return query.addSnapshotListener((snap, e) -> {
            if (e != null) {
                Log.e(TAG, "observeRooms failed", e);
                cb.onError(mapFirestoreError(e));
                return;
            }
            List<Room> rooms = new ArrayList<>();
            if (snap != null) {
                for (DocumentSnapshot doc : snap.getDocuments()) {
                    Room room = parseRoom(doc);
                    if (room == null) {
                        continue;
                    }
                    if (availableOnly) {
                        boolean hasSlot = room.getCurrentCount() < room.getCapacity()
                                && !Constants.ROOM_STATUS_MAINTENANCE.equals(room.getOccupancyStatus());
                        if (!hasSlot) {
                            continue;
                        }
                    }
                    rooms.add(room);
                }
            }
            cb.onSuccess(rooms);
        });
    }

    // Theo doi danh sach thoi diem het han giu cho (20 phut) cua cac hoa don ROOM dang cho thanh toan
    public ListenerRegistration observePendingRoomBookingExpirations(
            @NonNull ResultCallback<Map<String, List<Long>>> cb) {
        return firestore.collection(Constants.COLLECTION_FEES)
                .whereEqualTo("feeType", Constants.FEE_TYPE_ROOM)
                .addSnapshotListener((snap, e) -> {
                    if (e != null) {
                        Log.w(TAG, "observePendingRoomBookingExpirations fallback empty", e);
                        cb.onSuccess(Collections.emptyMap());
                        return;
                    }
                    long now = System.currentTimeMillis();
                    Map<String, Map<String, Long>> byRoomAndStudent = new HashMap<>();
                    if (snap != null) {
                        for (DocumentSnapshot doc : snap.getDocuments()) {
                            String status = doc.getString("status");
                            if (!Constants.STATUS_UNPAID.equals(status)
                                    && !Constants.STATUS_PENDING_VERIFY.equals(status)) {
                                continue;
                            }
                            String roomId = doc.getString("roomId");
                            if (TextUtils.isEmpty(roomId)) {
                                continue;
                            }
                            long expiresAtMillis = Constants.STATUS_PENDING_VERIFY.equals(status)
                                    ? Long.MAX_VALUE
                                    : resolveRoomHoldExpirationMillis(doc);
                            if (expiresAtMillis <= now) {
                                continue;
                            }
                            String trimmedRoomId = roomId.trim();
                            String studentKey = doc.getString("studentId");
                            if (TextUtils.isEmpty(studentKey)) {
                                studentKey = doc.getId();
                            }
                            String trimmedStudent = studentKey.trim();
                            Map<String, Long> studentMap = byRoomAndStudent
                                    .computeIfAbsent(trimmedRoomId, k -> new HashMap<>());
                            Long existingExp = studentMap.get(trimmedStudent);
                            if (existingExp == null || expiresAtMillis > existingExp) {
                                studentMap.put(trimmedStudent, expiresAtMillis);
                            }
                        }
                    }
                    Map<String, List<Long>> result = new HashMap<>();
                    for (Map.Entry<String, Map<String, Long>> entry : byRoomAndStudent.entrySet()) {
                        result.put(entry.getKey(), new ArrayList<>(entry.getValue().values()));
                    }
                    cb.onSuccess(result);
                });
    }

    private long resolveRoomHoldExpirationMillis(@NonNull DocumentSnapshot doc) {
        Timestamp holdExpiresAt = doc.getTimestamp("holdExpiresAt");
        if (holdExpiresAt != null) {
            return holdExpiresAt.toDate().getTime();
        }
        // Hoa don ROOM UNPAID khong co holdExpiresAt (do Admin xep phong) khong het han sau 20 phut
        return Long.MAX_VALUE;
    }

    // RES-06: Tao phong KTX moi (chi ADMIN)
    public void createRoom(@NonNull Room room, @NonNull ResultCallback<Void> cb) {
        if (!Constants.ROLE_ADMIN.equals(SessionManager.getInstance().getRole())) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }

        String roomId = room.getRoomId() != null ? room.getRoomId().trim().toUpperCase(Locale.ROOT) : "";
        String wing = room.getWing() != null ? room.getWing().trim().toUpperCase(Locale.ROOT) : "";
        String type = room.getType() != null ? room.getType().trim().toUpperCase(Locale.ROOT) : "";

        if (!validDocumentId(roomId) || wing.isEmpty() || !VALID_ROOM_TYPES.contains(type)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }
        if (room.getCapacity() < 1 || room.getCapacity() > 8) {
            cb.onError(Constants.ERR_INVALID_CAPACITY);
            return;
        }

        room.setRoomId(roomId);
        room.setWing(wing);
        room.setType(type);
        room.setCurrentCount(0);
        room.setOccupancyStatus(Constants.ROOM_STATUS_VACANT);

        DocumentReference ref = firestore.collection(Constants.COLLECTION_ROOMS).document(roomId);
        createIfAbsent(ref, room, Constants.ERR_DUPLICATE_ROOM_ID, cb);
    }

    // RES-07: Xep phong cho SV chua co phong (tao hoa don 12 thang UNPAID, khong gioi han 20 phut;
    // SV chi vao phong sau khi thanh toan) hoac chuyen phong truc tiep bang Transaction neu SV da co phong.
    // Callback tra ve true neu da tao hoa don cho thanh toan, false neu chuyen phong truc tiep.
    public void allocateRoom(@NonNull String studentId,
                             @NonNull String newRoomId,
                             @NonNull ResultCallback<Boolean> cb) {
        String role = SessionManager.getInstance().getRole();
        boolean canAllocate = Constants.ROLE_ADMIN.equals(role)
                || Constants.ROLE_SUPERVISOR.equals(role)
                || Constants.ROLE_WARDEN.equals(role);
        if (!canAllocate) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }
        if (!validDocumentId(studentId.trim()) || !validDocumentId(newRoomId.trim())) {
            cb.onError(Constants.ERR_NOT_FOUND);
            return;
        }

        String targetRoomId = newRoomId.trim();
        resolveStudentDocument(studentId.trim(), new ResultCallback<DocumentSnapshot>() {
            @Override
            public void onSuccess(DocumentSnapshot resolvedStudent) {
                if (!resolvedStudent.exists()) {
                    cb.onError(Constants.ERR_NOT_FOUND);
                    return;
                }
                String existingRoomId = resolvedStudent.getString("roomId");
                if (TextUtils.isEmpty(existingRoomId)) {
                    createAdminRoomAssignmentInvoice(resolvedStudent, targetRoomId, cb);
                    return;
                }
                if (targetRoomId.equals(existingRoomId.trim())) {
                    cb.onError(Constants.ERR_SAME_ROOM);
                    return;
                }

                String studentDocId = resolvedStudent.getId();
                String canonicalStudentId = resolvedStudent.getString("studentId");
                final String finalStudentId = !TextUtils.isEmpty(canonicalStudentId)
                        ? canonicalStudentId : studentDocId;

                // Dem so slot dang giu cho / cho thanh toan o phong dich de chan chuyen vao khi het cho
                firestore.collection(Constants.COLLECTION_FEES)
                        .whereEqualTo("feeType", Constants.FEE_TYPE_ROOM)
                        .get()
                        .addOnSuccessListener(feeSnap -> {
                            long now = System.currentTimeMillis();
                            Set<String> activePendingHolders = new HashSet<>();
                            if (feeSnap != null) {
                                for (DocumentSnapshot existingFee : feeSnap.getDocuments()) {
                                    String status = existingFee.getString("status");
                                    String feeRoomId = existingFee.getString("roomId");
                                    String feeStudentId = existingFee.getString("studentId");
                                    boolean isOwnFee = finalStudentId.equals(feeStudentId)
                                            || studentDocId.equals(feeStudentId);
                                    if (!isOwnFee && targetRoomId.equals(feeRoomId)
                                            && (Constants.STATUS_UNPAID.equals(status)
                                            || Constants.STATUS_PENDING_VERIFY.equals(status))) {
                                        long exp = Constants.STATUS_PENDING_VERIFY.equals(status)
                                                ? Long.MAX_VALUE
                                                : resolveRoomHoldExpirationMillis(existingFee);
                                        if (exp > now) {
                                            activePendingHolders.add(
                                                    !TextUtils.isEmpty(feeStudentId)
                                                            ? feeStudentId : existingFee.getId());
                                        }
                                    }
                                }
                            }
                            final int activePendingCount = activePendingHolders.size();

                            DocumentReference studentRef = resolvedStudent.getReference();
                            DocumentReference newRoomRef = firestore
                                    .collection(Constants.COLLECTION_ROOMS)
                                    .document(targetRoomId);

                            firestore.runTransaction(tx -> {
                                DocumentSnapshot studentSnap = tx.get(studentRef);
                                DocumentSnapshot newRoomSnap = tx.get(newRoomRef);

                                if (!studentSnap.exists() || !newRoomSnap.exists()) {
                                    throw rejected(Constants.ERR_NOT_FOUND);
                                }

                                String oldRoomId = studentSnap.getString("roomId");
                                if (targetRoomId.equals(oldRoomId)) {
                                    throw rejected(Constants.ERR_SAME_ROOM);
                                }

                                Room newRoom = parseRoom(newRoomSnap);
                                if (newRoom == null
                                        || Constants.ROOM_TYPE_GUEST.equals(newRoom.getType())
                                        || Constants.ROOM_STATUS_MAINTENANCE.equals(newRoom.getOccupancyStatus())
                                        || newRoom.getCurrentCount() + activePendingCount >= newRoom.getCapacity()) {
                                    throw rejected(Constants.ERR_ROOM_FULL);
                                }

                                // Doc phong cu truoc moi thao tac ghi trong transaction
                                DocumentReference oldRoomRef = null;
                                Room oldRoom = null;
                                if (!TextUtils.isEmpty(oldRoomId)) {
                                    oldRoomRef = firestore.collection(Constants.COLLECTION_ROOMS).document(oldRoomId);
                                    DocumentSnapshot oldRoomSnap = tx.get(oldRoomRef);
                                    oldRoom = parseRoom(oldRoomSnap);
                                    if (oldRoom == null) {
                                        throw rejected(Constants.ERR_NOT_FOUND);
                                    }
                                }

                                if (oldRoomRef != null && oldRoom != null) {
                                    int oldCount = Math.max(0, oldRoom.getCurrentCount() - 1);
                                    String oldStatus = Constants.ROOM_STATUS_MAINTENANCE.equals(oldRoom.getOccupancyStatus())
                                            ? Constants.ROOM_STATUS_MAINTENANCE
                                            : occupancyStatus(oldCount, oldRoom.getCapacity());
                                    tx.update(oldRoomRef,
                                            "currentCount", oldCount,
                                            "occupancyStatus", oldStatus);
                                }

                                int newCount = newRoom.getCurrentCount() + 1;
                                String newStatus = occupancyStatus(newCount, newRoom.getCapacity());
                                tx.update(newRoomRef,
                                        "currentCount", newCount,
                                        "occupancyStatus", newStatus);
                                tx.update(studentRef, "roomId", targetRoomId);
                                return null;
                            }).addOnSuccessListener(unused -> cb.onSuccess(false))
                                    .addOnFailureListener(ex -> {
                                        Log.e(TAG, "allocateRoom transaction failed", ex);
                                        cb.onError(extractTransactionError(ex));
                                    });
                        })
                        .addOnFailureListener(ex -> {
                            Log.e(TAG, "allocateRoom pending check failed", ex);
                            cb.onError(mapFirestoreError(ex));
                        });
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                cb.onError(Constants.ERR_STUDENT_NOT_FOUND.equals(errorMessage)
                        ? Constants.ERR_NOT_FOUND : errorMessage);
            }
        });
    }

    private void createAdminRoomAssignmentInvoice(@NonNull DocumentSnapshot studentSnap,
                                                  @NonNull String targetRoomId,
                                                  @NonNull ResultCallback<Boolean> cb) {
        String studentDocId = studentSnap.getId();
        String canonicalStudentId = studentSnap.getString("studentId");
        if (TextUtils.isEmpty(canonicalStudentId)) {
            canonicalStudentId = studentDocId;
        }
        String resolvedName = studentSnap.getString("name");
        final String finalStudentId = canonicalStudentId;
        final String finalStudentName = resolvedName != null ? resolvedName : "";

        firestore.collection(Constants.COLLECTION_ROOMS)
                .document(targetRoomId)
                .get()
                .addOnSuccessListener(roomSnap -> {
                    if (!roomSnap.exists()) {
                        cb.onError(Constants.ERR_NOT_FOUND);
                        return;
                    }
                    Room targetRoom = parseRoom(roomSnap);
                    if (targetRoom == null
                            || Constants.ROOM_TYPE_GUEST.equals(targetRoom.getType())
                            || Constants.ROOM_STATUS_MAINTENANCE.equals(targetRoom.getOccupancyStatus())
                            || targetRoom.getCurrentCount() >= targetRoom.getCapacity()) {
                        cb.onError(Constants.ERR_ROOM_FULL);
                        return;
                    }

                    firestore.collection(Constants.COLLECTION_FEES)
                            .whereEqualTo("feeType", Constants.FEE_TYPE_ROOM)
                            .get()
                            .addOnSuccessListener(feeSnap -> {
                                long now = System.currentTimeMillis();
                                DocumentSnapshot ownUnpaidFee = null;
                                Set<String> otherActiveHolders = new HashSet<>();

                                if (feeSnap != null) {
                                    for (DocumentSnapshot existingFee : feeSnap.getDocuments()) {
                                        String status = existingFee.getString("status");
                                        String feeStudentId = existingFee.getString("studentId");
                                        String feeRoomId = existingFee.getString("roomId");

                                        boolean isOwnFee = finalStudentId.equals(feeStudentId)
                                                || studentDocId.equals(feeStudentId);
                                        if (isOwnFee && Constants.STATUS_UNPAID.equals(status)) {
                                            if (ownUnpaidFee == null) {
                                                ownUnpaidFee = existingFee;
                                            }
                                            continue;
                                        }
                                        if (!isOwnFee && targetRoomId.equals(feeRoomId)
                                                && (Constants.STATUS_UNPAID.equals(status)
                                                || Constants.STATUS_PENDING_VERIFY.equals(status))) {
                                            long exp = Constants.STATUS_PENDING_VERIFY.equals(status)
                                                    ? Long.MAX_VALUE
                                                    : resolveRoomHoldExpirationMillis(existingFee);
                                            if (exp > now) {
                                                otherActiveHolders.add(
                                                        !TextUtils.isEmpty(feeStudentId)
                                                                ? feeStudentId : existingFee.getId());
                                            }
                                        }
                                    }
                                }

                                if (targetRoom.getCurrentCount() + otherActiveHolders.size()
                                        >= targetRoom.getCapacity()) {
                                    cb.onError(Constants.ERR_ROOM_FULL);
                                    return;
                                }

                                DocumentReference feeRef = ownUnpaidFee != null
                                        ? ownUnpaidFee.getReference()
                                        : firestore.collection(Constants.COLLECTION_FEES).document();

                                Fee roomFee = buildAnnualRoomFee(
                                        feeRef.getId(), finalStudentId, finalStudentName, targetRoom, false);
                                feeRef.set(roomFee)
                                        .addOnSuccessListener(unused -> cb.onSuccess(true))
                                        .addOnFailureListener(ex -> {
                                            Log.e(TAG, "allocateRoom invoice write failed", ex);
                                            cb.onError(mapFirestoreError(ex));
                                        });
                            })
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "allocateRoom fee query failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "allocateRoom room read failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    public static final int ROOM_BILLING_MONTHS = 12;
    private static final double RATE_ROOM_8_MONTHLY = 240_000.0;
    private static final double RATE_ROOM_6_MONTHLY = 320_000.0;
    private static final double RATE_SERVICE_4_MONTHLY = 650_000.0;
    private static final double RATE_DEFAULT_MONTHLY = 350_000.0;
    private static final DateTimeFormatter VN_DATE_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT);

    public static double getMonthlyRoomRate(@Nullable String roomType) {
        if (Constants.ROOM_TYPE_8_STUDENTS.equals(roomType)) {
            return RATE_ROOM_8_MONTHLY;
        }
        if (Constants.ROOM_TYPE_6_STUDENTS.equals(roomType)) {
            return RATE_ROOM_6_MONTHLY;
        }
        if (Constants.ROOM_TYPE_SERVICE_4.equals(roomType)) {
            return RATE_SERVICE_4_MONTHLY;
        }
        return RATE_DEFAULT_MONTHLY;
    }

    public static double getAnnualRoomFee(@Nullable String roomType) {
        return getMonthlyRoomRate(roomType) * ROOM_BILLING_MONTHS;
    }

    // RES-07b: Tao (hoac cap nhat) hoa don tien phong 12 thang UNPAID; sinh vien chi duoc xep vao phong sau khi thanh toan xong
    public void bookRoomForCurrentStudent(@NonNull String roomId, @NonNull ResultCallback<String> cb) {
        SessionManager session = SessionManager.getInstance();
        if (!session.hasSession()) {
            cb.onError(Constants.ERR_UNAUTHENTICATED);
            return;
        }
        if (!Constants.ROLE_STUDENT.equals(session.getRole())) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }
        String uid = session.getUid();
        String targetRoomId = roomId.trim();
        if (TextUtils.isEmpty(uid) || !validDocumentId(targetRoomId)) {
            cb.onError(Constants.ERR_NOT_FOUND);
            return;
        }

        resolveStudentDocument(uid, new ResultCallback<DocumentSnapshot>() {
            @Override
            public void onSuccess(DocumentSnapshot studentSnap) {
                if (!studentSnap.exists()) {
                    cb.onError(Constants.ERR_NOT_FOUND);
                    return;
                }
                String existingRoomId = studentSnap.getString("roomId");
                if (!TextUtils.isEmpty(existingRoomId)) {
                    cb.onError(Constants.ERR_ALREADY_HAS_ROOM);
                    return;
                }

                String canonicalStudentId = studentSnap.getString("studentId");
                if (TextUtils.isEmpty(canonicalStudentId)) {
                    canonicalStudentId = !TextUtils.isEmpty(session.getProfileId())
                            ? session.getProfileId() : studentSnap.getId();
                }
                String resolvedName = studentSnap.getString("name");
                if (TextUtils.isEmpty(resolvedName)) {
                    resolvedName = session.getName() != null ? session.getName() : "";
                }
                final String finalStudentId = canonicalStudentId;
                final String finalStudentName = resolvedName;

                firestore.collection(Constants.COLLECTION_ROOMS)
                        .document(targetRoomId)
                        .get()
                        .addOnSuccessListener(roomSnap -> {
                            if (!roomSnap.exists()) {
                                cb.onError(Constants.ERR_NOT_FOUND);
                                return;
                            }
                            Room targetRoom = parseRoom(roomSnap);
                            if (targetRoom == null
                                    || Constants.ROOM_TYPE_GUEST.equals(targetRoom.getType())
                                    || Constants.ROOM_STATUS_MAINTENANCE.equals(targetRoom.getOccupancyStatus())
                                    || targetRoom.getCurrentCount() >= targetRoom.getCapacity()) {
                                cb.onError(Constants.ERR_ROOM_FULL);
                                return;
                            }

                            // Kiem tra ca cho giu tam (trong 20 phut) cua nguoi khac va tai su dung hoa don UNPAID cua chinh SV
                            firestore.collection(Constants.COLLECTION_FEES)
                                    .whereEqualTo("feeType", Constants.FEE_TYPE_ROOM)
                                    .get()
                                    .addOnSuccessListener(feeSnap -> {
                                        long now = System.currentTimeMillis();
                                        DocumentSnapshot ownUnpaidFee = null;
                                        Set<String> otherActiveHolders = new HashSet<>();

                                        if (feeSnap != null) {
                                            for (DocumentSnapshot existingFee : feeSnap.getDocuments()) {
                                                String status = existingFee.getString("status");
                                                String feeStudentId = existingFee.getString("studentId");
                                                String feeRoomId = existingFee.getString("roomId");

                                                boolean isOwnFee = finalStudentId.equals(feeStudentId)
                                                        || uid.equals(feeStudentId);
                                                if (isOwnFee && Constants.STATUS_UNPAID.equals(status)) {
                                                    if (ownUnpaidFee == null) {
                                                        ownUnpaidFee = existingFee;
                                                    }
                                                    continue;
                                                }
                                                if (!isOwnFee && targetRoomId.equals(feeRoomId)
                                                        && (Constants.STATUS_UNPAID.equals(status)
                                                        || Constants.STATUS_PENDING_VERIFY.equals(status))) {
                                                    long exp = Constants.STATUS_PENDING_VERIFY.equals(status)
                                                            ? Long.MAX_VALUE
                                                            : resolveRoomHoldExpirationMillis(existingFee);
                                                    if (exp > now) {
                                                        otherActiveHolders.add(
                                                                !TextUtils.isEmpty(feeStudentId)
                                                                        ? feeStudentId : existingFee.getId());
                                                    }
                                                }
                                            }
                                        }

                                        if (targetRoom.getCurrentCount() + otherActiveHolders.size()
                                                >= targetRoom.getCapacity()) {
                                            cb.onError(Constants.ERR_ROOM_FULL);
                                            return;
                                        }

                                        // Neu SV da dang giu chinh phong nay va van con han -> mo lai hoa don cu, khong reset bo dem
                                        if (ownUnpaidFee != null
                                                && targetRoomId.equals(ownUnpaidFee.getString("roomId"))
                                                && resolveRoomHoldExpirationMillis(ownUnpaidFee) > now) {
                                            cb.onSuccess(ownUnpaidFee.getId());
                                            return;
                                        }

                                        // Khong cho ghi de hoa don tien phong do Admin xep (holdExpiresAt == null) sang phong khac
                                        if (ownUnpaidFee != null
                                                && ownUnpaidFee.getTimestamp("holdExpiresAt") == null) {
                                            cb.onError(Constants.ERR_PENDING_ROOM_INVOICE);
                                            return;
                                        }

                                        DocumentReference feeRef = ownUnpaidFee != null
                                                ? ownUnpaidFee.getReference()
                                                : firestore.collection(Constants.COLLECTION_FEES).document();

                                        final String feeId = feeRef.getId();
                                        Fee roomFee = buildAnnualRoomFee(
                                                feeId, finalStudentId, finalStudentName, targetRoom, true);
                                        feeRef.set(roomFee)
                                                .addOnSuccessListener(unused -> cb.onSuccess(feeId))
                                                .addOnFailureListener(ex -> {
                                                    Log.e(TAG, "bookRoomForCurrentStudent fee write failed", ex);
                                                    cb.onError(mapFirestoreError(ex));
                                                });
                                    })
                                    .addOnFailureListener(ex -> {
                                        Log.e(TAG, "bookRoomForCurrentStudent fee query failed", ex);
                                        cb.onError(mapFirestoreError(ex));
                                    });
                        })
                        .addOnFailureListener(ex -> {
                            Log.e(TAG, "bookRoomForCurrentStudent room read failed", ex);
                            cb.onError(mapFirestoreError(ex));
                        });
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                cb.onError(Constants.ERR_STUDENT_NOT_FOUND.equals(errorMessage)
                        ? Constants.ERR_NOT_FOUND : errorMessage);
            }
        });
    }

    @NonNull
    private Fee buildAnnualRoomFee(@NonNull String feeId,
                                   @NonNull String studentId,
                                   @NonNull String studentName,
                                   @NonNull Room room,
                                   boolean withHoldTimer) {
        LocalDate start = LocalDate.now();
        LocalDate end = start.plusMonths(ROOM_BILLING_MONTHS).minusDays(1);
        int billingDays = (int) ChronoUnit.DAYS.between(start, end) + 1;
        String billingPeriod = start.getYear() + " - " + (start.getYear() + 1);

        double monthlyRate = getMonthlyRoomRate(room.getType());
        double totalAmount = monthlyRate * ROOM_BILLING_MONTHS;
        String roomTypeLabel = Room.formatType(room.getType());
        long nowMillis = System.currentTimeMillis();

        Fee fee = new Fee();
        fee.setFeeId(feeId);
        fee.setIssuerUnit(Constants.DEFAULT_ISSUER_UNIT);
        fee.setTaxCode(Constants.DEFAULT_TAX_CODE);
        fee.setInvoiceSerial("KTX/26E");
        fee.setStudentId(studentId);
        fee.setStudentName(studentName);
        fee.setFeeType(Constants.FEE_TYPE_ROOM);
        fee.setTitle("Tiền phòng KTX 12 tháng");
        fee.setDescription("Tiền phòng nội trú 12 tháng (" + roomTypeLabel + " - " + room.getRoomId() + ")");
        fee.setBillingPeriod(billingPeriod);
        fee.setPeriodStartDate(start.format(VN_DATE_FMT));
        fee.setPeriodEndDate(end.format(VN_DATE_FMT));
        fee.setBillingDays(billingDays);
        fee.setBuilding(room.getWing());
        fee.setRoomId(room.getRoomId());
        fee.setAmount(totalAmount);
        fee.setRoomTotalAmount(totalAmount);
        fee.setAmountInWords(FormatUtils.formatAmountInWords(totalAmount));
        fee.setCreatedAt(new Timestamp(new Date(nowMillis)));
        if (withHoldTimer) {
            Timestamp holdExpiry = new Timestamp(new Date(nowMillis + Constants.ROOM_HOLD_DURATION_MILLIS));
            fee.setHoldExpiresAt(holdExpiry);
            fee.setDueDate(holdExpiry);
        } else {
            fee.setHoldExpiresAt(null);
            fee.setDueDate(null);
        }
        fee.setStatus(Constants.STATUS_UNPAID);
        fee.setAdminId(null);
        fee.setItems(Collections.singletonList(new FeeLineItem(
                "Tiền phòng " + roomTypeLabel + " (" + room.getRoomId() + ")",
                ROOM_BILLING_MONTHS + " tháng × " + FormatUtils.formatCurrency(monthlyRate),
                totalAmount
        )));
        return fee;
    }

    // RES-08: Dang ky / Cap nhat phuong tien 1:1 cho sinh vien
    public void upsertVehicle(@NonNull String studentId,
                              @NonNull Vehicle vehicle,
                              @NonNull ResultCallback<Void> cb) {
        if (TextUtils.isEmpty(studentId)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }
        String license = trimOrEmpty(vehicle.getLicense());
        String enteredPlate = trimOrEmpty(vehicle.getRegistrationNo()).toUpperCase(Locale.ROOT);
        String plate = normalizePlate(enteredPlate);
        String insurance = trimOrEmpty(vehicle.getInsurance());
        String puc = trimOrEmpty(vehicle.getPuc());
        String regDate = trimOrEmpty(vehicle.getRegistrationDate());

        if (license.isEmpty() || plate.isEmpty() || !enteredPlate.matches("[A-Z0-9 .-]+")
                || insurance.isEmpty() || puc.isEmpty() || !isValidRegistrationDate(regDate)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        String role = SessionManager.getInstance().getRole();
        boolean isManager = Constants.ROLE_ADMIN.equals(role) || Constants.ROLE_WARDEN.equals(role);
        boolean isStudent = Constants.ROLE_STUDENT.equals(role);
        if (!isManager && !isStudent) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }

        resolveStudentDocument(studentId.trim(), new ResultCallback<DocumentSnapshot>() {
            @Override
            public void onSuccess(DocumentSnapshot studentDoc) {
                Student student = parseStudent(studentDoc);
                if (student == null) {
                    cb.onError(Constants.ERR_STUDENT_NOT_FOUND);
                    return;
                }
                if (isStudent && !isOwnStudent(student)) {
                    cb.onError(Constants.ERR_PERMISSION_DENIED);
                    return;
                }

                String docKey = studentDoc.getId();
                vehicle.setStudentId(docKey);
                vehicle.setVehicleId("VEH-" + docKey);
                vehicle.setStudentName(student.getName());
                vehicle.setLicense(license);
                vehicle.setRegistrationNo(plate);
                vehicle.setInsurance(insurance);
                vehicle.setPuc(puc);
                vehicle.setRegistrationDate(regDate);
                saveVehicleAndPlate(docKey, vehicle, cb);
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                cb.onError(errorMessage);
            }
        });
    }

    // Theo doi danh sach phuong tien realtime (studentIds == null -> tat ca xe cho Admin duyet)
    public ListenerRegistration observeVehicles(@Nullable List<String> studentIds,
                                                @Nullable String statusFilter,
                                                @NonNull ResultCallback<List<Vehicle>> cb) {
        List<String> distinctIds = new ArrayList<>();
        if (studentIds != null) {
            for (String id : studentIds) {
                if (!TextUtils.isEmpty(id) && !distinctIds.contains(id.trim())) {
                    distinctIds.add(id.trim());
                }
            }
        }

        Query query;
        if (distinctIds.size() == 1) {
            query = firestore.collection(Constants.COLLECTION_VEHICLES)
                    .whereEqualTo("studentId", distinctIds.get(0));
        } else if (distinctIds.size() > 1) {
            query = firestore.collection(Constants.COLLECTION_VEHICLES)
                    .whereIn("studentId", distinctIds);
        } else {
            query = firestore.collection(Constants.COLLECTION_VEHICLES);
        }

        return query.addSnapshotListener((snap, error) -> {
            if (error != null) {
                Log.e(TAG, "observeVehicles failed", error);
                cb.onError(mapFirestoreError(error));
                return;
            }
            List<Vehicle> list = new ArrayList<>();
            if (snap != null) {
                for (DocumentSnapshot doc : snap.getDocuments()) {
                    Vehicle v = parseVehicle(doc);
                    if (v == null) {
                        continue;
                    }
                    if (!TextUtils.isEmpty(statusFilter) && !statusFilter.equals(v.getStatus())) {
                        continue;
                    }
                    list.add(v);
                }
            }
            list.sort((a, b) -> {
                int pa = vehicleStatusRank(a.getStatus());
                int pb = vehicleStatusRank(b.getStatus());
                if (pa != pb) {
                    return Integer.compare(pa, pb);
                }
                String da = trimOrEmpty(a.getRegistrationDate());
                String db = trimOrEmpty(b.getRegistrationDate());
                return db.compareTo(da);
            });
            cb.onSuccess(list);
        });
    }

    // Them phuong tien moi vao danh sach (SV them -> PENDING cho Admin duyet; Admin them -> APPROVED)
    public void addVehicle(@NonNull String studentId,
                           @NonNull Vehicle vehicle,
                           @NonNull ResultCallback<Void> cb) {
        if (TextUtils.isEmpty(studentId)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }
        String license = trimOrEmpty(vehicle.getLicense());
        String enteredPlate = trimOrEmpty(vehicle.getRegistrationNo()).toUpperCase(Locale.ROOT);
        String plate = normalizePlate(enteredPlate);
        String insurance = trimOrEmpty(vehicle.getInsurance());
        String puc = trimOrEmpty(vehicle.getPuc());
        String regDate = trimOrEmpty(vehicle.getRegistrationDate());

        if (license.isEmpty() || plate.isEmpty() || !enteredPlate.matches("[A-Z0-9 .-]+")
                || insurance.isEmpty() || puc.isEmpty() || !isValidRegistrationDate(regDate)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        String role = SessionManager.getInstance().getRole();
        boolean isManager = Constants.ROLE_ADMIN.equals(role) || Constants.ROLE_WARDEN.equals(role);
        boolean isStudent = Constants.ROLE_STUDENT.equals(role);
        if (!isManager && !isStudent) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }

        resolveStudentDocument(studentId.trim(), new ResultCallback<DocumentSnapshot>() {
            @Override
            public void onSuccess(DocumentSnapshot studentDoc) {
                Student student = parseStudent(studentDoc);
                if (student == null) {
                    cb.onError(Constants.ERR_STUDENT_NOT_FOUND);
                    return;
                }
                if (isStudent && !isOwnStudent(student)) {
                    cb.onError(Constants.ERR_PERMISSION_DENIED);
                    return;
                }

                firestore.collection(Constants.COLLECTION_VEHICLES)
                        .whereEqualTo("registrationNo", plate)
                        .get()
                        .addOnSuccessListener(existing -> {
                            for (DocumentSnapshot d : existing.getDocuments()) {
                                String st = d.getString("status");
                                if (!Constants.STATUS_REJECTED.equals(st)) {
                                    cb.onError(Constants.ERR_DUPLICATE_PLATE);
                                    return;
                                }
                            }
                            DocumentReference ref = firestore.collection(Constants.COLLECTION_VEHICLES).document();
                            vehicle.setVehicleId(ref.getId());
                            vehicle.setStudentId(studentDoc.getId());
                            vehicle.setStudentName(student.getName());
                            vehicle.setLicense(license);
                            vehicle.setRegistrationNo(plate);
                            vehicle.setInsurance(insurance);
                            vehicle.setPuc(puc);
                            vehicle.setRegistrationDate(regDate);
                            vehicle.setStatus(isStudent ? Constants.STATUS_PENDING : Constants.STATUS_APPROVED);
                            vehicle.setReviewedBy(isStudent ? null : SessionManager.getInstance().getUid());
                            vehicle.setReviewNote(null);

                            ref.set(vehicle)
                                    .addOnSuccessListener(unused -> cb.onSuccess(null))
                                    .addOnFailureListener(err -> {
                                        Log.e(TAG, "addVehicle write failed", err);
                                        cb.onError(mapFirestoreError(err));
                                    });
                        })
                        .addOnFailureListener(err -> cb.onError(mapFirestoreError(err)));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                cb.onError(errorMessage);
            }
        });
    }

    // Admin / Warden duyet hoac tu choi dang ky phuong tien
    public void reviewVehicle(@NonNull String vehicleId,
                              @NonNull String decision,
                              @Nullable String note,
                              @NonNull ResultCallback<Void> cb) {
        String role = SessionManager.getInstance().getRole();
        if (!Constants.ROLE_ADMIN.equals(role) && !Constants.ROLE_WARDEN.equals(role)) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }
        if (TextUtils.isEmpty(vehicleId)
                || (!Constants.STATUS_APPROVED.equals(decision)
                && !Constants.STATUS_REJECTED.equals(decision))) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        SessionManager session = SessionManager.getInstance();
        String reviewer = !TextUtils.isEmpty(session.getName()) ? session.getName() : session.getUid();
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", decision);
        updates.put("reviewedBy", reviewer != null ? reviewer : "");
        updates.put("reviewNote", !TextUtils.isEmpty(note) ? note.trim() : null);

        firestore.collection(Constants.COLLECTION_VEHICLES)
                .document(vehicleId.trim())
                .update(updates)
                .addOnSuccessListener(unused -> cb.onSuccess(null))
                .addOnFailureListener(err -> {
                    Log.e(TAG, "reviewVehicle failed", err);
                    cb.onError(mapFirestoreError(err));
                });
    }

    // Xoa dang ky phuong tien (SV chi xoa xe PENDING/REJECTED cua minh, Admin xoa duoc tat ca)
    public void deleteVehicle(@NonNull String vehicleId, @NonNull ResultCallback<Void> cb) {
        if (TextUtils.isEmpty(vehicleId)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }
        DocumentReference ref = firestore.collection(Constants.COLLECTION_VEHICLES).document(vehicleId.trim());
        ref.get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        cb.onError(Constants.ERR_NOT_FOUND);
                        return;
                    }
                    String role = SessionManager.getInstance().getRole();
                    if (Constants.ROLE_STUDENT.equals(role)) {
                        String st = doc.getString("status");
                        if (Constants.STATUS_APPROVED.equals(st)) {
                            cb.onError(Constants.ERR_CANNOT_CANCEL_APPROVED);
                            return;
                        }
                    }
                    ref.delete()
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(err -> cb.onError(mapFirestoreError(err)));
                })
                .addOnFailureListener(err -> cb.onError(mapFirestoreError(err)));
    }

    private int vehicleStatusRank(@Nullable String status) {
        if (Constants.STATUS_PENDING.equals(status)) {
            return 0;
        }
        if (Constants.STATUS_APPROVED.equals(status)) {
            return 1;
        }
        return 2;
    }

    private void saveVehicleAndPlate(String studentId, Vehicle vehicle, ResultCallback<Void> cb) {
        DocumentReference vehicleRef = firestore.collection(Constants.COLLECTION_VEHICLES).document(studentId);
        DocumentReference claimRef = firestore.collection(PLATE_CLAIMS).document(vehicle.getRegistrationNo());
        firestore.<Void>runTransaction(tx -> {
            Vehicle previous = parseVehicle(tx.get(vehicleRef));
            DocumentSnapshot claim;
            try {
                claim = tx.get(claimRef);
            } catch (FirebaseFirestoreException error) {
                if (error.getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    throw rejected(Constants.ERR_DUPLICATE_PLATE);
                }
                throw error;
            }
            if (claim.exists() && !studentId.equals(claim.getString("studentId"))) {
                throw rejected(Constants.ERR_DUPLICATE_PLATE);
            }

            String oldPlate = previous == null ? "" : normalizePlate(previous.getRegistrationNo());
            if (!oldPlate.isEmpty() && !oldPlate.equals(vehicle.getRegistrationNo())) {
                DocumentReference oldRef = firestore.collection(PLATE_CLAIMS).document(oldPlate);
                DocumentSnapshot oldClaim = tx.get(oldRef);
                if (oldClaim.exists() && studentId.equals(oldClaim.getString("studentId"))) {
                    tx.delete(oldRef);
                }
            }
            if (!claim.exists()) {
                tx.set(claimRef, Collections.singletonMap("studentId", studentId));
            }
            tx.set(vehicleRef, vehicle, SetOptions.merge());
            return null;
        }).addOnSuccessListener(unused -> cb.onSuccess(null))
                .addOnFailureListener(error -> {
                    Log.e(TAG, "saveVehicleAndPlate failed", error);
                    cb.onError(extractTransactionError(error));
                });
    }

    private void createIfAbsent(DocumentReference ref, Object value, String duplicate,
                                ResultCallback<Void> cb) {
        firestore.<Void>runTransaction(tx -> {
            if (tx.get(ref).exists()) {
                throw rejected(duplicate);
            }
            tx.set(ref, value);
            return null;
        }).addOnSuccessListener(unused -> cb.onSuccess(null))
                .addOnFailureListener(error -> cb.onError(extractTransactionError(error)));
    }

    private static FirebaseFirestoreException rejected(String code) {
        return new FirebaseFirestoreException(code, FirebaseFirestoreException.Code.FAILED_PRECONDITION);
    }

    private static String normalizePlate(@Nullable String value) {
        return trimOrEmpty(value).toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    private static boolean isValidRegistrationDate(String value) {
        if (!value.matches(DATE_REGEX)) {
            return false;
        }
        try {
            return LocalDate.parse(value).getYear() > 0;
        } catch (DateTimeParseException error) {
            return false;
        }
    }

    private static String occupancyStatus(int count, int capacity) {
        if (count == 0) {
            return Constants.ROOM_STATUS_VACANT;
        }
        return count >= capacity ? Constants.ROOM_STATUS_FULL : Constants.ROOM_STATUS_PARTIAL;
    }

    private static boolean validDocumentId(String value) {
        return !value.isEmpty() && !value.contains("/") && !".".equals(value) && !"..".equals(value)
                && !value.matches("__.*__");
    }

    // Ho tro tra cuu sinh vien theo docId, studentId (MSSV) hoac uid
    private void resolveStudentDocument(@NonNull String identifier,
                                        @NonNull ResultCallback<DocumentSnapshot> cb) {
        if (!validDocumentId(identifier)) {
            cb.onError(Constants.ERR_STUDENT_NOT_FOUND);
            return;
        }
        SessionManager session = SessionManager.getInstance();
        String uid = session.getUid();
        if (Constants.ROLE_STUDENT.equals(session.getRole()) && !TextUtils.isEmpty(uid)) {
            if (!identifier.equals(uid) && !identifier.equals(session.getProfileId())) {
                cb.onError(Constants.ERR_PERMISSION_DENIED);
                return;
            }
            // This query is scoped to the signed-in owner even for older documents keyed by MSSV.
            findStudentByUid(uid, cb);
            return;
        }

        firestore.collection(Constants.COLLECTION_STUDENTS).document(identifier).get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        cb.onSuccess(doc);
                        return;
                    }
                    firestore.collection(Constants.COLLECTION_STUDENTS)
                            .whereEqualTo("studentId", identifier).limit(1).get()
                            .addOnSuccessListener(snap -> {
                                if (!snap.isEmpty()) {
                                    cb.onSuccess(snap.getDocuments().get(0));
                                } else {
                                    findStudentByUid(identifier, cb);
                                }
                            })
                            .addOnFailureListener(error -> cb.onError(mapFirestoreError(error)));
                })
                .addOnFailureListener(error -> cb.onError(mapFirestoreError(error)));
    }

    private void findStudentByUid(String uid, ResultCallback<DocumentSnapshot> cb) {
        firestore.collection(Constants.COLLECTION_STUDENTS).whereEqualTo("uid", uid).limit(1).get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.isEmpty()) {
                        cb.onError(Constants.ERR_STUDENT_NOT_FOUND);
                    } else {
                        cb.onSuccess(snapshot.getDocuments().get(0));
                    }
                })
                .addOnFailureListener(error -> cb.onError(mapFirestoreError(error)));
    }

    // Parse Student an toan voi ca du lieu year dang so (1..6) va du lieu cu dang chuoi ("2024 - 2028")
    @Nullable
    public static Student parseStudent(@Nullable DocumentSnapshot doc) {
        if (doc == null || !doc.exists()) {
            return null;
        }
        Student s = new Student();
        s.setDocId(doc.getId());
        String sid = doc.getString("studentId");
        s.setStudentId(!TextUtils.isEmpty(sid) ? sid : doc.getId());
        s.setUid(doc.getString("uid"));
        s.setName(doc.getString("name"));
        s.setGender(doc.getString("gender"));
        s.setProgram(doc.getString("program"));
        s.setContact(doc.getString("contact"));
        s.setAddress(doc.getString("address"));
        s.setRoomId(doc.getString("roomId"));
        s.setCccd(doc.getString("cccd"));
        s.setEmail(doc.getString("email"));
        s.setSchool(doc.getString("school"));
        s.setDob(doc.getString("dob"));
        s.setAvatarUrl(doc.getString("avatarUrl"));
        s.setCccdFrontUrl(doc.getString("cccdFrontUrl"));
        s.setCccdBackUrl(doc.getString("cccdBackUrl"));

        int entryYear = toInt(doc.get("entryYear"), 0);
        int gradYear = toInt(doc.get("graduationYear"), 0);
        String academicYear = doc.getString("academicYear");
        Object rawYear = doc.get("year");
        int studyYear = 0;

        if (rawYear instanceof Number) {
            studyYear = ((Number) rawYear).intValue();
        } else if (rawYear instanceof String) {
            String rawStr = ((String) rawYear).trim();
            AcademicCohortUtils.CohortInfo parsed = AcademicCohortUtils.parseRange(rawStr);
            if (parsed != null) {
                if (entryYear == 0) {
                    entryYear = parsed.entryYear;
                }
                if (gradYear == 0) {
                    gradYear = parsed.graduationYear;
                }
                if (TextUtils.isEmpty(academicYear)) {
                    academicYear = parsed.academicYear;
                }
                studyYear = parsed.studyYear;
            } else {
                studyYear = toInt(rawStr, 0);
            }
        }

        if (entryYear == 0 && !TextUtils.isEmpty(academicYear)) {
            AcademicCohortUtils.CohortInfo parsed = AcademicCohortUtils.parseRange(academicYear);
            if (parsed != null) {
                entryYear = parsed.entryYear;
                gradYear = parsed.graduationYear;
                academicYear = parsed.academicYear;
                if (studyYear == 0) {
                    studyYear = parsed.studyYear;
                }
            }
        }
        if (entryYear > 0 && gradYear > entryYear) {
            if (TextUtils.isEmpty(academicYear)) {
                academicYear = AcademicCohortUtils.formatRange(entryYear, gradYear);
            }
            if (studyYear < 1 || studyYear > 6) {
                studyYear = AcademicCohortUtils.computeStudyYear(entryYear, gradYear);
            }
        } else if (studyYear >= 1 && studyYear <= 6 && TextUtils.isEmpty(academicYear)) {
            AcademicCohortUtils.CohortInfo derived = AcademicCohortUtils.fromStudyYear(studyYear);
            entryYear = derived.entryYear;
            gradYear = derived.graduationYear;
            academicYear = derived.academicYear;
        }

        s.setEntryYear(entryYear);
        s.setGraduationYear(gradYear);
        s.setAcademicYear(academicYear);
        s.setYear(studyYear);
        return s;
    }

    @Nullable
    private Room parseRoom(@Nullable DocumentSnapshot doc) {
        if (doc == null || !doc.exists()) {
            return null;
        }
        try {
            Room room = doc.toObject(Room.class);
            if (room != null && TextUtils.isEmpty(room.getRoomId())) {
                room.setRoomId(doc.getId());
            }
            return room;
        } catch (RuntimeException ex) {
            Log.e(TAG, "Failed to parse room " + doc.getId(), ex);
            return null;
        }
    }

    @Nullable
    private Vehicle parseVehicle(@Nullable DocumentSnapshot doc) {
        if (doc == null || !doc.exists()) {
            return null;
        }
        try {
            Vehicle vehicle = doc.toObject(Vehicle.class);
            if (vehicle != null) {
                if (TextUtils.isEmpty(vehicle.getVehicleId())) {
                    vehicle.setVehicleId(doc.getId());
                }
                if (TextUtils.isEmpty(vehicle.getStudentId())) {
                    vehicle.setStudentId(doc.getId());
                }
                if (TextUtils.isEmpty(vehicle.getStatus())) {
                    vehicle.setStatus(Constants.STATUS_APPROVED);
                }
            }
            return vehicle;
        } catch (RuntimeException ex) {
            Log.e(TAG, "Failed to parse vehicle " + doc.getId(), ex);
            return null;
        }
    }

    private boolean canAccessStudent(@NonNull Student student) {
        String role = SessionManager.getInstance().getRole();
        if (!Constants.ROLE_STUDENT.equals(role)) {
            return true;
        }
        return isOwnStudent(student);
    }

    private boolean isOwnStudent(@NonNull Student student) {
        SessionManager session = SessionManager.getInstance();
        String uid = session.getUid();
        String profileId = session.getProfileId();
        return (!TextUtils.isEmpty(uid) && (uid.equals(student.getUid()) || uid.equals(student.getDocId())))
                || (!TextUtils.isEmpty(profileId) && (profileId.equals(student.getStudentId())
                || profileId.equals(student.getDocId())));
    }

    private static int toInt(@Nullable Object value, int fallback) {
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        if (value instanceof String) {
            try {
                return Integer.parseInt(((String) value).trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    @NonNull
    private static String trimOrEmpty(@Nullable String value) {
        return value != null ? value.trim() : "";
    }

    @NonNull
    private String extractTransactionError(@Nullable Exception ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof FirebaseFirestoreException firestoreError
                    && firestoreError.getCode() == FirebaseFirestoreException.Code.FAILED_PRECONDITION) {
                String code = firestoreError.getMessage();
                if (Constants.ERR_ROOM_FULL.equals(code) || Constants.ERR_SAME_ROOM.equals(code)
                        || Constants.ERR_ALREADY_HAS_ROOM.equals(code)
                        || Constants.ERR_NOT_FOUND.equals(code) || Constants.ERR_DUPLICATE_PLATE.equals(code)
                        || Constants.ERR_DUPLICATE_ROOM_ID.equals(code)
                        || Constants.ERR_DUPLICATE_STUDENT_ID.equals(code)) {
                    return code;
                }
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
