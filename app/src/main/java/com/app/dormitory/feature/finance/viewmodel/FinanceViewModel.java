package com.app.dormitory.feature.finance.viewmodel;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.app.dormitory.core.Resource;
import com.app.dormitory.core.ResultCallback;
import com.app.dormitory.feature.finance.data.FinanceRepository;
import com.app.dormitory.model.Fee;
import com.app.dormitory.model.Penalty;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.List;

public class FinanceViewModel extends ViewModel {

    private final FinanceRepository financeRepository;

    private final MutableLiveData<Resource<List<Fee>>> feesState = new MutableLiveData<>();
    private final MutableLiveData<Resource<Fee>> feeDetailState = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> createFeeEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> payFeeEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> collectFeeEvent = new MutableLiveData<>();

    private final MutableLiveData<Resource<List<Penalty>>> penaltiesState = new MutableLiveData<>();
    private final MutableLiveData<Resource<Penalty>> penaltyDetailState = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> imposePenaltyEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> collectPenaltyEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> updatePenaltyEvent = new MutableLiveData<>();

    @Nullable
    private ListenerRegistration feesRegistration;
    @Nullable
    private ListenerRegistration penaltiesRegistration;

    public FinanceViewModel() {
        this.financeRepository = new FinanceRepository();
    }

    public LiveData<Resource<List<Fee>>> getFeesState() {
        return feesState;
    }

    public LiveData<Resource<Fee>> getFeeDetailState() {
        return feeDetailState;
    }

    public LiveData<Resource<Void>> getCreateFeeEvent() {
        return createFeeEvent;
    }

    public LiveData<Resource<Void>> getPayFeeEvent() {
        return payFeeEvent;
    }

    public LiveData<Resource<Void>> getCollectFeeEvent() {
        return collectFeeEvent;
    }

    public LiveData<Resource<List<Penalty>>> getPenaltiesState() {
        return penaltiesState;
    }

    public LiveData<Resource<Penalty>> getPenaltyDetailState() {
        return penaltyDetailState;
    }

    public LiveData<Resource<Void>> getImposePenaltyEvent() {
        return imposePenaltyEvent;
    }

    public LiveData<Resource<Void>> getCollectPenaltyEvent() {
        return collectPenaltyEvent;
    }

    public LiveData<Resource<Void>> getUpdatePenaltyEvent() {
        return updatePenaltyEvent;
    }

    public void loadFees(@Nullable String studentId, @Nullable String status) {
        removeRegistration(feesRegistration);
        feesRegistration = null;
        feesState.setValue(Resource.loading());

        feesRegistration = financeRepository.observeFees(studentId, status, new ResultCallback<List<Fee>>() {
            @Override
            public void onSuccess(@Nullable List<Fee> data) {
                feesState.setValue(Resource.success(data));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                feesState.setValue(Resource.error(errorMessage));
            }
        });
    }

    public void loadFeeDetail(@NonNull String feeId) {
        feeDetailState.setValue(Resource.loading());
        financeRepository.getFeeById(feeId, new ResultCallback<Fee>() {
            @Override
            public void onSuccess(@Nullable Fee data) {
                feeDetailState.setValue(Resource.success(data));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                feeDetailState.setValue(Resource.error(errorMessage));
            }
        });
    }

    public void createFee(@NonNull Fee fee) {
        createFeeEvent.setValue(Resource.loading());
        financeRepository.createFee(fee, new VoidEventCallback(createFeeEvent));
    }

    public void submitPayment(@NonNull String feeId,
                              @NonNull String paymentMethod,
                              @NonNull String transactionRef) {
        payFeeEvent.setValue(Resource.loading());
        financeRepository.submitFeePayment(feeId, paymentMethod, transactionRef, new VoidEventCallback(payFeeEvent));
    }

    public void confirmFeeCollection(@NonNull String feeId,
                                     @NonNull String adminId,
                                     @Nullable String note) {
        collectFeeEvent.setValue(Resource.loading());
        financeRepository.confirmFeeCollection(feeId, adminId, note, new VoidEventCallback(collectFeeEvent));
    }

    public void loadPenalties(@Nullable String studentId, @Nullable String status) {
        removeRegistration(penaltiesRegistration);
        penaltiesRegistration = null;
        penaltiesState.setValue(Resource.loading());

        penaltiesRegistration = financeRepository.observePenalties(studentId, status, new ResultCallback<List<Penalty>>() {
            @Override
            public void onSuccess(@Nullable List<Penalty> data) {
                penaltiesState.setValue(Resource.success(data));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                penaltiesState.setValue(Resource.error(errorMessage));
            }
        });
    }

    public void loadPenaltyDetail(@NonNull String penaltyId) {
        penaltyDetailState.setValue(Resource.loading());
        financeRepository.getPenaltyById(penaltyId, new ResultCallback<Penalty>() {
            @Override
            public void onSuccess(@Nullable Penalty data) {
                penaltyDetailState.setValue(Resource.success(data));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                penaltyDetailState.setValue(Resource.error(errorMessage));
            }
        });
    }

    public void imposePenalty(@NonNull Penalty penalty) {
        imposePenaltyEvent.setValue(Resource.loading());
        financeRepository.imposePenalty(penalty, new VoidEventCallback(imposePenaltyEvent));
    }

    public void collectPenalty(@NonNull String penaltyId,
                               @NonNull String wardenId,
                               @Nullable String receiptNo) {
        collectPenaltyEvent.setValue(Resource.loading());
        financeRepository.collectPenalty(penaltyId, wardenId, receiptNo, new VoidEventCallback(collectPenaltyEvent));
    }

    public void updatePenalty(@NonNull String penaltyId,
                              double newAmount,
                              @NonNull String newStatus,
                              @NonNull String description) {
        updatePenaltyEvent.setValue(Resource.loading());
        financeRepository.updateOrWaivePenalty(
                penaltyId, newAmount, newStatus, description, new VoidEventCallback(updatePenaltyEvent));
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        removeRegistration(feesRegistration);
        removeRegistration(penaltiesRegistration);
        feesRegistration = null;
        penaltiesRegistration = null;
    }

    private void removeRegistration(@Nullable ListenerRegistration reg) {
        if (reg != null) {
            reg.remove();
        }
    }

    private static final class VoidEventCallback implements ResultCallback<Void> {
        private final MutableLiveData<Resource<Void>> target;

        VoidEventCallback(@NonNull MutableLiveData<Resource<Void>> target) {
            this.target = target;
        }

        @Override
        public void onSuccess(@Nullable Void data) {
            target.setValue(Resource.success(null));
        }

        @Override
        public void onError(@NonNull String errorMessage) {
            target.setValue(Resource.error(errorMessage));
        }
    }
}
