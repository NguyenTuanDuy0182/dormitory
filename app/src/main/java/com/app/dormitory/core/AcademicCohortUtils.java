package com.app.dormitory.core;

import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.LocalDate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Chuan hoa nam vao (entryYear), nam ket thuc khoa (graduationYear) va nam hoc so (year: 1..6)
public final class AcademicCohortUtils {

    private static final Pattern YEAR_RANGE_PATTERN = Pattern.compile("(\\d{4})\\s*-\\s*(\\d{4})");
    private static final Pattern SINGLE_YEAR_PATTERN = Pattern.compile("^\\d{4}$");

    private AcademicCohortUtils() {
    }

    public static final class CohortInfo {
        public final int entryYear;
        public final int graduationYear;
        public final int studyYear;
        public final String academicYear;

        public CohortInfo(int entryYear, int graduationYear, int studyYear, @NonNull String academicYear) {
            this.entryYear = entryYear;
            this.graduationYear = graduationYear;
            this.studyYear = studyYear;
            this.academicYear = academicYear;
        }
    }

    public static boolean isValidCohort(int entryYear, int graduationYear) {
        int duration = graduationYear - entryYear;
        return entryYear >= 2000 && entryYear <= 2100 && duration >= 1 && duration <= 6;
    }

    @NonNull
    public static String formatRange(int entryYear, int graduationYear) {
        return entryYear + " - " + graduationYear;
    }

    // Tinh nam hoc (1..6) dua tren nam nhap hoc va thoi luong khoa
    public static int computeStudyYear(int entryYear, int graduationYear) {
        int currentYear = LocalDate.now().getYear();
        int maxYears = Math.max(1, Math.min(6, graduationYear - entryYear));
        int computed = currentYear - entryYear + 1;
        return Math.max(1, Math.min(maxYears, computed));
    }

    @NonNull
    public static CohortInfo fromEntryAndGraduation(int entryYear, int graduationYear) {
        int safeEntry = entryYear > 0 ? entryYear : LocalDate.now().getYear();
        int safeGrad = graduationYear > safeEntry ? graduationYear : safeEntry + 4;
        int studyYear = computeStudyYear(safeEntry, safeGrad);
        return new CohortInfo(safeEntry, safeGrad, studyYear, formatRange(safeEntry, safeGrad));
    }

    // Parse chuoi khoa hoc dang "2024 - 2028" hoac "2024-2028"
    @Nullable
    public static CohortInfo parseRange(@Nullable String rawRange) {
        if (TextUtils.isEmpty(rawRange)) {
            return null;
        }
        String trimmed = rawRange.trim();
        Matcher matcher = YEAR_RANGE_PATTERN.matcher(trimmed);
        if (matcher.find()) {
            try {
                int entry = Integer.parseInt(matcher.group(1));
                int grad = Integer.parseInt(matcher.group(2));
                if (isValidCohort(entry, grad)) {
                    return fromEntryAndGraduation(entry, grad);
                }
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        if (SINGLE_YEAR_PATTERN.matcher(trimmed).matches()) {
            try {
                int entry = Integer.parseInt(trimmed);
                return fromEntryAndGraduation(entry, entry + 4);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    // Suy ra CohortInfo tu so nam hoc (1..6) khi chi co year dang so
    @NonNull
    public static CohortInfo fromStudyYear(int studyYear) {
        int clamped = Math.max(1, Math.min(6, studyYear));
        int currentYear = LocalDate.now().getYear();
        int entry = currentYear - clamped + 1;
        int grad = entry + 4;
        return new CohortInfo(entry, grad, clamped, formatRange(entry, grad));
    }
}
