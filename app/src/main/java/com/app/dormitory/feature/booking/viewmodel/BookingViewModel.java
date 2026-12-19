package com.app.dormitory.feature.booking.viewmodel;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.app.dormitory.core.Resource;
import com.app.dormitory.core.ResultCallback;
import com.app.dormitory.feature.booking.data.BookingRepository;
import com.app.dormitory.model.FacilityAppointment;
import com.app.dormitory.model.GuestRoomBooking;
import com.app.dormitory.model.Room;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.List;

public class BookingViewModel extends ViewModel {

    private final BookingRepository repository = new BookingRepository();

    private final MutableLiveData<Resource<List<FacilityAppointment>>> facilitiesState = new MutableLiveData<>();
    private final MutableLiveData<Resource<List<FacilityAppointment>>> pendingFacilitiesState = new MutableLiveData<>();
    private final MutableLiveData<Resource<FacilityAppointment>> facilityDetailState = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> bookFacilityEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> reviewFacilityEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> cancelFacilityEvent = new MutableLiveData<>();

    private final MutableLiveData<Resource<List<GuestRoomBooking>>> guestBookingsState = new MutableLiveData<>();
    private final MutableLiveData<Resource<GuestRoomBooking>> guestBookingDetailState = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> bookGuestRoomEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> reviewGuestEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> allocateGuestEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<List<Room>>> vacantGuestRoomsState = new MutableLiveData<>();

    @Nullable
    private ListenerRegistration facilitiesListener;
    @Nullable
    private ListenerRegistration pendingFacilitiesListener;
    @Nullable
    private ListenerRegistration facilityDetailListener;
    @Nullable
    private ListenerRegistration guestBookingsListener;
    @Nullable
    private ListenerRegistration guestBookingDetailListener;
    @Nullable
    private ListenerRegistration vacantGuestRoomsListener;

    public LiveData<Resource<List<FacilityAppointment>>> getFacilitiesState() {
        return facilitiesState;
    }

    public LiveData<Resource<List<FacilityAppointment>>> getPendingFacilitiesState() {
        return pendingFacilitiesState;
    }

    public LiveData<Resource<FacilityAppointment>> getFacilityDetailState() {
        return facilityDetailState;
    }

    public LiveData<Resource<Void>> getBookFacilityEvent() {
        return bookFacilityEvent;
    }

    public LiveData<Resource<Void>> getReviewFacilityEvent() {
        return reviewFacilityEvent;
    }

    public LiveData<Resource<Void>> getCancelFacilityEvent() {
        return cancelFacilityEvent;
    }

    public LiveData<Resource<List<GuestRoomBooking>>> getGuestBookingsState() {
        return guestBookingsState;
    }

    public LiveData<Resource<GuestRoomBooking>> getGuestBookingDetailState() {
        return guestBookingDetailState;
    }

    public LiveData<Resource<Void>> getBookGuestRoomEvent() {
        return bookGuestRoomEvent;
    }

    public LiveData<Resource<Void>> getReviewGuestEvent() {
        return reviewGuestEvent;
    }

    public LiveData<Resource<Void>> getAllocateGuestEvent() {
        return allocateGuestEvent;
    }

    public LiveData<Resource<List<Room>>> getVacantGuestRoomsState() {
        return vacantGuestRoomsState;
    }

    public void loadFacilities(@Nullable String type, @Nullable String date, @Nullable String studentId) {
        if (facilitiesListener != null) {
            facilitiesListener.remove();
            facilitiesListener = null;
        }
        facilitiesState.setValue(Resource.loading());
        facilitiesListener = repository.observeFacilities(type, date, studentId,
                new ResultCallback<List<FacilityAppointment>>() {
                    @Override
                    public void onSuccess(List<FacilityAppointment> data) {
                        facilitiesState.postValue(Resource.success(data));
                    }

                    @Override
                    public void onError(@NonNull String errorMessage) {
                        facilitiesState.postValue(Resource.error(errorMessage));
                    }
                });
    }

    public void loadPendingFacilities() {
        if (pendingFacilitiesListener != null) {
            pendingFacilitiesListener.remove();
            pendingFacilitiesListener = null;
        }
        pendingFacilitiesState.setValue(Resource.loading());
        pendingFacilitiesListener = repository.observePendingFacilities(
                new ResultCallback<List<FacilityAppointment>>() {
                    @Override
                    public void onSuccess(List<FacilityAppointment> data) {
                        pendingFacilitiesState.postValue(Resource.success(data));
                    }

                    @Override
                    public void onError(@NonNull String errorMessage) {
                        pendingFacilitiesState.postValue(Resource.error(errorMessage));
                    }
                });
    }

    public void loadFacilityDetail(@NonNull String appointmentId) {
        if (facilityDetailListener != null) {
            facilityDetailListener.remove();
            facilityDetailListener = null;
        }
        facilityDetailState.setValue(Resource.loading());
        facilityDetailListener = repository.observeFacilityById(appointmentId,
                new ResultCallback<FacilityAppointment>() {
                    @Override
                    public void onSuccess(FacilityAppointment data) {
                        facilityDetailState.postValue(Resource.success(data));
                    }

                    @Override
                    public void onError(@NonNull String errorMessage) {
                        facilityDetailState.postValue(Resource.error(errorMessage));
                    }
                });
    }

