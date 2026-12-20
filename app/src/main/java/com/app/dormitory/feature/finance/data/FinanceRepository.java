package com.app.dormitory.feature.finance.data;

import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.app.dormitory.core.Constants;
import com.app.dormitory.core.FirebaseProvider;
import com.app.dormitory.core.FormatUtils;
import com.app.dormitory.core.ResultCallback;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.model.Fee;
import com.app.dormitory.model.Penalty;
import com.app.dormitory.model.Room;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

public class FinanceRepository {

    private static final String TAG = "FinanceRepository";
    private static final Set<String> VALID_PAYMENT_METHODS = new HashSet<>(Arrays.asList(
            Constants.PAYMENT_BANK_TRANSFER,
            Constants.PAYMENT_MOMO,
            Constants.PAYMENT_CASH
    ));

    private final FirebaseFirestore firestore;

    public FinanceRepository() {
        this.firestore = FirebaseProvider.getInstance().getFirestore();
    }

    // FIN-01: Theo doi danh sach hoa don phi realtime tu collection fees tren Firestore
    public ListenerRegistration observeFees(@Nullable String studentId,
                                            @Nullable String status,
                                            @NonNull ResultCallback<List<Fee>> cb) {
        List<String> ids = TextUtils.isEmpty(studentId)
                ? Collections.emptyList()
                : Collections.singletonList(studentId);
        return observeFees(ids, status, cb);
    }

    public ListenerRegistration observeFees(@Nullable List<String> studentIds,
                                            @Nullable String status,
                                            @NonNull ResultCallback<List<Fee>> cb) {
        List<String> distinctIds = normalizeStudentIds(studentIds);
        if (Constants.ROLE_STUDENT.equals(SessionManager.getInstance().getRole())
                && !areAllOwnStudentIds(distinctIds)) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return () -> {
            };
        }

        // Khong gop whereEqualTo/whereIn + orderBy tren Firestore de tranh loi composite index
        Query query;
        if (distinctIds.size() == 1) {
            query = firestore.collection(Constants.COLLECTION_FEES)
                    .whereEqualTo("studentId", distinctIds.get(0));
        } else if (distinctIds.size() > 1) {
            query = firestore.collection(Constants.COLLECTION_FEES)
                    .whereIn("studentId", distinctIds);
        } else {
            query = firestore.collection(Constants.COLLECTION_FEES);
        }

        AtomicBoolean removed = new AtomicBoolean(false);

        ListenerRegistration firestoreReg = query.addSnapshotListener((snap, e) -> {
            if (removed.get()) {
                return;
            }
            if (e != null) {
                Log.e(TAG, "observeFees failed", e);
                cb.onError(mapFirestoreError(e));
                return;
            }

            List<Fee> fees = new ArrayList<>();
            if (snap != null) {
                for (DocumentSnapshot doc : snap.getDocuments()) {
                    Fee fee = parseFee(doc);
                    if (fee != null && !fee.isRoomHoldExpired()) {
                        fees.add(fee);
                    }
                }
            }

            sortFees(fees);
            cb.onSuccess(filterFeesByStatus(fees, status));
        });

