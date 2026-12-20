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

    private final FinanceRepository repository = new FinanceRepository();

    private final MutableLiveData<Resource<List<Fee>>> feesState = new MutableLiveData<>();
    private final MutableLiveData<Resource<Fee>> feeDetailState = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> createFeeEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> payFeeEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> collectFeeEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> cancelFeeEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> expireHoldEvent = new MutableLiveData<>();

    private final MutableLiveData<Resource<List<Penalty>>> penaltiesState = new MutableLiveData<>();
    private final MutableLiveData<Resource<Penalty>> penaltyDetailState = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> payPenaltyEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> imposePenaltyEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> collectPenaltyEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> cancelPenaltyEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> updatePenaltyEvent = new MutableLiveData<>();

    @Nullable
    private ListenerRegistration feesListener;
    @Nullable
    private ListenerRegistration penaltiesListener;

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

    public LiveData<Resource<Void>> getCancelFeeEvent() {
        return cancelFeeEvent;
    }

    public LiveData<Resource<Void>> getExpireHoldEvent() {
        return expireHoldEvent;
    }

    public LiveData<Resource<List<Penalty>>> getPenaltiesState() {
        return penaltiesState;
    }

    public LiveData<Resource<Penalty>> getPenaltyDetailState() {
        return penaltyDetailState;
    }

    public LiveData<Resource<Void>> getPayPenaltyEvent() {
        return payPenaltyEvent;
    }

    public LiveData<Resource<Void>> getImposePenaltyEvent() {
        return imposePenaltyEvent;
    }

    public LiveData<Resource<Void>> getCollectPenaltyEvent() {
        return collectPenaltyEvent;
    }

    public LiveData<Resource<Void>> getCancelPenaltyEvent() {
        return cancelPenaltyEvent;
    }

    public LiveData<Resource<Void>> getUpdatePenaltyEvent() {
        return updatePenaltyEvent;
    }

    public void loadFees(@Nullable String studentId, @Nullable String status) {
        if (feesListener != null) {
            feesListener.remove();
            feesListener = null;
        }
        feesState.setValue(Resource.loading());
        feesListener = repository.observeFees(studentId, status, new ResultCallback<List<Fee>>() {
            @Override
            public void onSuccess(List<Fee> data) {
                feesState.postValue(Resource.success(data));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                feesState.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void loadFees(@Nullable List<String> studentIds, @Nullable String status) {
        if (feesListener != null) {
            feesListener.remove();
            feesListener = null;
        }
        feesState.setValue(Resource.loading());
        feesListener = repository.observeFees(studentIds, status, new ResultCallback<List<Fee>>() {
            @Override
            public void onSuccess(List<Fee> data) {
                feesState.postValue(Resource.success(data));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                feesState.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void loadFeeDetail(@NonNull String feeId) {
        feeDetailState.setValue(Resource.loading());
        repository.getFeeById(feeId, new ResultCallback<Fee>() {
            @Override
            public void onSuccess(Fee data) {
                feeDetailState.postValue(Resource.success(data));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                feeDetailState.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void createFee(@NonNull Fee fee) {
        createFeeEvent.setValue(Resource.loading());
        repository.createFee(fee, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                createFeeEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                createFeeEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void submitPayment(@NonNull String feeId,
                              @NonNull String paymentMethod,
                              @NonNull String transactionRef) {
        payFeeEvent.setValue(Resource.loading());
        repository.submitFeePayment(feeId, paymentMethod, transactionRef, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                payFeeEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                payFeeEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void completeFeePayment(@NonNull String feeId,
                                   @NonNull String paymentMethod,
                                   @NonNull String transactionRef) {
        payFeeEvent.setValue(Resource.loading());
        repository.completeFeePayment(feeId, paymentMethod, transactionRef, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                payFeeEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                payFeeEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void confirmFeeCollection(@NonNull String feeId,
                                     @NonNull String adminId,
                                     @Nullable String note) {
        collectFeeEvent.setValue(Resource.loading());
        repository.confirmFeeCollection(feeId, adminId, note, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                collectFeeEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                collectFeeEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void expireRoomHold(@NonNull String feeId) {
        expireHoldEvent.setValue(Resource.loading());
        repository.expireRoomHold(feeId, new ResultCallback<>() {
            @Override
            public void onSuccess(Void data) {
                expireHoldEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                expireHoldEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void cancelFee(@NonNull String feeId) {
        cancelFeeEvent.setValue(Resource.loading());
        repository.cancelFee(feeId, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                cancelFeeEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                cancelFeeEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void cancelPenalty(@NonNull String penaltyId) {
        cancelPenaltyEvent.setValue(Resource.loading());
        repository.cancelPenalty(penaltyId, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                cancelPenaltyEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                cancelPenaltyEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void consumeCancelFeeEvent() {
        cancelFeeEvent.setValue(null);
    }

    public void consumeCancelPenaltyEvent() {
        cancelPenaltyEvent.setValue(null);
    }

    public void consumeExpireHoldEvent() {
        expireHoldEvent.setValue(null);
    }

    public void loadPenalties(@Nullable String studentId, @Nullable String status) {
        if (penaltiesListener != null) {
            penaltiesListener.remove();
            penaltiesListener = null;
        }
        penaltiesState.setValue(Resource.loading());
        penaltiesListener = repository.observePenalties(studentId, status, new ResultCallback<List<Penalty>>() {
            @Override
            public void onSuccess(List<Penalty> data) {
                penaltiesState.postValue(Resource.success(data));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                penaltiesState.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void loadPenalties(@Nullable List<String> studentIds, @Nullable String status) {
        if (penaltiesListener != null) {
            penaltiesListener.remove();
            penaltiesListener = null;
        }
        penaltiesState.setValue(Resource.loading());
        penaltiesListener = repository.observePenalties(studentIds, status, new ResultCallback<List<Penalty>>() {
            @Override
            public void onSuccess(List<Penalty> data) {
                penaltiesState.postValue(Resource.success(data));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                penaltiesState.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void completePenaltyPayment(@NonNull String penaltyId,
                                       @NonNull String paymentMethod,
                                       @NonNull String transactionRef) {
        payPenaltyEvent.setValue(Resource.loading());
        repository.completePenaltyPayment(penaltyId, paymentMethod, transactionRef, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                payPenaltyEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                payPenaltyEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void loadPenaltyDetail(@NonNull String penaltyId) {
        penaltyDetailState.setValue(Resource.loading());
        repository.getPenaltyById(penaltyId, new ResultCallback<Penalty>() {
            @Override
            public void onSuccess(Penalty data) {
                penaltyDetailState.postValue(Resource.success(data));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                penaltyDetailState.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void imposePenalty(@NonNull Penalty penalty) {
        imposePenaltyEvent.setValue(Resource.loading());
        repository.imposePenalty(penalty, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                imposePenaltyEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                imposePenaltyEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void collectPenalty(@NonNull String penaltyId,
                               @NonNull String wardenId,
                               @Nullable String receiptNo) {
        collectPenaltyEvent.setValue(Resource.loading());
        repository.collectPenalty(penaltyId, wardenId, receiptNo, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                collectPenaltyEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                collectPenaltyEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void updatePenalty(@NonNull String penaltyId,
                              double newAmount,
                              @NonNull String newStatus,
                              @NonNull String description) {
        updatePenaltyEvent.setValue(Resource.loading());
        repository.updateOrWaivePenalty(penaltyId, newAmount, newStatus, description, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                updatePenaltyEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                updatePenaltyEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void consumeCreateFeeEvent() {
        createFeeEvent.setValue(null);
    }

    public void consumePayFeeEvent() {
        payFeeEvent.setValue(null);
    }

    public void consumePayPenaltyEvent() {
        payPenaltyEvent.setValue(null);
    }

    public void consumeCollectFeeEvent() {
        collectFeeEvent.setValue(null);
    }

    public void consumeImposePenaltyEvent() {
        imposePenaltyEvent.setValue(null);
    }

    public void consumeCollectPenaltyEvent() {
        collectPenaltyEvent.setValue(null);
    }

    public void consumeUpdatePenaltyEvent() {
        updatePenaltyEvent.setValue(null);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        if (feesListener != null) {
            feesListener.remove();
            feesListener = null;
        }
        if (penaltiesListener != null) {
            penaltiesListener.remove();
            penaltiesListener = null;
        }
    }
}