    public void requestFacility(@NonNull FacilityAppointment appt) {
        bookFacilityEvent.setValue(Resource.loading());
        repository.requestFacility(appt, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                bookFacilityEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                bookFacilityEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void reviewFacility(@NonNull String appointmentId,
                               @NonNull String supervisorId,
                               @NonNull String decision,
                               @Nullable String reason) {
        reviewFacilityEvent.setValue(Resource.loading());
        repository.reviewFacility(appointmentId, supervisorId, decision, reason, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                reviewFacilityEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                reviewFacilityEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void cancelFacility(@NonNull String appointmentId) {
        cancelFacilityEvent.setValue(Resource.loading());
        repository.cancelFacility(appointmentId, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                cancelFacilityEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                cancelFacilityEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void loadGuestBookings(@Nullable String approvalStatus, @Nullable String requesterId) {
        if (guestBookingsListener != null) {
            guestBookingsListener.remove();
            guestBookingsListener = null;
        }
        guestBookingsState.setValue(Resource.loading());
        guestBookingsListener = repository.observeGuestBookings(approvalStatus, requesterId,
                new ResultCallback<List<GuestRoomBooking>>() {
                    @Override
                    public void onSuccess(List<GuestRoomBooking> data) {
                        guestBookingsState.postValue(Resource.success(data));
                    }

                    @Override
                    public void onError(@NonNull String errorMessage) {
                        guestBookingsState.postValue(Resource.error(errorMessage));
                    }
                });
    }

    public void loadGuestBookingDetail(@NonNull String bookingId) {
        if (guestBookingDetailListener != null) {
            guestBookingDetailListener.remove();
            guestBookingDetailListener = null;
        }
        guestBookingDetailState.setValue(Resource.loading());
        guestBookingDetailListener = repository.observeGuestBookingById(bookingId,
                new ResultCallback<GuestRoomBooking>() {
                    @Override
                    public void onSuccess(GuestRoomBooking data) {
                        guestBookingDetailState.postValue(Resource.success(data));
                    }

                    @Override
                    public void onError(@NonNull String errorMessage) {
                        guestBookingDetailState.postValue(Resource.error(errorMessage));
                    }
                });
    }

    public void requestGuestRoom(@NonNull GuestRoomBooking booking) {
        bookGuestRoomEvent.setValue(Resource.loading());
        repository.requestGuestRoom(booking, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                bookGuestRoomEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                bookGuestRoomEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void reviewGuestBooking(@NonNull String bookingId,
                                   @NonNull String wardenId,
                                   @NonNull String decision) {
        reviewGuestEvent.setValue(Resource.loading());
        repository.reviewGuestBooking(bookingId, wardenId, decision, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                reviewGuestEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                reviewGuestEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void allocateGuestRoom(@NonNull String bookingId, @NonNull String roomId) {
        allocateGuestEvent.setValue(Resource.loading());
        repository.allocateGuestRoom(bookingId, roomId, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                allocateGuestEvent.postValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                allocateGuestEvent.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void loadVacantGuestRooms() {
        if (vacantGuestRoomsListener != null) {
            vacantGuestRoomsListener.remove();
            vacantGuestRoomsListener = null;
        }
        vacantGuestRoomsState.setValue(Resource.loading());
        vacantGuestRoomsListener = repository.observeVacantGuestRooms(new ResultCallback<List<Room>>() {
            @Override
            public void onSuccess(List<Room> data) {
                vacantGuestRoomsState.postValue(Resource.success(data));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                vacantGuestRoomsState.postValue(Resource.error(errorMessage));
            }
        });
    }

    public void consumeBookFacilityEvent() {
        bookFacilityEvent.setValue(null);
    }

    public void consumeReviewFacilityEvent() {
        reviewFacilityEvent.setValue(null);
    }

    public void consumeCancelFacilityEvent() {
        cancelFacilityEvent.setValue(null);
    }

    public void consumeBookGuestRoomEvent() {
        bookGuestRoomEvent.setValue(null);
    }

    public void consumeReviewGuestEvent() {
        reviewGuestEvent.setValue(null);
    }

    public void consumeAllocateGuestEvent() {
        allocateGuestEvent.setValue(null);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        if (facilitiesListener != null) {
            facilitiesListener.remove();
            facilitiesListener = null;
        }
        if (pendingFacilitiesListener != null) {
            pendingFacilitiesListener.remove();
            pendingFacilitiesListener = null;
        }
        if (facilityDetailListener != null) {
            facilityDetailListener.remove();
            facilityDetailListener = null;
        }
        if (guestBookingsListener != null) {
            guestBookingsListener.remove();
            guestBookingsListener = null;
        }
        if (guestBookingDetailListener != null) {
            guestBookingDetailListener.remove();
            guestBookingDetailListener = null;
        }
        if (vacantGuestRoomsListener != null) {
            vacantGuestRoomsListener.remove();
            vacantGuestRoomsListener = null;
        }
    }
}
