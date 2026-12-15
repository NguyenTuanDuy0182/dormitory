package com.app.dormitory.feature.booking.data;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Constants dedicated to the Booking feature (Shared Facility & Guest Room).
 * Shared collection names, roles, and common statuses are referenced from
 * {@link com.app.dormitory.core.Constants}.
 */
public final class BookingConstants {

    private BookingConstants() {
    }

    // Shared Facility Types
    public static final String FACILITY_GYM = "GYM";
    public static final String FACILITY_LAUNDRY = "LAUNDRY";
    public static final String FACILITY_STUDY_HALL = "STUDY_HALL";
    public static final String FACILITY_SPORTS = "SPORTS";

    public static final Set<String> VALID_FACILITY_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    FACILITY_GYM,
                    FACILITY_LAUNDRY,
                    FACILITY_STUDY_HALL,
                    FACILITY_SPORTS
            ))
    );

    // Facility Duration Limits (minutes)
    public static final int MIN_FACILITY_DURATION_MINUTES = 30;
    public static final int MAX_FACILITY_DURATION_MINUTES = 240;

    // Guest Room Duration Limits (days)
    public static final int MIN_GUEST_DURATION_DAYS = 1;
    public static final int MAX_GUEST_DURATION_DAYS = 14;

    // Guest Room & Room Statuses
    public static final String STATUS_ALLOCATED = "ALLOCATED";
    public static final String ROOM_TYPE_GUEST = "GUEST";
    public static final String ROOM_OCCUPANCY_VACANT = "VACANT";
    public static final String ROOM_OCCUPANCY_FULL = "FULL";

    // Firestore Field Names
    public static final String FIELD_STUDENT_ID = "studentId";
    public static final String FIELD_TYPE = "type";
    public static final String FIELD_DATE = "date";
    public static final String FIELD_TIME = "time";
    public static final String FIELD_STATUS = "status";
    public static final String FIELD_SUPERVISOR_ID = "supervisorId";
    public static final String FIELD_REVIEW_REASON = "reviewReason";

    public static final String FIELD_REQUESTER_ID = "requesterId";
    public static final String FIELD_BOOKING_DATE = "bookingDate";
    public static final String FIELD_APPROVAL_STATUS = "approvalStatus";
    public static final String FIELD_ALLOCATED_ROOM_ID = "allocatedRoomId";
    public static final String FIELD_WARDEN_ID = "wardenId";

    public static final String FIELD_ROOM_ID = "roomId";
    public static final String FIELD_OCCUPANCY_STATUS = "occupancyStatus";
    public static final String FIELD_CURRENT_COUNT = "currentCount";
    public static final String FIELD_CAPACITY = "capacity";

    // Booking Error Codes (matching specification BKG-01..BKG-08)
    public static final String ERR_VALIDATION = "VALIDATION_ERROR";
    public static final String ERR_SLOT_CONFLICT = "SLOT_CONFLICT";
    public static final String ERR_INVALID_DURATION = "INVALID_DURATION";
    public static final String ERR_PAST_DATE = "PAST_DATE";
    public static final String ERR_ALREADY_REVIEWED = "ALREADY_REVIEWED";
    public static final String ERR_CANNOT_CANCEL_APPROVED = "CANNOT_CANCEL_APPROVED";
    public static final String ERR_NOT_FOUND = "NOT_FOUND";
    public static final String ERR_INVALID_STATE = "INVALID_STATE";
    public static final String ERR_BOOKING_NOT_APPROVED = "BOOKING_NOT_APPROVED";
    public static final String ERR_GUEST_ROOM_UNAVAILABLE = "GUEST_ROOM_UNAVAILABLE";
    public static final String ERR_PERMISSION_DENIED = "PERMISSION_DENIED";
    public static final String ERR_FAILED_PRECONDITION = "FAILED_PRECONDITION";
}
