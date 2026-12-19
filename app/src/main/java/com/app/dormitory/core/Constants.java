package com.app.dormitory.core;

public final class Constants {

    private Constants() {
    }

    // Firestore Database ID: use "(default)" for default DB, or set a named DB e.g. "dormitory"
    public static final String FIRESTORE_DATABASE_ID = "(default)";

    // Firestore Collections (11 core collections + cccd_lookup)
    public static final String COLLECTION_USERS = "users";
    public static final String COLLECTION_CCCD_LOOKUP = "cccd_lookup";
    public static final String COLLECTION_STUDENTS = "students";
    public static final String COLLECTION_ROOMS = "rooms";
    public static final String COLLECTION_VEHICLES = "vehicles";
    public static final String COLLECTION_FEES = "fees";
    public static final String COLLECTION_PENALTIES = "penalties";
    public static final String COLLECTION_SHARED_FACILITIES = "shared_facilities";
    public static final String COLLECTION_GUEST_ROOMS = "guest_rooms";
    public static final String COLLECTION_COMPLAINTS = "complaints";
    public static final String COLLECTION_STAFF = "staff";
    public static final String COLLECTION_HMC_MEMBERS = "hmc_members";

    // Roles (UPPERCASE matching Firestore users/{uid}.role & staff.role)
    public static final String ROLE_STUDENT = "STUDENT";
    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_SUPERVISOR = "SUPERVISOR";
    public static final String ROLE_WARDEN = "WARDEN";
    public static final String ROLE_MAINTENANCE = "MAINTENANCE";
    public static final String ROLE_HMC = "HMC";

    // Room Types & Occupancy Statuses
    public static final String ROOM_TYPE_6_STUDENTS = "ROOM_6";
    public static final String ROOM_TYPE_8_STUDENTS = "ROOM_8";
    public static final String ROOM_TYPE_SERVICE_4 = "SERVICE_4";
    public static final String ROOM_TYPE_GUEST = "GUEST";

    public static final String ROOM_STATUS_VACANT = "VACANT";
    public static final String ROOM_STATUS_PARTIAL = "PARTIAL";
    public static final String ROOM_STATUS_FULL = "FULL";
    public static final String ROOM_STATUS_MAINTENANCE = "MAINTENANCE";

    // Payment Methods & Penalty Statuses
    public static final String PAYMENT_BANK_TRANSFER = "BANK_TRANSFER";
    public static final String PAYMENT_MOMO = "MOMO";
    public static final String PAYMENT_CASH = "CASH";

    // Fee Categories
    public static final String FEE_TYPE_ELECTRICITY = "ELECTRICITY";
    public static final String FEE_TYPE_WATER = "WATER";
    public static final String FEE_TYPE_ROOM = "ROOM";
    public static final String FEE_TYPE_SERVICE = "SERVICE";
    public static final String FEE_TYPE_INTERNET = "INTERNET";
    public static final String FEE_TYPE_OTHER = "OTHER";
    public static final long ROOM_HOLD_DURATION_MILLIS = 20L * 60L * 1000L;
    public static final String DEFAULT_ISSUER_UNIT = "Ban Quản lý Ký túc xá Sinh viên";
    public static final String DEFAULT_TAX_CODE = "0300942001";

    // VietQR / MoMo Receiver Config (Finance - thay bang STK that cua KTX khi van hanh)
    public static final String VIETQR_BANK_CODE = "VCB";
    public static final int VIETQR_BANK_ACQ_ID = 970436;
    public static final String VIETQR_BANK_NAME = "Vietcombank";
    public static final String VIETQR_ACCOUNT_NO = "1012345678";
    public static final String VIETQR_ACCOUNT_NAME = "KY TUC XA SINH VIEN";
    public static final String MOMO_RECEIVER_PHONE = "0912345678";

    public static final String STATUS_WAIVED = "WAIVED";
    public static final String STATUS_ALLOCATED = "ALLOCATED";

    // Shared Facility Types
    public static final String FACILITY_GYM = "GYM";
    public static final String FACILITY_LAUNDRY = "LAUNDRY";
    public static final String FACILITY_STUDY_HALL = "STUDY_HALL";
    public static final String FACILITY_SPORTS = "SPORTS";

    // Complaint Statuses
    public static final String COMPLAINT_STATUS_OPEN = "OPEN";
    public static final String COMPLAINT_STATUS_ASSIGNED = "ASSIGNED";
    public static final String COMPLAINT_STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String COMPLAINT_STATUS_RESOLVED = "RESOLVED";
    public static final String COMPLAINT_STATUS_CLOSED = "CLOSED";

    // Complaint Types
    public static final String COMPLAINT_TYPE_ELECTRICAL = "ELECTRICAL";
    public static final String COMPLAINT_TYPE_PLUMBING = "PLUMBING";
    public static final String COMPLAINT_TYPE_FURNITURE = "FURNITURE";
    public static final String COMPLAINT_TYPE_CLEANING = "CLEANING";
    public static final String COMPLAINT_TYPE_WIFI = "WIFI";
    public static final String COMPLAINT_TYPE_OTHER = "OTHER";

