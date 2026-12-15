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

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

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

    // FIN-01: Theo doi danh sach hoa don phi realtime
    public ListenerRegistration observeFees(@Nullable String studentId,
                                            @Nullable String status,
                                            @NonNull ResultCallback<List<Fee>> cb) {
        if (Constants.ROLE_STUDENT.equals(SessionManager.getInstance().getRole())
                && !isOwnStudentId(studentId)) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return () -> {
            };
        }

        Query query = firestore.collection(Constants.COLLECTION_FEES)
                .orderBy("dueDate", Query.Direction.ASCENDING);
        if (!TextUtils.isEmpty(studentId)) {
            query = query.whereEqualTo("studentId", studentId.trim());
        }
        if (!TextUtils.isEmpty(status)) {
            query = query.whereEqualTo("status", status.trim().toUpperCase(Locale.ROOT));
        }

        return query.addSnapshotListener((snap, e) -> {
            if (e != null) {
                Log.e(TAG, "observeFees failed", e);
                cb.onError(mapFirestoreError(e));
                return;
            }
            List<Fee> fees = new ArrayList<>();
            if (snap != null) {
                for (DocumentSnapshot doc : snap.getDocuments()) {
                    Fee fee = parseFee(doc);
                    if (fee != null) {
                        fees.add(fee);
                    }
                }
            }
            cb.onSuccess(fees);
        });
    }

    // Doc chi tiet 1 hoa don phi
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
                    cb.onSuccess(fee);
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
        long startOfToday = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        if (TextUtils.isEmpty(fee.getStudentId())
                || fee.getDueDate() == null
                || fee.getDueDate().toDate().getTime() < startOfToday) {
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

                DocumentReference ref = firestore.collection(Constants.COLLECTION_FEES).document();
                fee.setFeeId(ref.getId());
                fee.setStudentId(canonicalId);
                fee.setStudentName(studentName != null ? studentName : "");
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

    // FIN-03: Sinh vien gui xac nhan thanh toan -> PENDING_VERIFY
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

        DocumentReference ref = firestore.collection(Constants.COLLECTION_FEES).document(feeId.trim());
        ref.get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        cb.onError(Constants.ERR_FEE_NOT_FOUND);
                        return;
                    }
                    String status = doc.getString("status");
                    if (Constants.STATUS_PAID.equals(status)) {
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

                    ref.update(updates)
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "confirmFeeCollection failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> cb.onError(mapFirestoreError(ex)));
    }

    // FIN-05: Theo doi danh sach khoan phat realtime
    public ListenerRegistration observePenalties(@Nullable String studentId,
                                                 @Nullable String status,
                                                 @NonNull ResultCallback<List<Penalty>> cb) {
        if (Constants.ROLE_STUDENT.equals(SessionManager.getInstance().getRole())
                && !isOwnStudentId(studentId)) {
            cb.onError(Constants.ERR_PERMISSION_DENIED);
            return () -> {
            };
        }

        Query query = firestore.collection(Constants.COLLECTION_PENALTIES)
                .orderBy("date", Query.Direction.DESCENDING);
        if (!TextUtils.isEmpty(studentId)) {
            query = query.whereEqualTo("studentId", studentId.trim());
        }
        if (!TextUtils.isEmpty(status)) {
            query = query.whereEqualTo("status", status.trim().toUpperCase(Locale.ROOT));
        }

        return query.addSnapshotListener((snap, e) -> {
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
            cb.onSuccess(list);
        });
    }

    // Doc chi tiet 1 khoan phat
    public void getPenaltyById(@NonNull String penaltyId, @NonNull ResultCallback<Penalty> cb) {
        firestore.collection(Constants.COLLECTION_PENALTIES)
                .document(penaltyId)
                .get()
                .addOnSuccessListener(doc -> {
                    Penalty penalty = parsePenalty(doc);
                    if (penalty == null) {
                        cb.onError(Constants.ERR_NOT_FOUND);
                        return;
                    }
                    cb.onSuccess(penalty);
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

        DocumentReference ref = firestore.collection(Constants.COLLECTION_PENALTIES).document(penaltyId.trim());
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
