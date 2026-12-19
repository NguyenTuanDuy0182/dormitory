package com.app.dormitory.feature.finance.data;

import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.app.dormitory.core.Constants;
import com.app.dormitory.core.FormatUtils;
import com.app.dormitory.model.Fee;
import com.app.dormitory.model.FeeLineItem;
import com.app.dormitory.model.Penalty;
import com.google.firebase.Timestamp;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;

// Tao du lieu mau de seed va dong bo chi tiet hoa don len Firestore collection fees & penalties
public final class FinanceSampleStore {

    private static final long DAY_MS = 24L * 60L * 60L * 1000L;
    private static final String DEFAULT_SAMPLE_ROOM = "D02-302";
    private static final String DEFAULT_INVOICE_SERIAL = "KTX/26E";

    private FinanceSampleStore() {
    }

    @NonNull
    public static List<Fee> buildSampleFees(@NonNull String studentId, @NonNull String studentName) {
        return buildSampleFees(studentId, studentName, null);
    }

    @NonNull
    public static List<Fee> buildSampleFees(@NonNull String studentId,
                                            @NonNull String studentName,
                                            @Nullable String roomId) {
        long now = System.currentTimeMillis();
        String safeSuffix = sanitizeId(studentId);
        String effectiveRoom = !TextUtils.isEmpty(roomId) ? roomId.trim() : DEFAULT_SAMPLE_ROOM;
        String building = inferBuilding(effectiveRoom);
        List<Fee> samples = new ArrayList<>();

        Fee roomFee = new Fee();
        roomFee.setFeeId("sample_fee_room_" + safeSuffix);
        roomFee.setIssuerUnit(Constants.DEFAULT_ISSUER_UNIT);
        roomFee.setTaxCode(Constants.DEFAULT_TAX_CODE);
        roomFee.setInvoiceSerial(DEFAULT_INVOICE_SERIAL);
        roomFee.setStudentId(studentId);
        roomFee.setStudentName(studentName);
        roomFee.setBuilding(building);
        roomFee.setRoomId(effectiveRoom);
        roomFee.setFeeType(Constants.FEE_TYPE_ROOM);
        roomFee.setBillingPeriod("12/2026");
        roomFee.setPeriodStartDate("01/12/2026");
        roomFee.setPeriodEndDate("31/12/2026");
        roomFee.setBillingDays(31);
        roomFee.setTitle("Tiền phòng KTX tháng 12/2026");
        roomFee.setDescription("Phí lưu trú phòng KTX kỳ 1 năm học 2026 - 2027");
        roomFee.setAmount(1_200_000);
        roomFee.setRoomTotalAmount(1_200_000.0);
        roomFee.setAmountInWords(FormatUtils.formatAmountInWords(1_200_000));
        roomFee.setCreatedAt(new Timestamp(new Date(now - 3 * DAY_MS)));
        roomFee.setStatus(Constants.STATUS_UNPAID);
        roomFee.setItems(Collections.singletonList(
                new FeeLineItem("Tiền giường nội trú KTX",
                        "Phòng " + effectiveRoom + " • Tháng 12/2026 (31 ngày)", 1_200_000)
        ));
        samples.add(roomFee);

        samples.add(buildSampleElectricFee(studentId, studentName, effectiveRoom, now));

        Fee utilityFee = new Fee();
        utilityFee.setFeeId("sample_fee_utility_" + safeSuffix);
        utilityFee.setIssuerUnit(Constants.DEFAULT_ISSUER_UNIT);
        utilityFee.setTaxCode(Constants.DEFAULT_TAX_CODE);
        utilityFee.setInvoiceSerial(DEFAULT_INVOICE_SERIAL);
        utilityFee.setStudentId(studentId);
        utilityFee.setStudentName(studentName);
        utilityFee.setBuilding(building);
        utilityFee.setRoomId(effectiveRoom);
        utilityFee.setFeeType(Constants.FEE_TYPE_UTILITY);
        utilityFee.setBillingPeriod("11/2026");
        utilityFee.setPeriodStartDate("01/11/2026");
        utilityFee.setPeriodEndDate("30/11/2026");
        utilityFee.setBillingDays(30);
        utilityFee.setTitle("Tiền điện, nước tháng 11/2026");
        utilityFee.setDescription("Điện: 142 kWh • Nước: 8 m³");
        utilityFee.setElectricMeterCode("CTD-" + effectiveRoom);
        utilityFee.setElectricOldIndex(1240.0);
        utilityFee.setElectricNewIndex(1382.0);
        utilityFee.setElectricMultiplier(1.0);
        utilityFee.setElectricUnitPrice(1_500.0);
        utilityFee.setElectricSubtotal(213_000.0);
        utilityFee.setElectricVatRate(0.0);
        utilityFee.setElectricVatAmount(0.0);
        utilityFee.setElectricAmount(213_000.0);
        utilityFee.setWaterMeterCode("DHN-" + effectiveRoom);
        utilityFee.setWaterOldIndex(48.0);
        utilityFee.setWaterNewIndex(56.0);
        utilityFee.setWaterUnitPrice(4_000.0);
        utilityFee.setWaterSubtotal(32_000.0);
        utilityFee.setWaterEnvFee(0.0);
        utilityFee.setWaterVatRate(0.0);
        utilityFee.setWaterVatAmount(0.0);
        utilityFee.setWaterAmount(32_000.0);
        utilityFee.setRoomShareCount(1);
        utilityFee.setRoomTotalAmount(245_000.0);
        utilityFee.setAmount(245_000);
        utilityFee.setAmountInWords(FormatUtils.formatAmountInWords(245_000));
        utilityFee.setCreatedAt(new Timestamp(new Date(now - 18 * DAY_MS)));
        utilityFee.setStatus(Constants.STATUS_UNPAID);
        utilityFee.setItems(Arrays.asList(
                new FeeLineItem("Tiền điện tiêu thụ (142 kWh)",
                        "1.240 → 1.382 kWh (HS 1) × 1.500 đ/kWh", 213_000),
                new FeeLineItem("Tiền nước sinh hoạt (8 m³)",
                        "48 → 56 m³ × 4.000 đ/m³", 32_000)
        ));
        samples.add(utilityFee);

        Fee serviceFee = new Fee();
        serviceFee.setFeeId("sample_fee_service_" + safeSuffix);
        serviceFee.setIssuerUnit(Constants.DEFAULT_ISSUER_UNIT);
        serviceFee.setTaxCode(Constants.DEFAULT_TAX_CODE);
        serviceFee.setInvoiceSerial(DEFAULT_INVOICE_SERIAL);
        serviceFee.setStudentId(studentId);
        serviceFee.setStudentName(studentName);
        serviceFee.setBuilding(building);
        serviceFee.setRoomId(effectiveRoom);
        serviceFee.setFeeType(Constants.FEE_TYPE_SERVICE);
        serviceFee.setBillingPeriod("12/2026");
        serviceFee.setPeriodStartDate("01/12/2026");
        serviceFee.setPeriodEndDate("31/12/2026");
        serviceFee.setBillingDays(31);
        serviceFee.setTitle("Phí dịch vụ & Internet tháng 12/2026");
        serviceFee.setDescription("Internet Wi-Fi, vệ sinh khu vực chung & gửi xe");
        serviceFee.setAmount(150_000);
        serviceFee.setRoomTotalAmount(150_000.0);
        serviceFee.setAmountInWords(FormatUtils.formatAmountInWords(150_000));
        serviceFee.setCreatedAt(new Timestamp(new Date(now - 2 * DAY_MS)));
        serviceFee.setStatus(Constants.STATUS_UNPAID);
        serviceFee.setItems(Arrays.asList(
                new FeeLineItem("Internet Wi-Fi tốc độ cao", "Thuê bao tháng 12/2026 (31 ngày)", 70_000),
                new FeeLineItem("Vệ sinh khu vực chung", "Thu gom rác & vệ sinh hành lang", 30_000),
                new FeeLineItem("Phí trông giữ xe", "Vé tháng khu vực nhà xe KTX", 50_000)
        ));
        samples.add(serviceFee);

        return samples;
    }

