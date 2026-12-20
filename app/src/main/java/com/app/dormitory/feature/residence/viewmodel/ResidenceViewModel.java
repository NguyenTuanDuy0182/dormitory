package com.app.dormitory.feature.residence.viewmodel;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.app.dormitory.core.Resource;
import com.app.dormitory.core.ResultCallback;
import com.app.dormitory.feature.residence.data.ResidenceRepository;
import com.app.dormitory.model.Room;
import com.app.dormitory.model.Student;
import com.app.dormitory.model.StudentDetail;
import com.app.dormitory.model.Vehicle;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.List;
import java.util.Map;

public class ResidenceViewModel extends ViewModel {

    private final ResidenceRepository repository = new ResidenceRepository();

    private final MutableLiveData<Resource<List<Student>>> studentsState = new MutableLiveData<>();
    private final MutableLiveData<Resource<List<Student>>> roommatesState = new MutableLiveData<>();
    private final MutableLiveData<String> currentStudentRoomIdState = new MutableLiveData<>();
    private final MutableLiveData<Resource<StudentDetail>> studentDetailState = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> saveStudentEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> updateStudentEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<List<Room>>> roomsState = new MutableLiveData<>();
    private final MutableLiveData<Map<String, List<Long>>> pendingRoomExpirationsState = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> createRoomEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Boolean>> allocateRoomEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<String>> bookRoomEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> vehicleSaveEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<List<Vehicle>>> vehiclesState = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> reviewVehicleEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> deleteVehicleEvent = new MutableLiveData<>();

    @Nullable
    private ListenerRegistration studentsListener;
    @Nullable
    private ListenerRegistration roommatesListener;
    @Nullable
    private ListenerRegistration currentStudentRoomListener;
    @Nullable
    private ListenerRegistration roomsListener;
    @Nullable
    private ListenerRegistration pendingRoomBookingsListener;
    @Nullable
    private ListenerRegistration vehiclesListener;
    private int roomRequest;

    public LiveData<Resource<List<Student>>> getStudentsState() {
        return studentsState;
    }

    public LiveData<Resource<List<Student>>> getRoommatesState() {
        return roommatesState;
    }

    public LiveData<String> getCurrentStudentRoomIdState() {
        return currentStudentRoomIdState;
    }

    public LiveData<Resource<StudentDetail>> getStudentDetailState() {
        return studentDetailState;
    }

    public LiveData<Resource<Void>> getSaveStudentEvent() {
        return saveStudentEvent;
    }

    public LiveData<Resource<Void>> getUpdateStudentEvent() {
        return updateStudentEvent;
    }

    public LiveData<Resource<List<Room>>> getRoomsState() {
        return roomsState;
    }

    public LiveData<Map<String, List<Long>>> getPendingRoomExpirationsState() {
        return pendingRoomExpirationsState;
    }

    public LiveData<Resource<Void>> getCreateRoomEvent() {
        return createRoomEvent;
    }

    public LiveData<Resource<Boolean>> getAllocateRoomEvent() {
        return allocateRoomEvent;
    }

    public LiveData<Resource<String>> getBookRoomEvent() {
        return bookRoomEvent;
    }

    public LiveData<Resource<Void>> getVehicleSaveEvent() {
        return vehicleSaveEvent;
    }

    public LiveData<Resource<List<Vehicle>>> getVehiclesState() {
        return vehiclesState;
    }

    public LiveData<Resource<Void>> getReviewVehicleEvent() {
        return reviewVehicleEvent;
    }

    public LiveData<Resource<Void>> getDeleteVehicleEvent() {
        return deleteVehicleEvent;
    }

