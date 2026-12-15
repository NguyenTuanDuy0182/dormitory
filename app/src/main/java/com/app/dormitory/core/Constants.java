package com.app.dormitory.core;

public final class Constants {

    private Constants() {
    }

    // Firestore Collections (11 core collections + cccd_lookup)
    public static final String COLLECTION_USERS = "users";
    public static final String COLLECTION_CCCD_LOOKUP = "cccd_lookup";
    public static final String COLLECTION_STUDENTS = "students";
    public static final String COLLECTION_ROOMS = "rooms";
    public static final String COLLECTION_VEHICLES = "vehicles";
    public static final String COLLECTION_FEES = "fees";
    public static final String COLLECTION_PENALTIES = "penalties";
    public static final String COLLECTION_FACILITY_APPOINTMENTS = "facility_appointments";
    public static final String COLLECTION_GUEST_ROOM_BOOKINGS = "guest_room_bookings";
    public static final String COLLECTION_COMPLAINTS = "complaints";
    public static final String COLLECTION_STAFF = "staff_members";
    public static final String COLLECTION_HMC_MEMBERS = "hmc_members";

    // Roles (UPPERCASE matching Firestore users/{uid}.role)
    public static final String ROLE_STUDENT = "STUDENT";
    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_SUPERVISOR = "SUPERVISOR";
    public static final String ROLE_WARDEN = "WARDEN";
    public static final String ROLE_MAINTENANCE_STAFF = "MAINTENANCE_STAFF";

    // Auth Error Codes
    // Auth Error Codes (OPS-01 / OPS-03)
    public static final String ERR_INVALID_INPUT = "INVALID_INPUT";
    public static final String ERR_INVALID_CREDENTIALS = "INVALID_CREDENTIALS";
    public static final String ERR_USER_DISABLED = "USER_DISABLED";
    public static final String ERR_PROFILE_NOT_CONFIGURED = "PROFILE_NOT_CONFIGURED";
    public static final String ERR_UNAUTHENTICATED = "UNAUTHENTICATED";
    public static final String ERR_CCCD_ALREADY_IN_USE = "CCCD_ALREADY_IN_USE";
    public static final String ERR_EMAIL_ALREADY_IN_USE = "EMAIL_ALREADY_IN_USE";
    public static final String ERR_WEAK_PASSWORD = "WEAK_PASSWORD";
    public static final String ERR_UNAUTHENTICATED = "UNAUTHENTICATED";
    public static final String ERR_NETWORK = "NETWORK_ERROR";

    // Common Statuses
    public static final String STATUS_PAID = "PAID";
    public static final String STATUS_UNPAID = "UNPAID";
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_PENDING_VERIFY = "PENDING_VERIFY";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_RESOLVED = "RESOLVED";

    // Cloudinary (Unsigned Upload)
    public static final String CLOUDINARY_CLOUD_NAME = "c0csrgzq";
    public static final String CLOUDINARY_UPLOAD_PRESET = "dormitory_unsigned";
}