        return () -> {
            removed.set(true);
            firestoreReg.remove();
        };
    }

    // Doc chi tiet 1 hoa don phi tu Firestore (bo sung roomId / thong tin SV neu thieu)
    public void getFeeById(@NonNull String feeId, @NonNull ResultCallback<Fee> cb) {
        firestore.collection(Constants.COLLECTION_FEES)
                .document(feeId)
                .get()
                .addOnSuccessListener(doc -> {
                    Fee fee = parseFee(doc);
                    if (fee == null) {
                        cb.onError(Constants.ERR_FEE_NOT_FOUND);
                        return;
                    }
                    boolean needsStudentLookup = !TextUtils.isEmpty(fee.getStudentId())
                            && (TextUtils.isEmpty(fee.getRoomId())
                            || TextUtils.isEmpty(fee.getStudentName()));
                    if (!needsStudentLookup) {
                        cb.onSuccess(fee);
                        return;
                    }
                    resolveStudent(fee.getStudentId().trim(), new ResultCallback<DocumentSnapshot>() {
                        @Override
                        public void onSuccess(DocumentSnapshot studentDoc) {
                            String roomId = studentDoc.getString("roomId");
                            String name = studentDoc.getString("name");
                            if (TextUtils.isEmpty(fee.getStudentName()) && !TextUtils.isEmpty(name)) {
                                fee.setStudentName(name);
                            }
                            if (TextUtils.isEmpty(fee.getRoomId()) && !TextUtils.isEmpty(roomId)) {
                                fee.setRoomId(roomId.trim());
                            }
                            cb.onSuccess(fee);
                        }

                        @Override
                        public void onError(@NonNull String errorMessage) {
                            cb.onSuccess(fee);
                        }
                    });
                })
                .addOnFailureListener(ex -> cb.onError(mapFirestoreError(ex)));
    }

    // FIN-02: Admin tao hoa don phi moi cho sinh vien
    public void createFee(@NonNull Fee fee, @NonNull ResultCallback<Void> cb) {
        if (!Constants.ROLE_ADMIN.equals(SessionManager.getInstance().getRole())) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }
        if (fee.getAmount() <= 0) {
            cb.onError(Constants.ERR_INVALID_AMOUNT);
            return;
        }
        if (TextUtils.isEmpty(fee.getStudentId())) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }
        if ((fee.getElectricOldIndex() != null && fee.getElectricNewIndex() != null
                && fee.getElectricNewIndex() < fee.getElectricOldIndex())
                || (fee.getWaterOldIndex() != null && fee.getWaterNewIndex() != null
                && fee.getWaterNewIndex() < fee.getWaterOldIndex())
                || (fee.getRoomShareCount() != null && fee.getRoomShareCount() < 1)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        resolveStudent(fee.getStudentId().trim(), new ResultCallback<DocumentSnapshot>() {
            @Override
            public void onSuccess(DocumentSnapshot studentDoc) {
                String canonicalId = studentDoc.getString("studentId");
                if (TextUtils.isEmpty(canonicalId)) {
                    canonicalId = studentDoc.getId();
                }
                String studentName = studentDoc.getString("name");
                String studentRoomId = studentDoc.getString("roomId");

                DocumentReference ref = firestore.collection(Constants.COLLECTION_FEES).document();
                fee.setFeeId(ref.getId());
                fee.setStudentId(canonicalId);
                fee.setStudentName(studentName != null ? studentName : "");
                if (TextUtils.isEmpty(fee.getIssuerUnit())) {
                    fee.setIssuerUnit(Constants.DEFAULT_ISSUER_UNIT);
                }
                if (TextUtils.isEmpty(fee.getTaxCode())) {
                    fee.setTaxCode(Constants.DEFAULT_TAX_CODE);
                }
                if (TextUtils.isEmpty(fee.getInvoiceSerial())) {
                    fee.setInvoiceSerial("KTX/26E");
                }
                if (fee.getBillingDays() == null) {
                    fee.setBillingDays(FormatUtils.computeBillingDays(
                            fee.getPeriodStartDate(), fee.getPeriodEndDate()));
                }
                if (TextUtils.isEmpty(fee.getRoomId()) && !TextUtils.isEmpty(studentRoomId)) {
                    fee.setRoomId(studentRoomId);
                }
                if (TextUtils.isEmpty(fee.getBuilding()) && !TextUtils.isEmpty(fee.getRoomId())) {
                    fee.setBuilding(inferBuilding(fee.getRoomId()));
                }
                if (TextUtils.isEmpty(fee.getAmountInWords())) {
                    fee.setAmountInWords(FormatUtils.formatAmountInWords(fee.getAmount()));
                }
                if (TextUtils.isEmpty(fee.getTitle())) {
                    fee.setTitle("Hóa đơn phí KTX");
                }
                if (fee.getCreatedAt() == null) {
                    fee.setCreatedAt(Timestamp.now());
                }
                fee.setStatus(Constants.STATUS_UNPAID);
                fee.setAdminId(null);

                ref.set(fee)
                        .addOnSuccessListener(unused -> cb.onSuccess(null))
                        .addOnFailureListener(ex -> {
                            Log.e(TAG, "createFee write failed", ex);
                            cb.onError(mapFirestoreError(ex));
                        });
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                cb.onError(errorMessage);
            }
        });
    }

    // FIN-03: Thanh toan hoa don qua QR / chuyen khoan -> cap nhat truc tiep trang thai PAID tren Firestore
    public void completeFeePayment(@NonNull String feeId,
                                   @NonNull String paymentMethod,
                                   @NonNull String transactionRef,
                                   @NonNull ResultCallback<Void> cb) {
        String method = paymentMethod.trim().toUpperCase(Locale.ROOT);
        String txRef = transactionRef.trim();
        if (TextUtils.isEmpty(feeId) || !VALID_PAYMENT_METHODS.contains(method) || txRef.length() < 4) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        String trimmedId = feeId.trim();
        DocumentReference ref = firestore.collection(Constants.COLLECTION_FEES).document(trimmedId);
        ref.get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        cb.onError(Constants.ERR_FEE_NOT_FOUND);
                        return;
                    }
                    if (Constants.STATUS_PAID.equals(doc.getString("status"))) {
                        cb.onError(Constants.ERR_ALREADY_PAID);
                        return;
                    }
                    String ownerId = doc.getString("studentId");
                    if (Constants.ROLE_STUDENT.equals(SessionManager.getInstance().getRole())
                            && !isOwnStudentId(ownerId)) {
                        cb.onError(Constants.ERR_PERMISSION_DENIED);
                        return;
                    }

                    Map<String, Object> updates = new HashMap<>();
                    updates.put("status", Constants.STATUS_PAID);
                    updates.put("paymentMethod", method);
                    updates.put("txRef", txRef);
                    updates.put("submittedAt", FieldValue.serverTimestamp());
                    updates.put("collectedAt", FieldValue.serverTimestamp());
                    updates.put("collectedNote", FieldValue.delete());

                    markFeePaidAndAssignRoomIfNeeded(ref, doc, updates, cb);
                })
                .addOnFailureListener(ex -> cb.onError(mapFirestoreError(ex)));
    }

    // FIN-03b: Giu lai neu can gui xac nhan cho duyet -> PENDING_VERIFY
    public void submitFeePayment(@NonNull String feeId,
                                 @NonNull String paymentMethod,
                                 @NonNull String transactionRef,
                                 @NonNull ResultCallback<Void> cb) {
        String method = paymentMethod.trim().toUpperCase(Locale.ROOT);
        String txRef = transactionRef.trim();
        if (TextUtils.isEmpty(feeId) || !VALID_PAYMENT_METHODS.contains(method) || txRef.length() < 4) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        String trimmedId = feeId.trim();
        DocumentReference ref = firestore.collection(Constants.COLLECTION_FEES).document(trimmedId);
        ref.get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        cb.onError(Constants.ERR_FEE_NOT_FOUND);
                        return;
                    }
                    if (Constants.STATUS_PAID.equals(doc.getString("status"))) {
                        cb.onError(Constants.ERR_ALREADY_PAID);
                        return;
                    }
                    String ownerId = doc.getString("studentId");
                    if (Constants.ROLE_STUDENT.equals(SessionManager.getInstance().getRole())
                            && !isOwnStudentId(ownerId)) {
                        cb.onError(Constants.ERR_PERMISSION_DENIED);
                        return;
                    }

                    Map<String, Object> updates = new HashMap<>();
                    updates.put("status", Constants.STATUS_PENDING_VERIFY);
                    updates.put("paymentMethod", method);
                    updates.put("txRef", txRef);
                    updates.put("submittedAt", FieldValue.serverTimestamp());

                    ref.update(updates)
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "submitFeePayment update failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> cb.onError(mapFirestoreError(ex)));
    }

    // FIN-04: Admin xac nhan da thu tien phi -> PAID
    public void confirmFeeCollection(@NonNull String feeId,
                                     @NonNull String adminId,
                                     @Nullable String note,
                                     @NonNull ResultCallback<Void> cb) {
        if (!Constants.ROLE_ADMIN.equals(SessionManager.getInstance().getRole())) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }
        if (TextUtils.isEmpty(feeId) || TextUtils.isEmpty(adminId)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        String trimmedId = feeId.trim();
        DocumentReference ref = firestore.collection(Constants.COLLECTION_FEES).document(trimmedId);
        ref.get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        cb.onError(Constants.ERR_FEE_NOT_FOUND);
                        return;
                    }
                    if (Constants.STATUS_PAID.equals(doc.getString("status"))) {
                        cb.onError(Constants.ERR_ALREADY_PAID);
                        return;
                    }

                    Map<String, Object> updates = new HashMap<>();
                    updates.put("status", Constants.STATUS_PAID);
                    updates.put("adminId", adminId.trim());
                    if (!TextUtils.isEmpty(SessionManager.getInstance().getName())) {
                        updates.put("adminName", SessionManager.getInstance().getName());
                    }
                    if (!TextUtils.isEmpty(note)) {
                        updates.put("collectedNote", note.trim());
                    }
                    updates.put("collectedAt", FieldValue.serverTimestamp());

                    markFeePaidAndAssignRoomIfNeeded(ref, doc, updates, cb);
                })
                .addOnFailureListener(ex -> cb.onError(mapFirestoreError(ex)));
    }

    // Khi hoa don tien phong (ROOM) hoan tat thanh toan, xep sinh vien vao phong nguyen tu neu chua co phong
    private void markFeePaidAndAssignRoomIfNeeded(@NonNull DocumentReference feeRef,
                                                  @NonNull DocumentSnapshot feeDoc,
                                                  @NonNull Map<String, Object> feeUpdates,
                                                  @NonNull ResultCallback<Void> cb) {
        String feeType = feeDoc.getString("feeType");
        String targetRoomId = feeDoc.getString("roomId");
        String ownerStudentId = feeDoc.getString("studentId");

        if (!Constants.FEE_TYPE_ROOM.equals(feeType)
                || TextUtils.isEmpty(targetRoomId)
                || TextUtils.isEmpty(ownerStudentId)) {
            feeRef.update(feeUpdates)
                    .addOnSuccessListener(unused -> cb.onSuccess(null))
                    .addOnFailureListener(ex -> {
                        Log.e(TAG, "fee status update failed", ex);
                        cb.onError(mapFirestoreError(ex));
                    });
            return;
        }

        final String trimmedRoomId = targetRoomId.trim();
        resolveStudent(ownerStudentId.trim(), new ResultCallback<DocumentSnapshot>() {
            @Override
            public void onSuccess(DocumentSnapshot resolvedStudent) {
                DocumentReference studentRef = resolvedStudent.getReference();
                DocumentReference roomRef = firestore
                        .collection(Constants.COLLECTION_ROOMS)
                        .document(trimmedRoomId);

                firestore.<Void>runTransaction(tx -> {
                    DocumentSnapshot latestFee = tx.get(feeRef);
                    DocumentSnapshot studentSnap = tx.get(studentRef);
                    DocumentSnapshot roomSnap = tx.get(roomRef);

                    if (!latestFee.exists()) {
                        throw new FirebaseFirestoreException(
                                Constants.ERR_FEE_NOT_FOUND,
                                FirebaseFirestoreException.Code.FAILED_PRECONDITION);
                    }
                    if (Constants.STATUS_PAID.equals(latestFee.getString("status"))) {
                        throw new FirebaseFirestoreException(
                                Constants.ERR_ALREADY_PAID,
                                FirebaseFirestoreException.Code.FAILED_PRECONDITION);
                    }

                    if (Constants.STATUS_UNPAID.equals(latestFee.getString("status"))
                            && isRoomHoldExpiredDoc(latestFee)) {
                        throw new FirebaseFirestoreException(
                                Constants.ERR_BOOKING_EXPIRED,
                                FirebaseFirestoreException.Code.FAILED_PRECONDITION);
                    }

                    String existingRoomId = studentSnap.exists() ? studentSnap.getString("roomId") : null;
                    if (studentSnap.exists() && TextUtils.isEmpty(existingRoomId)) {
                        Room room = roomSnap.exists() ? roomSnap.toObject(Room.class) : null;
                        if (room == null
                                || Constants.ROOM_TYPE_GUEST.equals(room.getType())
                                || Constants.ROOM_STATUS_MAINTENANCE.equals(room.getOccupancyStatus())
                                || room.getCurrentCount() >= room.getCapacity()) {
                            throw new FirebaseFirestoreException(
                                    Constants.ERR_ROOM_FULL,
                                    FirebaseFirestoreException.Code.FAILED_PRECONDITION);
                        }
                        int newCount = room.getCurrentCount() + 1;
                        String newStatus = newCount >= room.getCapacity()
                                ? Constants.ROOM_STATUS_FULL
                                : Constants.ROOM_STATUS_PARTIAL;
                        tx.update(roomRef,
                                "currentCount", newCount,
                                "occupancyStatus", newStatus);
                        tx.update(studentRef, "roomId", trimmedRoomId);
                    }

                    tx.update(feeRef, feeUpdates);
                    return null;
                }).addOnSuccessListener(unused -> cb.onSuccess(null))
                        .addOnFailureListener(ex -> {
                            Log.e(TAG, "markFeePaidAndAssignRoomIfNeeded transaction failed", ex);
                            cb.onError(extractTransactionError(ex));
                        });
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                cb.onError(errorMessage);
            }
        });
    }

    // Huy hoa don giu cho phong (ROOM UNPAID) khi het han 20 phut de tra trang thai ve chua dat phong
    public void expireRoomHold(@NonNull String feeId, @NonNull ResultCallback<Void> cb) {
        if (TextUtils.isEmpty(feeId)) {
            cb.onSuccess(null);
            return;
        }
        DocumentReference ref = firestore.collection(Constants.COLLECTION_FEES).document(feeId.trim());
        ref.get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        cb.onSuccess(null);
                        return;
                    }
                    String feeType = doc.getString("feeType");
                    String status = doc.getString("status");
                    String ownerId = doc.getString("studentId");
                    if (!Constants.FEE_TYPE_ROOM.equals(feeType)
                            || !Constants.STATUS_UNPAID.equals(status)
                            || doc.getTimestamp("holdExpiresAt") == null) {
                        cb.onSuccess(null);
                        return;
                    }
                    String role = SessionManager.getInstance().getRole();
                    if (Constants.ROLE_STUDENT.equals(role) && !isOwnStudentId(ownerId)) {
                        cb.onError(Constants.ERR_PERMISSION_DENIED);
                        return;
                    }
                    ref.delete()
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "expireRoomHold delete failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> cb.onError(mapFirestoreError(ex)));
    }

    // Admin/Warden huy hoa don chua thanh toan (xoa khoi Firestore)
    public void cancelFee(@NonNull String feeId, @NonNull ResultCallback<Void> cb) {
        String role = SessionManager.getInstance().getRole();
        if (!Constants.ROLE_ADMIN.equals(role) && !Constants.ROLE_WARDEN.equals(role)) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }
        if (TextUtils.isEmpty(feeId)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }
        DocumentReference ref = firestore.collection(Constants.COLLECTION_FEES).document(feeId.trim());
        ref.get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        cb.onError(Constants.ERR_FEE_NOT_FOUND);
                        return;
                    }
                    if (Constants.STATUS_PAID.equals(doc.getString("status"))) {
                        cb.onError(Constants.ERR_ALREADY_PAID);
                        return;
                    }
                    ref.delete()
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "cancelFee delete failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> cb.onError(mapFirestoreError(ex)));
    }

    // Admin/Warden huy khoan phat chua thanh toan (xoa khoi Firestore)
    public void cancelPenalty(@NonNull String penaltyId, @NonNull ResultCallback<Void> cb) {
        String role = SessionManager.getInstance().getRole();
        if (!Constants.ROLE_ADMIN.equals(role) && !Constants.ROLE_WARDEN.equals(role)) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }
        if (TextUtils.isEmpty(penaltyId)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }
        DocumentReference ref = firestore.collection(Constants.COLLECTION_PENALTIES).document(penaltyId.trim());
        ref.get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        cb.onError(Constants.ERR_NOT_FOUND);
                        return;
                    }
                    if (Constants.STATUS_PAID.equals(doc.getString("status"))) {
                        cb.onError(Constants.ERR_CANNOT_EDIT_PAID_PENALTY);
                        return;
                    }
                    ref.delete()
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "cancelPenalty delete failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> cb.onError(mapFirestoreError(ex)));
    }

    private boolean isRoomHoldExpiredDoc(@NonNull DocumentSnapshot doc) {
        Timestamp holdExpiresAt = doc.getTimestamp("holdExpiresAt");
        if (holdExpiresAt == null) {
            return false;
        }
        long expiresAtMillis = holdExpiresAt.toDate().getTime();
        return expiresAtMillis > 0L && expiresAtMillis <= System.currentTimeMillis();
    }

    @NonNull
    private String extractTransactionError(@Nullable Exception ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof FirebaseFirestoreException firestoreError
                    && firestoreError.getCode() == FirebaseFirestoreException.Code.FAILED_PRECONDITION) {
                String code = firestoreError.getMessage();
                if (Constants.ERR_ROOM_FULL.equals(code)
                        || Constants.ERR_BOOKING_EXPIRED.equals(code)
                        || Constants.ERR_ALREADY_PAID.equals(code)
                        || Constants.ERR_FEE_NOT_FOUND.equals(code)
                        || Constants.ERR_NOT_FOUND.equals(code)) {
                    return code;
                }
            }
        }
        return mapFirestoreError(ex);
    }

    // FIN-05: Theo doi danh sach khoan phat realtime tu collection penalties tren Firestore
    public ListenerRegistration observePenalties(@Nullable String studentId,
                                                 @Nullable String status,
                                                 @NonNull ResultCallback<List<Penalty>> cb) {
        List<String> ids = TextUtils.isEmpty(studentId)
                ? Collections.emptyList()
                : Collections.singletonList(studentId);
        return observePenalties(ids, status, cb);
    }

    public ListenerRegistration observePenalties(@Nullable List<String> studentIds,
                                                 @Nullable String status,
                                                 @NonNull ResultCallback<List<Penalty>> cb) {
        List<String> distinctIds = normalizeStudentIds(studentIds);
        if (Constants.ROLE_STUDENT.equals(SessionManager.getInstance().getRole())
                && !areAllOwnStudentIds(distinctIds)) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return () -> {
            };
        }

        Query query;
        if (distinctIds.size() == 1) {
            query = firestore.collection(Constants.COLLECTION_PENALTIES)
                    .whereEqualTo("studentId", distinctIds.get(0));
        } else if (distinctIds.size() > 1) {
            query = firestore.collection(Constants.COLLECTION_PENALTIES)
                    .whereIn("studentId", distinctIds);
        } else {
            query = firestore.collection(Constants.COLLECTION_PENALTIES)
                    .orderBy("date", Query.Direction.DESCENDING);
        }

        AtomicBoolean removed = new AtomicBoolean(false);

        ListenerRegistration firestoreReg = query.addSnapshotListener((snap, e) -> {
            if (removed.get()) {
                return;
            }
            if (e != null) {
                Log.e(TAG, "observePenalties failed", e);
                cb.onError(mapFirestoreError(e));
                return;
            }

            List<Penalty> list = new ArrayList<>();
            if (snap != null) {
                for (DocumentSnapshot doc : snap.getDocuments()) {
                    Penalty penalty = parsePenalty(doc);
                    if (penalty != null) {
                        list.add(penalty);
                    }
                }
            }

            sortPenalties(list);
            cb.onSuccess(filterPenaltiesByStatus(list, status));
        });

        return () -> {
            removed.set(true);
            firestoreReg.remove();
        };
    }

    // Doc chi tiet 1 khoan phat tu Firestore
    public void getPenaltyById(@NonNull String penaltyId, @NonNull ResultCallback<Penalty> cb) {
        firestore.collection(Constants.COLLECTION_PENALTIES)
                .document(penaltyId)
                .get()
                .addOnSuccessListener(doc -> {
                    Penalty penalty = parsePenalty(doc);
                    if (penalty != null) {
                        cb.onSuccess(penalty);
                    } else {
                        cb.onError(Constants.ERR_NOT_FOUND);
                    }
                })
                .addOnFailureListener(ex -> cb.onError(mapFirestoreError(ex)));
    }

    // FIN-05b: Thanh toan khoan phat qua QR / chuyen khoan -> cap nhat trang thai PAID tren Firestore
    public void completePenaltyPayment(@NonNull String penaltyId,
                                       @NonNull String paymentMethod,
                                       @NonNull String transactionRef,
                                       @NonNull ResultCallback<Void> cb) {
        String method = paymentMethod.trim().toUpperCase(Locale.ROOT);
        String txRef = transactionRef.trim();
        if (TextUtils.isEmpty(penaltyId) || !VALID_PAYMENT_METHODS.contains(method) || txRef.length() < 4) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        String trimmedId = penaltyId.trim();
        DocumentReference ref = firestore.collection(Constants.COLLECTION_PENALTIES).document(trimmedId);
        ref.get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        cb.onError(Constants.ERR_NOT_FOUND);
                        return;
                    }
                    if (!Constants.STATUS_UNPAID.equals(doc.getString("status"))) {
                        cb.onError(Constants.ERR_ALREADY_SETTLED);
                        return;
                    }
                    String ownerId = doc.getString("studentId");
                    if (Constants.ROLE_STUDENT.equals(SessionManager.getInstance().getRole())
                            && !isOwnStudentId(ownerId)) {
                        cb.onError(Constants.ERR_PERMISSION_DENIED);
                        return;
                    }

                    Map<String, Object> updates = new HashMap<>();
                    updates.put("status", Constants.STATUS_PAID);
                    updates.put("paymentMethod", method);
                    updates.put("receiptNo", txRef);
                    updates.put("paidAt", FieldValue.serverTimestamp());

                    ref.update(updates)
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "completePenaltyPayment update failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> cb.onError(mapFirestoreError(ex)));
    }

    // FIN-06: Lap bien ban phat (Warden/Supervisor/Admin)
    public void imposePenalty(@NonNull Penalty penalty, @NonNull ResultCallback<Void> cb) {
        String role = SessionManager.getInstance().getRole();
        boolean canImpose = Constants.ROLE_ADMIN.equals(role)
                || Constants.ROLE_SUPERVISOR.equals(role)
                || Constants.ROLE_WARDEN.equals(role);
        if (!canImpose) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }
        String desc = penalty.getDescription() != null ? penalty.getDescription().trim() : "";
        if (TextUtils.isEmpty(penalty.getStudentId()) || desc.length() < 5 || penalty.getAmount() <= 0) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        resolveStudent(penalty.getStudentId().trim(), new ResultCallback<DocumentSnapshot>() {
            @Override
            public void onSuccess(DocumentSnapshot studentDoc) {
                String canonicalId = studentDoc.getString("studentId");
                if (TextUtils.isEmpty(canonicalId)) {
                    canonicalId = studentDoc.getId();
                }
                String studentName = studentDoc.getString("name");

                DocumentReference ref = firestore.collection(Constants.COLLECTION_PENALTIES).document();
                penalty.setPenaltyId(ref.getId());
                penalty.setStudentId(canonicalId);
                penalty.setStudentName(studentName != null ? studentName : "");
                penalty.setDescription(desc);
                penalty.setStatus(Constants.STATUS_UNPAID);
                penalty.setWardenId(null);
                if (penalty.getDate() == null) {
                    penalty.setDate(Timestamp.now());
                }

                ref.set(penalty)
                        .addOnSuccessListener(unused -> cb.onSuccess(null))
                        .addOnFailureListener(ex -> {
                            Log.e(TAG, "imposePenalty write failed", ex);
                            cb.onError(mapFirestoreError(ex));
                        });
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                cb.onError(errorMessage);
            }
        });
    }

    // FIN-07: Warden/Admin xac nhan thu khoan phat -> PAID
    public void collectPenalty(@NonNull String penaltyId,
                               @NonNull String wardenId,
                               @Nullable String receiptNo,
                               @NonNull ResultCallback<Void> cb) {
        String role = SessionManager.getInstance().getRole();
        if (!Constants.ROLE_WARDEN.equals(role) && !Constants.ROLE_ADMIN.equals(role)) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }
        if (TextUtils.isEmpty(penaltyId) || TextUtils.isEmpty(wardenId)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        String trimmedId = penaltyId.trim();
        DocumentReference ref = firestore.collection(Constants.COLLECTION_PENALTIES).document(trimmedId);
        ref.get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        cb.onError(Constants.ERR_NOT_FOUND);
                        return;
                    }
                    if (!Constants.STATUS_UNPAID.equals(doc.getString("status"))) {
                        cb.onError(Constants.ERR_ALREADY_SETTLED);
                        return;
                    }

                    Map<String, Object> updates = new HashMap<>();
                    updates.put("status", Constants.STATUS_PAID);
                    updates.put("wardenId", wardenId.trim());
                    if (!TextUtils.isEmpty(SessionManager.getInstance().getName())) {
                        updates.put("wardenName", SessionManager.getInstance().getName());
                    }
                    if (!TextUtils.isEmpty(receiptNo)) {
                        updates.put("receiptNo", receiptNo.trim());
                    }
                    updates.put("paidAt", FieldValue.serverTimestamp());

                    ref.update(updates)
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "collectPenalty failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> cb.onError(mapFirestoreError(ex)));
    }

    // FIN-08: Dieu chinh so tien / ly do hoac mien phat (khong sua khoan da PAID)
    public void updateOrWaivePenalty(@NonNull String penaltyId,
                                     double newAmount,
                                     @NonNull String newStatus,
                                     @NonNull String description,
                                     @NonNull ResultCallback<Void> cb) {
        String role = SessionManager.getInstance().getRole();
        if (!Constants.ROLE_WARDEN.equals(role) && !Constants.ROLE_ADMIN.equals(role)) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }

        String statusUpper = newStatus.trim().toUpperCase(Locale.ROOT);
        if (!Constants.STATUS_UNPAID.equals(statusUpper) && !Constants.STATUS_WAIVED.equals(statusUpper)) {
            cb.onError(Constants.ERR_INVALID_STATUS);
            return;
        }
        String cleanDesc = description.trim();
        double finalAmount = Constants.STATUS_WAIVED.equals(statusUpper) ? 0.0 : newAmount;
        if (TextUtils.isEmpty(penaltyId) || cleanDesc.length() < 5
                || (Constants.STATUS_UNPAID.equals(statusUpper) && finalAmount <= 0)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        String trimmedId = penaltyId.trim();
        DocumentReference ref = firestore.collection(Constants.COLLECTION_PENALTIES).document(trimmedId);
        ref.get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        cb.onError(Constants.ERR_NOT_FOUND);
                        return;
                    }
                    if (Constants.STATUS_PAID.equals(doc.getString("status"))) {
                        cb.onError(Constants.ERR_CANNOT_EDIT_PAID_PENALTY);
                        return;
                    }

                    Map<String, Object> updates = new HashMap<>();
                    updates.put("amount", finalAmount);
                    updates.put("status", statusUpper);
                    updates.put("description", cleanDesc);

                    ref.update(updates)
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "updateOrWaivePenalty failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> cb.onError(mapFirestoreError(ex)));
    }

    private void sortFees(@NonNull List<Fee> list) {
        list.sort((a, b) -> Long.compare(b.getCreatedTimeMillis(), a.getCreatedTimeMillis()));
    }

    private void sortPenalties(@NonNull List<Penalty> list) {
        list.sort((a, b) -> Long.compare(b.getDateTimeMillis(), a.getDateTimeMillis()));
    }

    @NonNull
    private String inferBuilding(@Nullable String roomId) {
        if (TextUtils.isEmpty(roomId)) {
            return "";
        }
        String trimmed = roomId.trim();
        int dashIdx = trimmed.indexOf('-');
        return dashIdx > 0 ? trimmed.substring(0, dashIdx) : trimmed;
    }

    @NonNull
    private List<Fee> filterFeesByStatus(@NonNull List<Fee> fees, @Nullable String status) {
        if (TextUtils.isEmpty(status)) {
            return new ArrayList<>(fees);
        }
        String target = status.trim().toUpperCase(Locale.ROOT);
        List<Fee> result = new ArrayList<>();
        for (Fee fee : fees) {
            if (target.equals(fee.getStatus())) {
                result.add(fee);
            }
        }
        return result;
    }

    @NonNull
    private List<Penalty> filterPenaltiesByStatus(@NonNull List<Penalty> penalties, @Nullable String status) {
        if (TextUtils.isEmpty(status)) {
            return new ArrayList<>(penalties);
        }
        String target = status.trim().toUpperCase(Locale.ROOT);
        List<Penalty> result = new ArrayList<>();
        for (Penalty penalty : penalties) {
            if (target.equals(penalty.getStatus())) {
                result.add(penalty);
            }
        }
        return result;
    }

    private void resolveStudent(@NonNull String identifier,
                                @NonNull ResultCallback<DocumentSnapshot> cb) {
        firestore.collection(Constants.COLLECTION_STUDENTS)
                .document(identifier)
                .get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        cb.onSuccess(doc);
                        return;
                    }
                    firestore.collection(Constants.COLLECTION_STUDENTS)
                            .whereEqualTo("studentId", identifier)
                            .limit(1)
                            .get()
                            .addOnSuccessListener(snap -> {
                                if (!snap.isEmpty()) {
                                    cb.onSuccess(snap.getDocuments().get(0));
                                } else {
                                    cb.onError(Constants.ERR_STUDENT_NOT_FOUND);
                                }
                            })
                            .addOnFailureListener(ex -> cb.onError(mapFirestoreError(ex)));
                })
                .addOnFailureListener(ex -> cb.onError(mapFirestoreError(ex)));
    }

    @NonNull
    private List<String> normalizeStudentIds(@Nullable List<String> rawIds) {
        if (rawIds == null || rawIds.isEmpty()) {
            return Collections.emptyList();
        }
        Set<String> set = new LinkedHashSet<>();
        for (String id : rawIds) {
            if (!TextUtils.isEmpty(id)) {
                String trimmed = id.trim();
                if (!trimmed.isEmpty()) {
                    set.add(trimmed);
                }
            }
            if (set.size() >= 10) {
                break;
            }
        }
        return new ArrayList<>(set);
    }

    private boolean areAllOwnStudentIds(@NonNull List<String> studentIds) {
        if (studentIds.isEmpty()) {
            return false;
        }
        for (String id : studentIds) {
            if (!isOwnStudentId(id)) {
                return false;
            }
        }
        return true;
    }

    private boolean isOwnStudentId(@Nullable String studentId) {
        if (TextUtils.isEmpty(studentId)) {
            return false;
        }
        SessionManager session = SessionManager.getInstance();
        String trimmed = studentId.trim();
        return trimmed.equals(session.getProfileId()) || trimmed.equals(session.getUid());
    }

    @Nullable
    private Fee parseFee(@Nullable DocumentSnapshot doc) {
        if (doc == null || !doc.exists()) {
            return null;
        }
        try {
            Fee fee = doc.toObject(Fee.class);
            if (fee != null && TextUtils.isEmpty(fee.getFeeId())) {
                fee.setFeeId(doc.getId());
            }
            return fee;
        } catch (RuntimeException ex) {
            Log.e(TAG, "Failed to parse fee " + doc.getId(), ex);
            return null;
        }
    }

    @Nullable
    private Penalty parsePenalty(@Nullable DocumentSnapshot doc) {
        if (doc == null || !doc.exists()) {
            return null;
        }
        try {
            Penalty penalty = doc.toObject(Penalty.class);
            if (penalty != null && TextUtils.isEmpty(penalty.getPenaltyId())) {
                penalty.setPenaltyId(doc.getId());
            }
            return penalty;
        } catch (RuntimeException ex) {
            Log.e(TAG, "Failed to parse penalty " + doc.getId(), ex);
            return null;
        }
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