    @NonNull
    public static Fee buildSampleElectricFee(@NonNull String studentId,
                                             @NonNull String studentName,
                                             @Nullable String roomId,
                                             long now) {
        String safeSuffix = sanitizeId(studentId);
        String effectiveRoom = !TextUtils.isEmpty(roomId) ? roomId.trim() : DEFAULT_SAMPLE_ROOM;
        String building = inferBuilding(effectiveRoom);

        Fee electricFee = new Fee();
        electricFee.setFeeId("sample_fee_electric_" + safeSuffix);
        electricFee.setIssuerUnit(Constants.DEFAULT_ISSUER_UNIT);
        electricFee.setTaxCode(Constants.DEFAULT_TAX_CODE);
        electricFee.setInvoiceSerial(DEFAULT_INVOICE_SERIAL);
        electricFee.setStudentId(studentId);
        electricFee.setStudentName(studentName);
        electricFee.setBuilding(building);
        electricFee.setRoomId(effectiveRoom);
        electricFee.setFeeType(Constants.FEE_TYPE_ELECTRICITY);
        electricFee.setBillingPeriod("12/2026");
        electricFee.setPeriodStartDate("01/12/2026");
        electricFee.setPeriodEndDate("31/12/2026");
        electricFee.setBillingDays(31);
        electricFee.setTitle("Tiền điện tháng 12/2026");
        electricFee.setDescription("Điện tiêu thụ: 180 kWh (1.382 → 1.562) • VAT 8% • Chia 2 SV");
        electricFee.setElectricMeterCode("CTD-" + effectiveRoom);
        electricFee.setElectricOldIndex(1382.0);
        electricFee.setElectricNewIndex(1562.0);
        electricFee.setElectricMultiplier(1.0);
        electricFee.setElectricUnitPrice(2_500.0);
        electricFee.setElectricSubtotal(450_000.0);
        electricFee.setElectricVatRate(8.0);
        electricFee.setElectricVatAmount(36_000.0);
        electricFee.setRoomTotalAmount(486_000.0);
        electricFee.setRoomShareCount(2);
        electricFee.setElectricAmount(243_000.0);
        electricFee.setAmount(243_000);
        electricFee.setAmountInWords(FormatUtils.formatAmountInWords(243_000));
        electricFee.setCreatedAt(new Timestamp(new Date(now - DAY_MS)));
        electricFee.setStatus(Constants.STATUS_UNPAID);
        electricFee.setItems(Arrays.asList(
                new FeeLineItem("Tiền điện sinh hoạt (phần SV)",
                        "180 kWh (1.382 → 1.562) × 2.500 đ/kWh ÷ 2 SV", 225_000),
                new FeeLineItem("Thuế GTGT 8% (phần SV)",
                        "36.000 đ (8% × 450.000 đ) ÷ 2 SV", 18_000)
        ));
        return electricFee;
    }

