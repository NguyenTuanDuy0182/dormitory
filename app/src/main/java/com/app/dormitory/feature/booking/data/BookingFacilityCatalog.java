package com.app.dormitory.feature.booking.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.app.dormitory.core.Constants;
import com.app.dormitory.model.FacilityAppointment;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Defines slot capacities for capacity-based facilities (GYM, STUDY_HALL) and concrete
 * machines/courts for unit-based facilities (LAUNDRY, SPORTS), plus availability calculations.
 */
public final class BookingFacilityCatalog {

    public static final int GYM_CAPACITY = 20;
    public static final int STUDY_HALL_CAPACITY = 30;

    private static final List<String> LAUNDRY_UNITS = Collections.unmodifiableList(Arrays.asList(
            "Máy 01",
            "Máy 02",
            "Máy 03",
            "Máy 04",
            "Máy 05",
            "Máy 06"
    ));

    private static final List<String> SPORTS_UNITS = Collections.unmodifiableList(Arrays.asList(
            "Sân 01 - Bóng chuyền",
            "Sân 02 - Bóng chuyền",
            "Sân 03 - Cầu lông",
            "Sân 04 - Cầu lông",
            "Sân 05 - Bóng rổ"
    ));

    private BookingFacilityCatalog() {
    }

    public static boolean isUnitBased(@Nullable String type) {
        if (type == null) {
            return false;
        }
        String clean = type.trim().toUpperCase(Locale.ROOT);
        return Constants.FACILITY_LAUNDRY.equals(clean) || Constants.FACILITY_SPORTS.equals(clean);
    }

    public static int getCapacity(@Nullable String type) {
        if (type == null) {
            return 1;
        }
        String clean = type.trim().toUpperCase(Locale.ROOT);
        if (Constants.FACILITY_GYM.equals(clean)) {
            return GYM_CAPACITY;
        }
        if (Constants.FACILITY_STUDY_HALL.equals(clean)) {
            return STUDY_HALL_CAPACITY;
        }
        if (Constants.FACILITY_LAUNDRY.equals(clean)) {
            return LAUNDRY_UNITS.size();
        }
        if (Constants.FACILITY_SPORTS.equals(clean)) {
            return SPORTS_UNITS.size();
        }
        return 1;
    }

    @NonNull
    public static List<String> getResourceUnits(@Nullable String type) {
        if (type == null) {
            return Collections.emptyList();
        }
        String clean = type.trim().toUpperCase(Locale.ROOT);
        if (Constants.FACILITY_LAUNDRY.equals(clean)) {
            return LAUNDRY_UNITS;
        }
        if (Constants.FACILITY_SPORTS.equals(clean)) {
            return SPORTS_UNITS;
        }
        return Collections.emptyList();
    }

    @NonNull
    public static SlotAvailability computeAvailability(@Nullable String type,
                                                       @Nullable String date,
                                                       @Nullable String time,
                                                       @Nullable List<FacilityAppointment> appointments) {
        String cleanType = type != null ? type.trim().toUpperCase(Locale.ROOT) : "";
        String cleanDate = date != null ? date.trim() : "";
        String cleanTime = time != null ? time.trim() : "";

        int capacity = getCapacity(cleanType);
        int approved = 0;
        int pending = 0;
        Set<String> approvedUnits = new LinkedHashSet<>();
        Set<String> pendingUnits = new LinkedHashSet<>();

        if (appointments != null && !cleanType.isEmpty() && !cleanDate.isEmpty() && !cleanTime.isEmpty()) {
            for (FacilityAppointment appt : appointments) {
                if (appt == null
                        || !cleanType.equalsIgnoreCase(trimOrEmpty(appt.getType()))
                        || !cleanDate.equals(trimOrEmpty(appt.getDate()))
                        || !cleanTime.equals(trimOrEmpty(appt.getTime()))) {
                    continue;
                }
                String status = trimOrEmpty(appt.getStatus()).toUpperCase(Locale.ROOT);
                String unit = normalizeUnit(appt.getResourceLabel());
                if (Constants.STATUS_APPROVED.equals(status)) {
                    approved++;
                    if (!unit.isEmpty()) {
                        approvedUnits.add(unit);
                    }
                } else if (Constants.STATUS_PENDING.equals(status)) {
                    pending++;
                    if (!unit.isEmpty()) {
                        pendingUnits.add(unit);
                    }
                }
            }
        }

        int remaining = Math.max(0, capacity - approved - pending);
        return new SlotAvailability(capacity, approved, pending, remaining, approvedUnits, pendingUnits);
    }

