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
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;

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
    private final Set<String> attemptedFeeSeeds = Collections.synchronizedSet(new HashSet<>());
    private final Set<String> attemptedPenaltySeeds = Collections.synchronizedSet(new HashSet<>());
    private final Set<String> syncedSampleFeeDocs = Collections.synchronizedSet(new HashSet<>());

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

        String seedKey = buildSeedKey(distinctIds);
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
                    if (fee != null) {
                        fees.add(fee);
                    }
                }
            }

            if (fees.isEmpty() && TextUtils.isEmpty(status) && attemptedFeeSeeds.add(seedKey)) {
                seedSampleFeesToFirestore(distinctIds, removed, cb);
                return;
            }

            syncLegacySampleFeesToFirestore(fees);
            FinanceSampleStore.sortFees(fees);
            cb.onSuccess(filterFeesByStatus(fees, status));
        });

        return () -> {
            removed.set(true);
            firestoreReg.remove();
        };
    }

    // Doc chi tiet 1 hoa don phi tu Firestore (bo sung roomId / thong tin SV va chi tiet hoa don mau neu thieu)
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
                            || TextUtils.isEmpty(fee.getStudentName())
                            || fee.getFeeId().startsWith("sample_fee_"));
                    if (!needsStudentLookup) {
                        if (FinanceSampleStore.enrichLegacySampleFee(fee, null)
                                && syncedSampleFeeDocs.add(fee.getFeeId())) {
                            persistUpdatedSampleFee(fee);
                        }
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
                            if (FinanceSampleStore.enrichLegacySampleFee(fee, roomId)
                                    && syncedSampleFeeDocs.add(fee.getFeeId())) {
                                persistUpdatedSampleFee(fee);
                            }
                            cb.onSuccess(fee);
                        }

                        @Override
                        public void onError(@NonNull String errorMessage) {
                            if (FinanceSampleStore.enrichLegacySampleFee(fee, null)
                                    && syncedSampleFeeDocs.add(fee.getFeeId())) {
                                persistUpdatedSampleFee(fee);
                            }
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
                    fee.setBuilding(FinanceSampleStore.inferBuilding(fee.getRoomId()));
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

                    ref.update(updates)
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "completeFeePayment update failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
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

                    ref.update(updates)
                            .addOnSuccessListener(unused -> cb.onSuccess(null))
                            .addOnFailureListener(ex -> {
                                Log.e(TAG, "confirmFeeCollection failed", ex);
                                cb.onError(mapFirestoreError(ex));
                            });
                })
                .addOnFailureListener(ex -> cb.onError(mapFirestoreError(ex)));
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

        String seedKey = buildSeedKey(distinctIds);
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

            if (list.isEmpty() && TextUtils.isEmpty(status) && attemptedPenaltySeeds.add(seedKey)) {
                seedSamplePenaltiesToFirestore(distinctIds, removed, cb);
                return;
            }

            FinanceSampleStore.sortPenalties(list);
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

    // Dong bo chi tiet hoa don thuc te cho cac hoa don mau da co san trong Firestore
    private void syncLegacySampleFeesToFirestore(@NonNull List<Fee> fees) {
        if (fees.isEmpty()) {
            return;
        }
        Set<String> existingIds = new HashSet<>();
        for (Fee fee : fees) {
            if (!TextUtils.isEmpty(fee.getFeeId())) {
                existingIds.add(fee.getFeeId());
            }
        }

        WriteBatch batch = firestore.batch();
        int pendingWrites = 0;
        long now = System.currentTimeMillis();

        for (Fee fee : fees) {
            String feeId = fee.getFeeId();
            if (TextUtils.isEmpty(feeId)) {
                continue;
            }
            if (FinanceSampleStore.enrichLegacySampleFee(fee, null)
                    && syncedSampleFeeDocs.add(feeId)) {
                DocumentReference ref = firestore.collection(Constants.COLLECTION_FEES).document(feeId);
                batch.set(ref, fee, SetOptions.merge());
                batch.update(ref,
                        "dueDate", FieldValue.delete(),
                        "dueNotice", FieldValue.delete(),
                        "collectedNote", FieldValue.delete());
                pendingWrites++;
            }

            if (feeId.startsWith("sample_fee_utility_") && !TextUtils.isEmpty(fee.getStudentId())) {
                String suffix = feeId.substring("sample_fee_utility_".length());
                String electricId = "sample_fee_electric_" + suffix;
                if (!existingIds.contains(electricId) && syncedSampleFeeDocs.add(electricId)) {
                    Fee electricFee = FinanceSampleStore.buildSampleElectricFee(
                            fee.getStudentId(),
                            fee.getStudentName() != null ? fee.getStudentName() : "Sinh viên KTX",
                            fee.getRoomId(),
                            now
                    );
                    electricFee.setFeeId(electricId);
                    DocumentReference elecRef = firestore.collection(Constants.COLLECTION_FEES)
                            .document(electricId);
                    batch.set(elecRef, electricFee);
                    pendingWrites++;
                }
            }
        }

        if (pendingWrites > 0) {
            batch.commit().addOnFailureListener(ex ->
                    Log.w(TAG, "syncLegacySampleFeesToFirestore skipped/failed", ex));
        }
    }

    private void persistUpdatedSampleFee(@NonNull Fee fee) {
        DocumentReference ref = firestore.collection(Constants.COLLECTION_FEES)
                .document(fee.getFeeId());
        WriteBatch batch = firestore.batch();
        batch.set(ref, fee, SetOptions.merge());
        batch.update(ref,
                "dueDate", FieldValue.delete(),
                "dueNotice", FieldValue.delete(),
                "collectedNote", FieldValue.delete());
        batch.commit().addOnFailureListener(ex ->
                Log.w(TAG, "persistUpdatedSampleFee skipped/failed", ex));
    }

    private void seedSampleFeesToFirestore(@NonNull List<String> distinctIds,
                                           @NonNull AtomicBoolean removed,
                                           @NonNull ResultCallback<List<Fee>> cb) {
        resolveTargetStudentForSeed(distinctIds, (studentId, studentName, roomId) -> {
            if (removed.get()) {
                return;
            }
            List<Fee> samples = FinanceSampleStore.buildSampleFees(studentId, studentName, roomId);
            WriteBatch batch = firestore.batch();
            for (Fee fee : samples) {
                DocumentReference ref = firestore.collection(Constants.COLLECTION_FEES)
                        .document(fee.getFeeId());
                batch.set(ref, fee);
            }
            batch.commit()
                    .addOnFailureListener(ex -> {
                        Log.e(TAG, "seedSampleFeesToFirestore failed", ex);
                        if (!removed.get()) {
                            cb.onError(mapFirestoreError(ex));
                        }
                    });
        });
    }

    private void seedSamplePenaltiesToFirestore(@NonNull List<String> distinctIds,
                                                @NonNull AtomicBoolean removed,
                                                @NonNull ResultCallback<List<Penalty>> cb) {
        resolveTargetStudentForSeed(distinctIds, (studentId, studentName, roomId) -> {
            if (removed.get()) {
                return;
            }
            List<Penalty> samples = FinanceSampleStore.buildSamplePenalties(studentId, studentName);
            WriteBatch batch = firestore.batch();
            for (Penalty penalty : samples) {
                DocumentReference ref = firestore.collection(Constants.COLLECTION_PENALTIES)
                        .document(penalty.getPenaltyId());
                batch.set(ref, penalty);
            }
            batch.commit()
                    .addOnFailureListener(ex -> {
                        Log.e(TAG, "seedSamplePenaltiesToFirestore failed", ex);
                        if (!removed.get()) {
                            cb.onError(mapFirestoreError(ex));
                        }
                    });
        });
    }

    private interface SeedTargetConsumer {
        void accept(@NonNull String studentId, @NonNull String studentName, @Nullable String roomId);
    }

    private void resolveTargetStudentForSeed(@NonNull List<String> distinctIds,
                                             @NonNull SeedTargetConsumer consumer) {
        SessionManager session = SessionManager.getInstance();
        if (!distinctIds.isEmpty()) {
            String canonicalId = !TextUtils.isEmpty(session.getProfileId())
                    ? session.getProfileId() : distinctIds.get(0);
            String name = !TextUtils.isEmpty(session.getName())
                    ? session.getName() : "Sinh viên KTX";
            resolveStudent(canonicalId, new ResultCallback<DocumentSnapshot>() {
                @Override
                public void onSuccess(DocumentSnapshot studentDoc) {
                    consumer.accept(canonicalId, name, studentDoc.getString("roomId"));
                }

                @Override
                public void onError(@NonNull String errorMessage) {
                    consumer.accept(canonicalId, name, null);
                }
            });
            return;
        }

        firestore.collection(Constants.COLLECTION_STUDENTS)
                .limit(1)
                .get()
                .addOnSuccessListener(snap -> {
                    String studentId = "22110001";
                    String studentName = "Nguyễn Minh Tuấn";
                    String roomId = null;
                    if (snap != null && !snap.isEmpty()) {
                        DocumentSnapshot doc = snap.getDocuments().get(0);
                        String docStuId = doc.getString("studentId");
                        studentId = !TextUtils.isEmpty(docStuId) ? docStuId : doc.getId();
                        String docName = doc.getString("name");
                        if (!TextUtils.isEmpty(docName)) {
                            studentName = docName;
                        }
                        roomId = doc.getString("roomId");
                    }
                    consumer.accept(studentId, studentName, roomId);
                })
                .addOnFailureListener(ex -> {
                    Log.w(TAG, "Fallback seed target student used", ex);
                    consumer.accept("22110001", "Nguyễn Minh Tuấn", null);
                });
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

    @NonNull
    private String buildSeedKey(@NonNull List<String> distinctIds) {
        return distinctIds.isEmpty() ? "__staff__" : TextUtils.join(",", distinctIds);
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