    /**
     * Bo sung chi tiet cho cac hoa don mau da seed tu phien ban cu tren Firestore.
     * Tra ve true neu co truong moi duoc bo sung de dong bo nguoc lai len Firestore.
     */
    public static boolean enrichLegacySampleFee(@NonNull Fee fee, @Nullable String resolvedRoomId) {
        boolean updated = false;
        if (TextUtils.isEmpty(fee.getRoomId()) && !TextUtils.isEmpty(resolvedRoomId)) {
            fee.setRoomId(resolvedRoomId.trim());
            updated = true;
        }
        String feeId = fee.getFeeId();
        if (TextUtils.isEmpty(feeId) || !feeId.startsWith("sample_fee_")) {
            return updated;
        }

        boolean missingSampleDetails = TextUtils.isEmpty(fee.getFeeType())
                || TextUtils.isEmpty(fee.getPeriodStartDate())
                || TextUtils.isEmpty(fee.getIssuerUnit())
                || TextUtils.isEmpty(fee.getTaxCode())
                || TextUtils.isEmpty(fee.getInvoiceSerial())
                || fee.getBillingDays() == null
                || TextUtils.isEmpty(fee.getAmountInWords())
                || fee.getDueDate() != null;
        if (!missingSampleDetails) {
            return updated;
        }

        fee.setDueDate(null);
        String room = !TextUtils.isEmpty(fee.getRoomId()) ? fee.getRoomId() : DEFAULT_SAMPLE_ROOM;
        String building = !TextUtils.isEmpty(fee.getBuilding()) ? fee.getBuilding() : inferBuilding(room);

        if (feeId.startsWith("sample_fee_utility_") && Math.abs(fee.getAmount() - 245_000) < 1.0) {
            fee.setIssuerUnit(Constants.DEFAULT_ISSUER_UNIT);
            fee.setTaxCode(Constants.DEFAULT_TAX_CODE);
            fee.setInvoiceSerial(DEFAULT_INVOICE_SERIAL);
            fee.setBuilding(building);
            fee.setRoomId(room);
            fee.setFeeType(Constants.FEE_TYPE_UTILITY);
            fee.setBillingPeriod("11/2026");
            fee.setPeriodStartDate("01/11/2026");
            fee.setPeriodEndDate("30/11/2026");
            fee.setBillingDays(30);
            fee.setElectricMeterCode("CTD-" + room);
            fee.setElectricOldIndex(1240.0);
            fee.setElectricNewIndex(1382.0);
            fee.setElectricMultiplier(1.0);
            fee.setElectricUnitPrice(1_500.0);
            fee.setElectricSubtotal(213_000.0);
            fee.setElectricVatRate(0.0);
            fee.setElectricVatAmount(0.0);
            fee.setElectricAmount(213_000.0);
            fee.setWaterMeterCode("DHN-" + room);
            fee.setWaterOldIndex(48.0);
            fee.setWaterNewIndex(56.0);
            fee.setWaterUnitPrice(4_000.0);
            fee.setWaterSubtotal(32_000.0);
            fee.setWaterEnvFee(0.0);
            fee.setWaterVatRate(0.0);
            fee.setWaterVatAmount(0.0);
            fee.setWaterAmount(32_000.0);
            fee.setRoomShareCount(1);
            fee.setRoomTotalAmount(245_000.0);
            fee.setAmountInWords(FormatUtils.formatAmountInWords(245_000));
            if (fee.getItems() == null || fee.getItems().isEmpty()) {
                fee.setItems(Arrays.asList(
                        new FeeLineItem("Tiền điện tiêu thụ (142 kWh)",
                                "1.240 → 1.382 kWh (HS 1) × 1.500 đ/kWh", 213_000),
                        new FeeLineItem("Tiền nước sinh hoạt (8 m³)",
                                "48 → 56 m³ × 4.000 đ/m³", 32_000)
                ));
            }
            return true;
        }

        if (feeId.startsWith("sample_fee_electric_") && Math.abs(fee.getAmount() - 243_000) < 1.0) {
            fee.setIssuerUnit(Constants.DEFAULT_ISSUER_UNIT);
            fee.setTaxCode(Constants.DEFAULT_TAX_CODE);
            fee.setInvoiceSerial(DEFAULT_INVOICE_SERIAL);
            fee.setBuilding(building);
            fee.setRoomId(room);
            fee.setFeeType(Constants.FEE_TYPE_ELECTRICITY);
            fee.setBillingPeriod("12/2026");
            fee.setPeriodStartDate("01/12/2026");
            fee.setPeriodEndDate("31/12/2026");
            fee.setBillingDays(31);
            fee.setElectricMeterCode("CTD-" + room);
            fee.setElectricOldIndex(1382.0);
            fee.setElectricNewIndex(1562.0);
            fee.setElectricMultiplier(1.0);
            fee.setElectricUnitPrice(2_500.0);
            fee.setElectricSubtotal(450_000.0);
            fee.setElectricVatRate(8.0);
            fee.setElectricVatAmount(36_000.0);
            fee.setRoomTotalAmount(486_000.0);
            fee.setRoomShareCount(2);
            fee.setElectricAmount(243_000.0);
            fee.setAmountInWords(FormatUtils.formatAmountInWords(243_000));
            if (fee.getItems() == null || fee.getItems().isEmpty()) {
                fee.setItems(Arrays.asList(
                        new FeeLineItem("Tiền điện sinh hoạt (phần SV)",
                                "180 kWh (1.382 → 1.562) × 2.500 đ/kWh ÷ 2 SV", 225_000),
                        new FeeLineItem("Thuế GTGT 8% (phần SV)",
                                "36.000 đ (8% × 450.000 đ) ÷ 2 SV", 18_000)
                ));
            }
            return true;
        }

        if (feeId.startsWith("sample_fee_room_") && Math.abs(fee.getAmount() - 1_200_000) < 1.0) {
            fee.setIssuerUnit(Constants.DEFAULT_ISSUER_UNIT);
            fee.setTaxCode(Constants.DEFAULT_TAX_CODE);
            fee.setInvoiceSerial(DEFAULT_INVOICE_SERIAL);
            fee.setBuilding(building);
            fee.setRoomId(room);
            fee.setFeeType(Constants.FEE_TYPE_ROOM);
            fee.setBillingPeriod("12/2026");
            fee.setPeriodStartDate("01/12/2026");
            fee.setPeriodEndDate("31/12/2026");
            fee.setBillingDays(31);
            fee.setRoomTotalAmount(1_200_000.0);
            fee.setAmountInWords(FormatUtils.formatAmountInWords(1_200_000));
            if (fee.getItems() == null || fee.getItems().isEmpty()) {
                fee.setItems(Collections.singletonList(
                        new FeeLineItem("Tiền giường nội trú KTX",
                                "Phòng " + room + " • Tháng 12/2026 (31 ngày)", 1_200_000)
                ));
            }
            return true;
        }

        if (feeId.startsWith("sample_fee_service_") && Math.abs(fee.getAmount() - 150_000) < 1.0) {
            fee.setIssuerUnit(Constants.DEFAULT_ISSUER_UNIT);
            fee.setTaxCode(Constants.DEFAULT_TAX_CODE);
            fee.setInvoiceSerial(DEFAULT_INVOICE_SERIAL);
            fee.setBuilding(building);
            fee.setRoomId(room);
            fee.setFeeType(Constants.FEE_TYPE_SERVICE);
            fee.setBillingPeriod("12/2026");
            fee.setPeriodStartDate("01/12/2026");
            fee.setPeriodEndDate("31/12/2026");
            fee.setBillingDays(31);
            fee.setRoomTotalAmount(150_000.0);
            fee.setAmountInWords(FormatUtils.formatAmountInWords(150_000));
            if (fee.getItems() == null || fee.getItems().isEmpty()) {
                fee.setItems(Arrays.asList(
                        new FeeLineItem("Internet Wi-Fi tốc độ cao", "Thuê bao tháng 12/2026 (31 ngày)", 70_000),
                        new FeeLineItem("Vệ sinh khu vực chung", "Thu gom rác & vệ sinh hành lang", 30_000),
                        new FeeLineItem("Phí trông giữ xe", "Vé tháng khu vực nhà xe KTX", 50_000)
                ));
            }
            return true;
        }

        return updated;
    }

