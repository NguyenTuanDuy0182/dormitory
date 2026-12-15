package com.app.dormitory.feature.ops.viewmodel;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.app.dormitory.core.Constants;
import com.app.dormitory.core.Resource;
import com.app.dormitory.core.ResultCallback;
import com.app.dormitory.feature.ops.data.OpsRepository;
import com.app.dormitory.model.Complaint;
import com.app.dormitory.model.StaffMember;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.List;

public class OpsViewModel extends ViewModel {

    private final OpsRepository opsRepository;

    private final MutableLiveData<Resource<List<Complaint>>> complaintsState = new MutableLiveData<>();
    private final MutableLiveData<Resource<Complaint>> complaintDetailState = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> raiseComplaintEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> updateComplaintEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<List<StaffMember>>> staffListState = new MutableLiveData<>();
    private final MutableLiveData<Resource<List<StaffMember>>> maintenanceListState = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> createStaffEvent = new MutableLiveData<>();

    @Nullable
    private ListenerRegistration complaintsRegistration;
    @Nullable
    private ListenerRegistration staffRegistration;
    @Nullable
    private ListenerRegistration maintenanceRegistration;

    public OpsViewModel() {
        this.opsRepository = new OpsRepository();
    }

    public LiveData<Resource<List<Complaint>>> getComplaintsState() {
        return complaintsState;
    }

    public LiveData<Resource<Complaint>> getComplaintDetailState() {
        return complaintDetailState;
    }

    public LiveData<Resource<Void>> getRaiseComplaintEvent() {
        return raiseComplaintEvent;
    }

    public LiveData<Resource<Void>> getUpdateComplaintEvent() {
        return updateComplaintEvent;
    }

    public LiveData<Resource<List<StaffMember>>> getStaffListState() {
        return staffListState;
    }

    public LiveData<Resource<List<StaffMember>>> getMaintenanceListState() {
        return maintenanceListState;
    }

    public LiveData<Resource<Void>> getCreateStaffEvent() {
        return createStaffEvent;
    }

    public void loadComplaints(@Nullable String studentId, @Nullable String staffMemberId,
                               @Nullable String status) {
        removeRegistration(complaintsRegistration);
        complaintsRegistration = null;
        complaintsState.setValue(Resource.loading());

        complaintsRegistration = opsRepository.observeComplaints(
                studentId, staffMemberId, status, new ResultCallback<List<Complaint>>() {
                    @Override
                    public void onSuccess(@Nullable List<Complaint> data) {
                        complaintsState.setValue(Resource.success(data));
                    }

                    @Override
                    public void onError(@NonNull String errorMessage) {
                        complaintsState.setValue(Resource.error(errorMessage));
                    }
                });
    }

    public void loadComplaintDetail(@NonNull String complaintId) {
        complaintDetailState.setValue(Resource.loading());
        opsRepository.getComplaintById(complaintId, new ResultCallback<Complaint>() {
            @Override
            public void onSuccess(@Nullable Complaint data) {
                complaintDetailState.setValue(Resource.success(data));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                complaintDetailState.setValue(Resource.error(errorMessage));
            }
        });
    }

    public void raiseComplaint(@NonNull Complaint complaint, @Nullable byte[] evidenceBytes) {
        raiseComplaintEvent.setValue(Resource.loading());
        opsRepository.raiseComplaint(complaint, evidenceBytes, new ResultCallback<Void>() {
            @Override
            public void onSuccess(@Nullable Void data) {
                raiseComplaintEvent.setValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                raiseComplaintEvent.setValue(Resource.error(errorMessage));
            }
        });
    }

    public void updateComplaint(@NonNull String complaintId, @Nullable String staffMemberId,
                                @NonNull String newStatus, @Nullable String resolutionNote) {
        updateComplaintEvent.setValue(Resource.loading());
        opsRepository.assignOrUpdateComplaint(
                complaintId, staffMemberId, newStatus, resolutionNote, new ResultCallback<Void>() {
                    @Override
                    public void onSuccess(@Nullable Void data) {
                        updateComplaintEvent.setValue(Resource.success(null));
                    }

                    @Override
                    public void onError(@NonNull String errorMessage) {
                        updateComplaintEvent.setValue(Resource.error(errorMessage));
                    }
                });
    }

    public void loadStaffOrHmc(@NonNull String roleFilter, @Nullable String dormitoryOrWing) {
        removeRegistration(staffRegistration);
        staffRegistration = null;
        staffListState.setValue(Resource.loading());

        staffRegistration = opsRepository.observeStaffOrHmc(
                roleFilter, dormitoryOrWing, new ResultCallback<List<StaffMember>>() {
                    @Override
                    public void onSuccess(@Nullable List<StaffMember> data) {
                        staffListState.setValue(Resource.success(data));
                    }

                    @Override
                    public void onError(@NonNull String errorMessage) {
                        staffListState.setValue(Resource.error(errorMessage));
                    }
                });
    }

    public void loadMaintenanceStaff() {
        removeRegistration(maintenanceRegistration);
        maintenanceRegistration = null;
        maintenanceListState.setValue(Resource.loading());

        maintenanceRegistration = opsRepository.observeStaffOrHmc(
                Constants.ROLE_MAINTENANCE, null, new ResultCallback<List<StaffMember>>() {
                    @Override
                    public void onSuccess(@Nullable List<StaffMember> data) {
                        maintenanceListState.setValue(Resource.success(data));
                    }

                    @Override
                    public void onError(@NonNull String errorMessage) {
                        maintenanceListState.setValue(Resource.error(errorMessage));
                    }
                });
    }

    public void createStaffOrHmc(@NonNull String targetRole, @NonNull StaffMember member) {
        createStaffEvent.setValue(Resource.loading());
        opsRepository.createStaffOrHmc(targetRole, member, new ResultCallback<Void>() {
            @Override
            public void onSuccess(@Nullable Void data) {
                createStaffEvent.setValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                createStaffEvent.setValue(Resource.error(errorMessage));
            }
        });
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        removeRegistration(complaintsRegistration);
        removeRegistration(staffRegistration);
        removeRegistration(maintenanceRegistration);
        complaintsRegistration = null;
        staffRegistration = null;
        maintenanceRegistration = null;
    }

    private void removeRegistration(@Nullable ListenerRegistration reg) {
        if (reg != null) {
            reg.remove();
        }
    }
}