    // Maintenance Shifts
    public static final String SHIFT_MORNING = "MORNING";
    public static final String SHIFT_AFTERNOON = "AFTERNOON";
    public static final String SHIFT_NIGHT = "NIGHT";

    // Common Statuses
    public static final String STATUS_PAID = "PAID";
    public static final String STATUS_UNPAID = "UNPAID";
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_PENDING_VERIFY = "PENDING_VERIFY";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_RESOLVED = "RESOLVED";

    // Error Codes (Auth + Ops)
    public static final String ERR_INVALID_INPUT = "INVALID_INPUT";
    public static final String ERR_INVALID_CREDENTIALS = "INVALID_CREDENTIALS";
    public static final String ERR_USER_DISABLED = "USER_DISABLED";
    public static final String ERR_PROFILE_NOT_CONFIGURED = "PROFILE_NOT_CONFIGURED";
    public static final String ERR_UNAUTHENTICATED = "UNAUTHENTICATED";
    public static final String ERR_CCCD_ALREADY_IN_USE = "CCCD_ALREADY_IN_USE";
    public static final String ERR_EMAIL_ALREADY_IN_USE = "EMAIL_ALREADY_IN_USE";
    public static final String ERR_WEAK_PASSWORD = "WEAK_PASSWORD";
    public static final String ERR_NETWORK = "NETWORK_ERROR";
    public static final String ERR_VALIDATION = "VALIDATION_ERROR";
    public static final String ERR_PERMISSION_DENIED = "PERMISSION_DENIED";
    public static final String ERR_FAILED_PRECONDITION = "FAILED_PRECONDITION";
    public static final String ERR_NOT_FOUND = "NOT_FOUND";
    public static final String ERR_ALREADY_CLOSED = "ALREADY_CLOSED";
    public static final String ERR_STAFF_NOT_FOUND = "STAFF_NOT_FOUND";
    public static final String ERR_INVALID_ROLE_FILTER = "INVALID_ROLE_FILTER";
    public static final String ERR_MANAGER_NOT_FOUND = "MANAGER_NOT_FOUND";
    public static final String ERR_STUDENT_NOT_FOUND = "STUDENT_NOT_FOUND";

    // Error Codes (Residence)
    public static final String ERR_DUPLICATE_STUDENT_ID = "DUPLICATE_STUDENT_ID";
    public static final String ERR_EMPTY_UPDATE = "EMPTY_UPDATE";
    public static final String ERR_DUPLICATE_ROOM_ID = "DUPLICATE_ROOM_ID";
    public static final String ERR_INVALID_CAPACITY = "INVALID_CAPACITY";
    public static final String ERR_ROOM_FULL = "ROOM_FULL";
    public static final String ERR_SAME_ROOM = "SAME_ROOM";
    public static final String ERR_ALREADY_HAS_ROOM = "ALREADY_HAS_ROOM";
    public static final String ERR_PENDING_ROOM_INVOICE = "PENDING_ROOM_INVOICE";
    public static final String ERR_BOOKING_EXPIRED = "BOOKING_EXPIRED";
    public static final String ERR_DUPLICATE_PLATE = "DUPLICATE_PLATE";

    // Error Codes (Finance)
    public static final String ERR_INVALID_AMOUNT = "INVALID_AMOUNT";
    public static final String ERR_FEE_NOT_FOUND = "FEE_NOT_FOUND";
    public static final String ERR_ALREADY_PAID = "ALREADY_PAID";
    public static final String ERR_ALREADY_SETTLED = "ALREADY_SETTLED";
    public static final String ERR_CANNOT_EDIT_PAID_PENALTY = "CANNOT_EDIT_PAID_PENALTY";
    public static final String ERR_INVALID_STATUS = "INVALID_STATUS";

    // Error Codes (Booking)
    public static final String ERR_SLOT_CONFLICT = "SLOT_CONFLICT";
    public static final String ERR_INVALID_DURATION = "INVALID_DURATION";
    public static final String ERR_PAST_DATE = "PAST_DATE";
    public static final String ERR_ALREADY_REVIEWED = "ALREADY_REVIEWED";
    public static final String ERR_CANNOT_CANCEL_APPROVED = "CANNOT_CANCEL_APPROVED";
    public static final String ERR_INVALID_STATE = "INVALID_STATE";
    public static final String ERR_BOOKING_NOT_APPROVED = "BOOKING_NOT_APPROVED";
    public static final String ERR_GUEST_ROOM_UNAVAILABLE = "GUEST_ROOM_UNAVAILABLE";

    // Cloudinary (Unsigned Upload)
    public static final String CLOUDINARY_CLOUD_NAME = "c0csrgzq";
    public static final String CLOUDINARY_UPLOAD_PRESET = "dormitory_unsigned";
}
