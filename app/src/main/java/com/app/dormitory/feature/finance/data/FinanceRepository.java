package com.app.dormitory.feature.finance.data;

import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.app.dormitory.core.Constants;
import com.app.dormitory.core.FirebaseProvider;
import com.app.dormitory.core.ResultCallback;
import com.app.dormitory.core.SessionManager;
import com.app.dormitory.model.Fee;
import com.app.dormitory.model.Penalty;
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
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class FinanceRepository {

    private static final String TAG = "FinanceRepository";

    private static final Set<String> VALID_PAYMENT_METHODS = new HashSet<>(Arrays.asList(
            Constants.PAYMENT_METHOD_BANK_TRANSFER,
            Constants.PAYMENT_METHOD_MOMO,
            Constants.PAYMENT_METHOD_CASH
    ));

    private static final Set<String> VALID_PENALTY_UPDATE_STATUSES = new HashSet<>(Arrays.asList(
            Constants.STATUS_UNPAID,
            Constants.STATUS_WAIVED
    ));

    private interface StudentResolvedCallback {
        void onResolved(@NonNull String resolvedStudentId, @NonNull String studentName);
    }

    private final FirebaseFirestore db;

    public FinanceRepository() {
        this.db = FirebaseProvider.getInstance().getFirestore();
    }

    // FIN-01: Observe fees realtime filtered by studentId and status
    @Nullable
    public ListenerRegistration observeFees(@Nullable String studentId,
                                            @Nullable String status,
                                            @NonNull ResultCallback<List<Fee>> cb) {
        SessionManager session = SessionManager.getInstance();
        if (Constants.ROLE_STUDENT.equals(session.getRole()) && !isOwnStudentId(studentId, session)) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return null;
        }

        Query q = db.collection(Constants.COLLECTION_FEES)
                .orderBy("dueDate", Query.Direction.ASCENDING);
        if (!TextUtils.isEmpty(studentId)) {
            q = q.whereEqualTo("studentId", studentId.trim());
        }
        if (!TextUtils.isEmpty(status)) {
            q = q.whereEqualTo("status", status.trim());
        }

        return q.addSnapshotListener((snap, err) -> {
            if (err != null) {
                Log.e(TAG, "observeFees failed", err);
                cb.onError(mapFirestoreError(err));
                return;
            }
            List<Fee> list = new ArrayList<>();
            if (snap != null) {
                for (DocumentSnapshot doc : snap.getDocuments()) {
                    try {
                        Fee item = doc.toObject(Fee.class);
                        if (item != null) {
                            if (TextUtils.isEmpty(item.getFeeId())) {
                                item.setFeeId(doc.getId());
                            }
                            list.add(item);
                        }
                    } catch (RuntimeException ex) {
                        Log.e(TAG, "Failed to parse fee " + doc.getId(), ex);
                    }
                }
            }
            cb.onSuccess(list);
        });
    }

    // Fetch single fee detail by document ID
    public void getFeeById(@NonNull String feeId, @NonNull ResultCallback<Fee> cb) {
        if (TextUtils.isEmpty(feeId)) {
            cb.onError(Constants.ERR_FEE_NOT_FOUND);
            return;
        }
        db.collection(Constants.COLLECTION_FEES)
                .document(feeId.trim())
                .get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        cb.onError(Constants.ERR_FEE_NOT_FOUND);
                        return;
                    }
                    try {
                        Fee item = doc.toObject(Fee.class);
                        if (item == null) {
                            cb.onError(Constants.ERR_FEE_NOT_FOUND);
                            return;
                        }
                        if (TextUtils.isEmpty(item.getFeeId())) {
                            item.setFeeId(doc.getId());
                        }
                        cb.onSuccess(item);
                    } catch (RuntimeException ex) {
                        Log.e(TAG, "Failed to parse fee " + feeId, ex);
                        cb.onError(Constants.ERR_VALIDATION);
                    }
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "getFeeById failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    // FIN-02: Create a new fee invoice (ADMIN only)
    public void createFee(@NonNull Fee fee, @NonNull ResultCallback<Void> cb) {
        SessionManager session = SessionManager.getInstance();
        if (!Constants.ROLE_ADMIN.equals(session.getRole())) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }
        if (TextUtils.isEmpty(fee.getStudentId()) || fee.getDueDate() == null) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }
        if (fee.getAmount() <= 0) {
            cb.onError(Constants.ERR_INVALID_AMOUNT);
            return;
        }
        if (fee.getDueDate().toDate().getTime() < getStartOfTodayMillis()) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        resolveStudent(fee.getStudentId().trim(), (resolvedStudentId, studentName) -> {
            DocumentReference ref = db.collection(Constants.COLLECTION_FEES).document();
            fee.setFeeId(ref.getId());
            fee.setStudentId(resolvedStudentId);
            fee.setStudentName(studentName);
            fee.setStatus(Constants.STATUS_UNPAID);
            fee.setAdminId(null);
            fee.setAdminName(null);
            fee.setPaymentMethod(null);
            fee.setTxRef(null);
            fee.setCollectedNote(null);
            fee.setSubmittedAt(null);
            fee.setCollectedAt(null);

            ref.set(fee)
                    .addOnSuccessListener(unused -> cb.onSuccess(null))
                    .addOnFailureListener(ex -> {
                        Log.e(TAG, "createFee failed", ex);
                        cb.onError(mapFirestoreError(ex));
                    });
        }, cb);
    }

    // FIN-03: Student submits payment reference (UNPAID -> PENDING_VERIFY)
    public void submitFeePayment(@NonNull String feeId,
                                 @NonNull String paymentMethod,
                                 @NonNull String transactionRef,
                                 @NonNull ResultCallback<Void> cb) {
        String trimmedMethod = paymentMethod.trim();
        String trimmedRef = transactionRef.trim();
        if (TextUtils.isEmpty(feeId)
                || !VALID_PAYMENT_METHODS.contains(trimmedMethod)
                || trimmedRef.length() < 4) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        SessionManager session = SessionManager.getInstance();
        DocumentReference feeRef = db.collection(Constants.COLLECTION_FEES).document(feeId.trim());
        feeRef.get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        cb.onError(Constants.ERR_FEE_NOT_FOUND);
                        return;
                    }
                    if (Constants.ROLE_STUDENT.equals(session.getRole())
                            && !isOwnStudentId(doc.getString("studentId"), session)) {
                        cb.onError(Constants.ERR_PERMISSION_DENIED);
                        return;
                    }
                    String status = doc.getString("status");
                    if (Constants.STATUS_PAID.equals(status)) {
                        cb.onError(Constants.ERR_ALREADY_PAID);
                        return;
                    }

                    Map<String, Object> updates = new HashMap<>();
                    updates.put("status", Constants.STATUS_PENDING_VERIFY);
                    updates.put("paymentMethod", trimmedMethod);
                    updates.put("txRef", trimmedRef);
                    updates.put("submittedAt", FieldValue.serverTimestamp());

                    feeRef.update(updates)
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "submitFeePayment update failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "submitFeePayment read failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    // FIN-04: Admin confirms fee collection (status -> PAID)
    public void confirmFeeCollection(@NonNull String feeId,
                                     @NonNull String adminId,
                                     @Nullable String note,
                                     @NonNull ResultCallback<Void> cb) {
        SessionManager session = SessionManager.getInstance();
        if (!Constants.ROLE_ADMIN.equals(session.getRole())) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }
        if (TextUtils.isEmpty(feeId) || TextUtils.isEmpty(adminId)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        DocumentReference feeRef = db.collection(Constants.COLLECTION_FEES).document(feeId.trim());
        feeRef.get()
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
                    if (!TextUtils.isEmpty(session.getName())) {
                        updates.put("adminName", session.getName());
                    }
                    if (!TextUtils.isEmpty(note)) {
                        updates.put("collectedNote", note.trim());
                    }
                    updates.put("collectedAt", FieldValue.serverTimestamp());

                    feeRef.update(updates)
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "confirmFeeCollection update failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "confirmFeeCollection read failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    // FIN-05: Observe penalties realtime filtered by studentId and status
    @Nullable
    public ListenerRegistration observePenalties(@Nullable String studentId,
                                                 @Nullable String status,
                                                 @NonNull ResultCallback<List<Penalty>> cb) {
        SessionManager session = SessionManager.getInstance();
        if (Constants.ROLE_STUDENT.equals(session.getRole()) && !isOwnStudentId(studentId, session)) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return null;
        }

        Query q = db.collection(Constants.COLLECTION_PENALTIES)
                .orderBy("date", Query.Direction.DESCENDING);
        if (!TextUtils.isEmpty(studentId)) {
            q = q.whereEqualTo("studentId", studentId.trim());
        }
        if (!TextUtils.isEmpty(status)) {
            q = q.whereEqualTo("status", status.trim());
        }

        return q.addSnapshotListener((snap, err) -> {
            if (err != null) {
                Log.e(TAG, "observePenalties failed", err);
                cb.onError(mapFirestoreError(err));
                return;
            }
            List<Penalty> list = new ArrayList<>();
            if (snap != null) {
                for (DocumentSnapshot doc : snap.getDocuments()) {
                    try {
                        Penalty item = doc.toObject(Penalty.class);
                        if (item != null) {
                            if (TextUtils.isEmpty(item.getPenaltyId())) {
                                item.setPenaltyId(doc.getId());
                            }
                            list.add(item);
                        }
                    } catch (RuntimeException ex) {
                        Log.e(TAG, "Failed to parse penalty " + doc.getId(), ex);
                    }
                }
            }
            cb.onSuccess(list);
        });
    }

    // Fetch single penalty detail by document ID
    public void getPenaltyById(@NonNull String penaltyId, @NonNull ResultCallback<Penalty> cb) {
        if (TextUtils.isEmpty(penaltyId)) {
            cb.onError(Constants.ERR_NOT_FOUND);
            return;
        }
        db.collection(Constants.COLLECTION_PENALTIES)
                .document(penaltyId.trim())
                .get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        cb.onError(Constants.ERR_NOT_FOUND);
                        return;
                    }
                    try {
                        Penalty item = doc.toObject(Penalty.class);
                        if (item == null) {
                            cb.onError(Constants.ERR_NOT_FOUND);
                            return;
                        }
                        if (TextUtils.isEmpty(item.getPenaltyId())) {
                            item.setPenaltyId(doc.getId());
                        }
                        cb.onSuccess(item);
                    } catch (RuntimeException ex) {
                        Log.e(TAG, "Failed to parse penalty " + penaltyId, ex);
                        cb.onError(Constants.ERR_VALIDATION);
                    }
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "getPenaltyById failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    // FIN-06: Impose a new penalty on a student (ADMIN / SUPERVISOR / WARDEN)
    public void imposePenalty(@NonNull Penalty penalty, @NonNull ResultCallback<Void> cb) {
        SessionManager session = SessionManager.getInstance();
        String role = session.getRole();
        boolean canImpose = Constants.ROLE_ADMIN.equals(role)
                || Constants.ROLE_SUPERVISOR.equals(role)
                || Constants.ROLE_WARDEN.equals(role);
        if (!canImpose) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }

        String desc = penalty.getDescription() != null ? penalty.getDescription().trim() : "";
        if (TextUtils.isEmpty(penalty.getStudentId()) || desc.length() < 5) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }
        if (penalty.getAmount() <= 0) {
            cb.onError(Constants.ERR_INVALID_AMOUNT);
            return;
        }

        resolveStudent(penalty.getStudentId().trim(), (resolvedStudentId, studentName) -> {
            DocumentReference ref = db.collection(Constants.COLLECTION_PENALTIES).document();
            penalty.setPenaltyId(ref.getId());
            penalty.setStudentId(resolvedStudentId);
            penalty.setStudentName(studentName);
            penalty.setDescription(desc);
            penalty.setStatus(Constants.STATUS_UNPAID);
            penalty.setWardenId(null);
            penalty.setWardenName(null);
            penalty.setReceiptNo(null);
            penalty.setPaidAt(null);
            if (penalty.getDate() == null) {
                penalty.setDate(Timestamp.now());
            }

            ref.set(penalty)
                    .addOnSuccessListener(unused -> cb.onSuccess(null))
                    .addOnFailureListener(ex -> {
                        Log.e(TAG, "imposePenalty failed", ex);
                        cb.onError(mapFirestoreError(ex));
                    });
        }, cb);
    }

    // FIN-07: Collect penalty payment (ADMIN / WARDEN)
    public void collectPenalty(@NonNull String penaltyId,
                               @NonNull String wardenId,
                               @Nullable String receiptNo,
                               @NonNull ResultCallback<Void> cb) {
        SessionManager session = SessionManager.getInstance();
        String role = session.getRole();
        if (!Constants.ROLE_ADMIN.equals(role) && !Constants.ROLE_WARDEN.equals(role)) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }
        if (TextUtils.isEmpty(penaltyId) || TextUtils.isEmpty(wardenId)) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }

        DocumentReference penaltyRef = db.collection(Constants.COLLECTION_PENALTIES).document(penaltyId.trim());
        penaltyRef.get()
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
                    if (!TextUtils.isEmpty(session.getName())) {
                        updates.put("wardenName", session.getName());
                    }
                    if (!TextUtils.isEmpty(receiptNo)) {
                        updates.put("receiptNo", receiptNo.trim());
                    }
                    updates.put("paidAt", FieldValue.serverTimestamp());

                    penaltyRef.update(updates)
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "collectPenalty update failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "collectPenalty read failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    // FIN-08: Update amount/description or waive unpaid penalty (ADMIN / WARDEN)
    public void updateOrWaivePenalty(@NonNull String penaltyId,
                                     double newAmount,
                                     @NonNull String newStatus,
                                     @NonNull String description,
                                     @NonNull ResultCallback<Void> cb) {
        SessionManager session = SessionManager.getInstance();
        String role = session.getRole();
        if (!Constants.ROLE_ADMIN.equals(role) && !Constants.ROLE_WARDEN.equals(role)) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return;
        }
        String trimmedStatus = newStatus.trim();
        if (!VALID_PENALTY_UPDATE_STATUSES.contains(trimmedStatus)) {
            cb.onError(Constants.ERR_INVALID_STATUS);
            return;
        }
        String trimmedDesc = description.trim();
        if (TextUtils.isEmpty(penaltyId) || trimmedDesc.length() < 5) {
            cb.onError(Constants.ERR_VALIDATION);
            return;
        }
        boolean waiving = Constants.STATUS_WAIVED.equals(trimmedStatus);
        if ((waiving && newAmount < 0) || (!waiving && newAmount <= 0)) {
            cb.onError(Constants.ERR_INVALID_AMOUNT);
            return;
        }

        DocumentReference penaltyRef = db.collection(Constants.COLLECTION_PENALTIES).document(penaltyId.trim());
        penaltyRef.get()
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
                    updates.put("amount", waiving ? 0.0 : newAmount);
                    updates.put("status", trimmedStatus);
                    updates.put("description", trimmedDesc);

                    penaltyRef.update(updates)
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "updateOrWaivePenalty update failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "updateOrWaivePenalty read failed", ex);
                    cb.onError(mapFirestoreError(ex));
                });
    }

    // Resolve student by students/{uid} first, falling back to MSSV (studentId field)
    private void resolveStudent(@NonNull String rawStudentKey,
                                @NonNull StudentResolvedCallback onResolved,
                                @NonNull ResultCallback<?> errorCb) {
        db.collection(Constants.COLLECTION_STUDENTS)
                .document(rawStudentKey)
                .get()
                .addOnSuccessListener(studentDoc -> {
                    if (studentDoc.exists()) {
                        String name = studentDoc.getString("name");
                        onResolved.onResolved(
                                studentDoc.getId(),
                                !TextUtils.isEmpty(name) ? name : studentDoc.getId()
                        );
                        return;
                    }
                    db.collection(Constants.COLLECTION_STUDENTS)
                            .whereEqualTo("studentId", rawStudentKey)
                            .limit(1)
                            .get()
                            .addOnSuccessListener(querySnap -> {
                                if (querySnap.isEmpty()) {
                                    errorCb.onError(Constants.ERR_STUDENT_NOT_FOUND);
                                    return;
                                }
                                DocumentSnapshot matched = querySnap.getDocuments().get(0);
                                String name = matched.getString("name");
                                onResolved.onResolved(
                                        matched.getId(),
                                        !TextUtils.isEmpty(name) ? name : matched.getId()
                                );
                            })
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "Failed to lookup student by MSSV", ex);
                                errorCb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> {
                    Log.e(TAG, "Failed to lookup student " + rawStudentKey, ex);
                    errorCb.onError(mapFirestoreError(ex));
                });
    }

    private boolean isOwnStudentId(@Nullable String studentId, @NonNull SessionManager session) {
        if (TextUtils.isEmpty(studentId)) {
            return false;
        }
        String trimmed = studentId.trim();
        return trimmed.equals(session.getUid()) || trimmed.equals(session.getProfileId());
    }

    private long getStartOfTodayMillis() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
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
