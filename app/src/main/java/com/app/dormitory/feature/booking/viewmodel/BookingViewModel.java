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
import com.google.firebase.firestore.ListenerRegistration;

import java.util.Collections;
import java.util.List;

/**
 * ViewModel for Member 3 (Shared Facility & Guest Room Booking).
 * Manages LiveData states for BKG-01..BKG-08 and cleans up Firestore listeners in onCleared().
 */
public class BookingViewModel extends ViewModel {

    private final BookingRepository bookingRepository;

    private final MutableLiveData<Resource<List<FacilityAppointment>>> facilitiesState = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> bookFacilityEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> reviewFacilityEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> cancelFacilityEvent = new MutableLiveData<>();

    private final MutableLiveData<Resource<List<GuestRoomBooking>>> guestBookingsState = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> bookGuestRoomEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> reviewGuestEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<Void>> allocateGuestEvent = new MutableLiveData<>();
    private final MutableLiveData<Resource<List<String>>> vacantGuestRoomsState = new MutableLiveData<>();

    @Nullable
    private ListenerRegistration facilitiesRegistration;
    @Nullable
    private ListenerRegistration guestBookingsRegistration;

    public BookingViewModel() {
        this(new BookingRepository());
    }

    BookingViewModel(@NonNull BookingRepository bookingRepository) {
        this.bookingRepository = bookingRepository;
    }

    public LiveData<Resource<List<FacilityAppointment>>> getFacilitiesState() {
        return facilitiesState;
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

    public LiveData<Resource<Void>> getBookGuestRoomEvent() {
        return bookGuestRoomEvent;
    }

    public LiveData<Resource<Void>> getReviewGuestEvent() {
        return reviewGuestEvent;
    }

    public LiveData<Resource<Void>> getAllocateGuestEvent() {
        return allocateGuestEvent;
    }

    public LiveData<Resource<List<String>>> getVacantGuestRoomsState() {
        return vacantGuestRoomsState;
    }

    // BKG-01: Observe shared facility appointments in real time
    public void loadFacilities(
            @Nullable String type,
            @Nullable String date,
            @Nullable String studentId
    ) {
        stopObservingFacilities();
        facilitiesState.setValue(Resource.loading());
        facilitiesRegistration = bookingRepository.observeFacilities(
                type,
                date,
                studentId,
                new ResultCallback<List<FacilityAppointment>>() {
                    @Override
                    public void onSuccess(@Nullable List<FacilityAppointment> data) {
                        facilitiesState.setValue(Resource.success(
                                data != null ? data : Collections.emptyList()
                        ));
                    }

                    @Override
                    public void onError(@NonNull String errorMessage) {
                        facilitiesState.setValue(Resource.error(errorMessage));
                    }
                }
        );
    }

    // BKG-02: Request a new shared facility appointment
    public void requestFacility(@NonNull FacilityAppointment appointment) {
        bookFacilityEvent.setValue(Resource.loading());
        bookingRepository.requestFacility(appointment, createVoidCallback(bookFacilityEvent));
    }

    // BKG-03: Approve or reject a shared facility appointment
    public void reviewFacility(
            @NonNull String appointmentId,
            @NonNull String supervisorId,
            @NonNull String decision,
            @Nullable String reason
    ) {
        reviewFacilityEvent.setValue(Resource.loading());
        bookingRepository.reviewFacility(
                appointmentId,
                supervisorId,
                decision,
                reason,
                createVoidCallback(reviewFacilityEvent)
        );
    }

    // BKG-04: Cancel a facility appointment
    public void cancelFacility(@NonNull String appointmentId) {
        cancelFacilityEvent.setValue(Resource.loading());
        bookingRepository.cancelFacility(appointmentId, createVoidCallback(cancelFacilityEvent));
    }

    // BKG-05: Observe guest room bookings in real time
    public void loadGuestBookings(
            @Nullable String approvalStatus,
            @Nullable String requesterId
    ) {
        stopObservingGuestBookings();
        guestBookingsState.setValue(Resource.loading());
        guestBookingsRegistration = bookingRepository.observeGuestBookings(
                approvalStatus,
                requesterId,
                new ResultCallback<List<GuestRoomBooking>>() {
                    @Override
                    public void onSuccess(@Nullable List<GuestRoomBooking> data) {
                        guestBookingsState.setValue(Resource.success(
                                data != null ? data : Collections.emptyList()
                        ));
                    }

                    @Override
                    public void onError(@NonNull String errorMessage) {
                        guestBookingsState.setValue(Resource.error(errorMessage));
                    }
                }
        );
    }

    // BKG-06: Request a guest room booking
    public void requestGuestRoom(@NonNull GuestRoomBooking booking) {
        bookGuestRoomEvent.setValue(Resource.loading());
        bookingRepository.requestGuestRoom(booking, createVoidCallback(bookGuestRoomEvent));
    }

    // BKG-07: Approve or reject a guest room booking
    public void reviewGuestBooking(
            @NonNull String bookingId,
            @NonNull String wardenId,
            @NonNull String decision
    ) {
        reviewGuestEvent.setValue(Resource.loading());
        bookingRepository.reviewGuestBooking(
                bookingId,
                wardenId,
                decision,
                createVoidCallback(reviewGuestEvent)
        );
    }

    // BKG-08: Atomically allocate a vacant guest room to an approved booking
    public void allocateGuestRoom(@NonNull String bookingId, @NonNull String roomId) {
        allocateGuestEvent.setValue(Resource.loading());
        bookingRepository.allocateGuestRoom(bookingId, roomId, createVoidCallback(allocateGuestEvent));
    }

    // Helper for Guest Room allocation dialog
    public void loadVacantGuestRooms() {
        vacantGuestRoomsState.setValue(Resource.loading());
        bookingRepository.loadVacantGuestRoomIds(new ResultCallback<List<String>>() {
            @Override
            public void onSuccess(@Nullable List<String> data) {
                vacantGuestRoomsState.setValue(Resource.success(
                        data != null ? data : Collections.emptyList()
                ));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                vacantGuestRoomsState.setValue(Resource.error(errorMessage));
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

    public void stopObservingFacilities() {
        if (facilitiesRegistration != null) {
            facilitiesRegistration.remove();
            facilitiesRegistration = null;
        }
    }

    public void stopObservingGuestBookings() {
        if (guestBookingsRegistration != null) {
            guestBookingsRegistration.remove();
            guestBookingsRegistration = null;
        }
    }

    @Override
    protected void onCleared() {
        stopObservingFacilities();
        stopObservingGuestBookings();
        super.onCleared();
    }

    @NonNull
    private ResultCallback<Void> createVoidCallback(@NonNull MutableLiveData<Resource<Void>> target) {
        return new ResultCallback<Void>() {
            @Override
            public void onSuccess(@Nullable Void data) {
                target.setValue(Resource.success(null));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                target.setValue(Resource.error(errorMessage));
            }
        };
    }
}