    @NonNull
    public static String inferBuilding(@Nullable String roomId) {
        if (TextUtils.isEmpty(roomId)) {
            return "D02";
        }
        String trimmed = roomId.trim();
        int dashIdx = trimmed.indexOf('-');
        if (dashIdx > 0) {
            return trimmed.substring(0, dashIdx);
        }
        return trimmed;
    }

    @NonNull
    public static List<Penalty> buildSamplePenalties(@NonNull String studentId, @NonNull String studentName) {
        long now = System.currentTimeMillis();
        String safeSuffix = sanitizeId(studentId);
        List<Penalty> samples = new ArrayList<>();

        Penalty penalty = new Penalty();
        penalty.setPenaltyId("sample_penalty_curfew_" + safeSuffix);
        penalty.setStudentId(studentId);
        penalty.setStudentName(studentName);
        penalty.setDate(new Timestamp(new Date(now - 4 * DAY_MS)));
        penalty.setDescription("Vi phạm giờ giới nghiêm KTX (về phòng sau 23h30 ngày 12/12)");
        penalty.setAmount(200_000);
        penalty.setStatus(Constants.STATUS_UNPAID);
        samples.add(penalty);

        return samples;
    }

    @NonNull
    private static String sanitizeId(@NonNull String raw) {
        return raw.replaceAll("[^A-Za-z0-9_-]", "_");
    }

    public static void sortFees(@NonNull List<Fee> list) {
        list.sort((a, b) -> {
            long ta = a.getCreatedTimeMillis();
            long tb = b.getCreatedTimeMillis();
            return Long.compare(tb, ta);
        });
    }

    public static void sortPenalties(@NonNull List<Penalty> list) {
        list.sort((a, b) -> Long.compare(b.getDateTimeMillis(), a.getDateTimeMillis()));
    }
}