    public void loadStudents(@Nullable String roomId, @Nullable String keyword) {
        if (studentsListener != null) {
            studentsListener.remove();
            studentsListener = null;
        }
        studentsState.setValue(Resource.loading());
        studentsListener = repository.observeStudents(roomId, keyword, new ResultCallback<List<Student>>() {
            @Override
            public void onSuccess(List<Student> data) {
                studentsState.postValue(Resource.success(data));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                studentsState.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void observeCurrentStudentRoomId(@NonNull String uid) {
        stopCurrentStudentRoomId();
        currentStudentRoomListener = repository.observeCurrentStudentRoomId(uid, new ResultCallback<>() {
            @Override
            public void onSuccess(@Nullable String roomId) {
                currentStudentRoomIdState.postValue(roomId);
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                // Keep last known room state on transient listener errors
            }
        });
    }

    public void stopCurrentStudentRoomId() {
        if (currentStudentRoomListener != null) {
            currentStudentRoomListener.remove();
            currentStudentRoomListener = null;
        }
    }

    public void loadRoommates(@NonNull String roomId) {
        stopRoommates();
        roommatesState.setValue(Resource.loading());
        roommatesListener = repository.observeRoommates(roomId, new ResultCallback<>() {
            @Override
            public void onSuccess(List<Student> data) {
                roommatesState.postValue(Resource.success(data));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                roommatesState.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void stopRoommates() {
        if (roommatesListener != null) {
            roommatesListener.remove();
            roommatesListener = null;
        }
    }

    public void createStudent(@NonNull Student student) {
        saveStudentEvent.setValue(Resource.loading());
        repository.createStudent(student, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                saveStudentEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                saveStudentEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void loadStudentDetail(@NonNull String studentId) {
        studentDetailState.setValue(Resource.loading());
        repository.getStudentDetail(studentId, new ResultCallback<StudentDetail>() {
            @Override
            public void onSuccess(StudentDetail data) {
                studentDetailState.postValue(Resource.success(data));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                studentDetailState.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void updateStudent(@NonNull String studentId, @NonNull Map<String, Object> fields) {
        updateStudentEvent.setValue(Resource.loading());
        repository.updateStudent(studentId, fields, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                updateStudentEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                updateStudentEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void loadRooms(@Nullable String wing, @Nullable String type, boolean availableOnly) {
        stopRooms();
        int request = roomRequest;
        roomsState.setValue(Resource.loading());
        roomsListener = repository.observeRooms(wing, type, availableOnly, new ResultCallback<List<Room>>() {
            @Override
            public void onSuccess(List<Room> data) {
                if (request == roomRequest) {
                    roomsState.setValue(Resource.success(data));
                }
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                if (request == roomRequest) {
                    roomsState.setValue(Resource.error(errorMessage));
                }
            }
        });
    }

    public void loadPendingRoomBookingCounts() {
        stopPendingRoomBookingCounts();
        pendingRoomBookingsListener = repository.observePendingRoomBookingExpirations(
                new ResultCallback<>() {
                    @Override
                    public void onSuccess(Map<String, List<Long>> data) {
                        pendingRoomExpirationsState.postValue(data);
                    }

                    @Override
                    public void onError(@NonNull String errorMessage) {
                        // Fallback gracefully
                    }
                });
    }

    public void stopPendingRoomBookingCounts() {
        if (pendingRoomBookingsListener != null) {
            pendingRoomBookingsListener.remove();
            pendingRoomBookingsListener = null;
        }
    }

    public void createRoom(@NonNull Room room) {
        createRoomEvent.setValue(Resource.loading());
        repository.createRoom(room, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                createRoomEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                createRoomEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void allocateRoom(@NonNull String studentId, @NonNull String newRoomId) {
        allocateRoomEvent.setValue(Resource.loading());
        repository.allocateRoom(studentId, newRoomId, new ResultCallback<>() {
            @Override
            public void onSuccess(Boolean createdPendingInvoice) {
                allocateRoomEvent.postValue(Resource.success(createdPendingInvoice));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                allocateRoomEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void bookRoomForCurrentStudent(@NonNull String roomId) {
        bookRoomEvent.setValue(Resource.loading());
        repository.bookRoomForCurrentStudent(roomId, new ResultCallback<String>() {
            @Override
            public void onSuccess(String feeId) {
                bookRoomEvent.postValue(Resource.success(feeId));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                bookRoomEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void saveVehicle(@NonNull String studentId, @NonNull Vehicle vehicle) {
        vehicleSaveEvent.setValue(Resource.loading());
        repository.upsertVehicle(studentId, vehicle, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                vehicleSaveEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                vehicleSaveEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void loadVehicles(@Nullable List<String> studentIds, @Nullable String statusFilter) {
        if (vehiclesListener != null) {
            vehiclesListener.remove();
            vehiclesListener = null;
        }
        vehiclesState.setValue(Resource.loading());
        vehiclesListener = repository.observeVehicles(studentIds, statusFilter, new ResultCallback<List<Vehicle>>() {
            @Override
            public void onSuccess(List<Vehicle> data) {
                vehiclesState.postValue(Resource.success(data));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                vehiclesState.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void addVehicle(@NonNull String studentId, @NonNull Vehicle vehicle) {
        vehicleSaveEvent.setValue(Resource.loading());
        repository.addVehicle(studentId, vehicle, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                vehicleSaveEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                vehicleSaveEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void reviewVehicle(@NonNull String vehicleId,
                              @NonNull String decision,
                              @Nullable String note) {
        reviewVehicleEvent.setValue(Resource.loading());
        repository.reviewVehicle(vehicleId, decision, note, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                reviewVehicleEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                reviewVehicleEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void deleteVehicle(@NonNull String vehicleId) {
        deleteVehicleEvent.setValue(Resource.loading());
        repository.deleteVehicle(vehicleId, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                deleteVehicleEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                deleteVehicleEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void consumeReviewVehicleEvent() {
        reviewVehicleEvent.setValue(null);
    }

    public void consumeDeleteVehicleEvent() {
        deleteVehicleEvent.setValue(null);
    }

    public void consumeSaveStudentEvent() {
        saveStudentEvent.setValue(null);
    }

    public void consumeUpdateStudentEvent() {
        updateStudentEvent.setValue(null);
    }

    public void consumeCreateRoomEvent() {
        createRoomEvent.setValue(null);
    }

    public void consumeAllocateRoomEvent() {
        allocateRoomEvent.setValue(null);
    }

    public void consumeBookRoomEvent() {
        bookRoomEvent.setValue(null);
    }

    public void consumeVehicleSaveEvent() {
        vehicleSaveEvent.setValue(null);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        if (studentsListener != null) {
            studentsListener.remove();
            studentsListener = null;
        }
        stopCurrentStudentRoomId();
        stopRoommates();
        stopRooms();
        stopPendingRoomBookingCounts();
        if (vehiclesListener != null) {
            vehiclesListener.remove();
            vehiclesListener = null;
        }
    }

    public void stopRooms() {
        roomRequest++;
        if (roomsListener != null) {
            roomsListener.remove();
            roomsListener = null;
        }
    }
}