    /**
     * Checks whether approving or requesting {@code candidate} conflicts with {@code approvedSameSlot}.
     */
    public static boolean hasSlotConflict(@NonNull FacilityAppointment candidate,
                                          @Nullable List<FacilityAppointment> approvedSameSlot) {
        if (approvedSameSlot == null || approvedSameSlot.isEmpty()) {
            return false;
        }
        String type = trimOrEmpty(candidate.getType()).toUpperCase(Locale.ROOT);
        int capacity = getCapacity(type);
        if (!isUnitBased(type)) {
            return approvedSameSlot.size() >= capacity;
        }

        String requestedUnit = normalizeUnit(candidate.getResourceLabel());
        if (requestedUnit.isEmpty()) {
            return approvedSameSlot.size() >= capacity;
        }
        for (FacilityAppointment existing : approvedSameSlot) {
            if (existing == null) {
                continue;
            }
            if (requestedUnit.equals(normalizeUnit(existing.getResourceLabel()))) {
                return true;
            }
        }
        return approvedSameSlot.size() >= capacity;
    }

    @NonNull
    public static List<FacilityAppointment> filterApprovedSameSlot(@NonNull FacilityAppointment candidate,
                                                                   @NonNull List<FacilityAppointment> all) {
        String type = trimOrEmpty(candidate.getType()).toUpperCase(Locale.ROOT);
        String date = trimOrEmpty(candidate.getDate());
        String time = trimOrEmpty(candidate.getTime());
        List<FacilityAppointment> matches = new ArrayList<>();
        for (FacilityAppointment existing : all) {
            if (existing == null) {
                continue;
            }
            if (Constants.STATUS_APPROVED.equalsIgnoreCase(trimOrEmpty(existing.getStatus()))
                    && type.equalsIgnoreCase(trimOrEmpty(existing.getType()))
                    && date.equals(trimOrEmpty(existing.getDate()))
                    && time.equals(trimOrEmpty(existing.getTime()))) {
                matches.add(existing);
            }
        }
        return matches;
    }

    @NonNull
    public static String normalizeUnit(@Nullable String resourceLabel) {
        return resourceLabel == null ? "" : resourceLabel.trim().toLowerCase(Locale.ROOT);
    }

    @NonNull
    private static String trimOrEmpty(@Nullable String value) {
        return value == null ? "" : value.trim();
    }

    public static final class SlotAvailability {
        public final int totalCapacity;
        public final int approvedCount;
        public final int pendingCount;
        public final int remainingSlots;
        private final Set<String> approvedUnits;
        private final Set<String> pendingUnits;

        SlotAvailability(int totalCapacity,
                         int approvedCount,
                         int pendingCount,
                         int remainingSlots,
                         @NonNull Set<String> approvedUnits,
                         @NonNull Set<String> pendingUnits) {
            this.totalCapacity = totalCapacity;
            this.approvedCount = approvedCount;
            this.pendingCount = pendingCount;
            this.remainingSlots = remainingSlots;
            this.approvedUnits = Collections.unmodifiableSet(approvedUnits);
            this.pendingUnits = Collections.unmodifiableSet(pendingUnits);
        }

        public boolean isUnitApproved(@NonNull String unitLabel) {
            return approvedUnits.contains(normalizeUnit(unitLabel));
        }

        public boolean isUnitPending(@NonNull String unitLabel) {
            return pendingUnits.contains(normalizeUnit(unitLabel));
        }
    }
}

