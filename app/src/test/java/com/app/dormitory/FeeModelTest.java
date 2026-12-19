package com.app.dormitory;

import com.app.dormitory.core.FormatUtils;
import com.app.dormitory.core.VietQrGenerator;
import com.app.dormitory.model.Fee;
import com.app.dormitory.model.FeeLineItem;

import org.junit.Test;

import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class FeeModelTest {

    @Test
    public void electricUsageVatAndSharedAmountAreCalculatedCorrectly() {
        Fee fee = new Fee();
        fee.setElectricOldIndex(1382.0);
        fee.setElectricNewIndex(1562.0);
        fee.setElectricMultiplier(1.0);
        fee.setElectricUnitPrice(2500.0);
        fee.setElectricVatRate(8.0);
        fee.setRoomShareCount(2);

        assertTrue(fee.hasElectricDetails());
        assertFalse(fee.hasWaterDetails());
        assertEquals(180.0, fee.getElectricUsage(), 0.001);
        assertEquals(450000.0, fee.getEffectiveElectricSubtotal(), 0.001);
        assertEquals(36000.0, fee.getEffectiveElectricVatAmount(), 0.001);
        assertEquals(486000.0, fee.getEffectiveElectricRoomTotal(), 0.001);
        assertEquals(243000.0, fee.getEffectiveElectricAmount(), 0.001);
    }

    @Test
    public void electricMultiplierScalesUsageCorrectly() {
        Fee fee = new Fee();
        fee.setElectricOldIndex(100.0);
        fee.setElectricNewIndex(150.0);
        fee.setElectricMultiplier(2.0);
        fee.setElectricUnitPrice(2000.0);

        assertEquals(100.0, fee.getElectricUsage(), 0.001);
        assertEquals(200000.0, fee.getEffectiveElectricAmount(), 0.001);
    }

    @Test
    public void waterUsageEnvFeeAndVatAreCalculatedCorrectly() {
        Fee fee = new Fee();
        fee.setWaterOldIndex(48.0);
        fee.setWaterNewIndex(56.0);
        fee.setWaterUnitPrice(6000.0);
        fee.setWaterEnvFee(4800.0);
        fee.setWaterVatRate(5.0);

        assertTrue(fee.hasWaterDetails());
        assertEquals(8.0, fee.getWaterUsage(), 0.001);
        assertEquals(48000.0, fee.getEffectiveWaterSubtotal(), 0.001);
        assertEquals(2640.0, fee.getEffectiveWaterVatAmount(), 0.001);
        assertEquals(55440.0, fee.getEffectiveWaterRoomTotal(), 0.001);
        assertEquals(55440.0, fee.getEffectiveWaterAmount(), 0.001);
    }

    @Test
    public void missingMeterIndexesReturnNullUsage() {
        Fee fee = new Fee();
        assertFalse(fee.hasElectricDetails());
        assertFalse(fee.hasWaterDetails());
        assertNull(fee.getElectricUsage());
        assertNull(fee.getEffectiveElectricAmount());
        assertNull(fee.getWaterUsage());
        assertNull(fee.getEffectiveWaterAmount());
    }

    @Test
    public void feeLineItemStoresBreakdownValues() {
        FeeLineItem item = new FeeLineItem("Tiền điện", "142 kWh x 1.500 đ/kWh", 213000.0);
        Fee fee = new Fee();
        fee.setItems(Collections.singletonList(item));

        assertEquals(1, fee.getItems().size());
        assertEquals("Tiền điện", fee.getItems().get(0).getName());
        assertEquals("142 kWh x 1.500 đ/kWh", fee.getItems().get(0).getDetail());
        assertEquals(213000.0, fee.getItems().get(0).getAmount(), 0.001);
    }

    @Test
    public void currencyAndNumberFormattingShowFullAmounts() {
        assertEquals("2.400.000 đ", FormatUtils.formatCurrency(2_400_000));
        assertEquals("245.000 đ", FormatUtils.formatCurrency(245_000));
        assertEquals("1.382", FormatUtils.formatNumber(1382.0));
        assertEquals("142,5", FormatUtils.formatNumber(142.5));
    }

    @Test
    public void vietnameseAmountInWordsFormatsAccurately() {
        assertEquals("Không đồng", FormatUtils.formatAmountInWords(0));
        assertEquals("Mười lăm nghìn đồng", FormatUtils.formatAmountInWords(15_000));
        assertEquals("Hai mươi mốt nghìn đồng", FormatUtils.formatAmountInWords(21_000));
        assertEquals("Hai mươi tư nghìn đồng", FormatUtils.formatAmountInWords(24_000));
        assertEquals("Hai trăm bốn mươi ba nghìn đồng", FormatUtils.formatAmountInWords(243_000));
        assertEquals("Hai trăm bốn mươi lăm nghìn đồng", FormatUtils.formatAmountInWords(245_000));
        assertEquals("Một triệu không trăm linh năm nghìn đồng", FormatUtils.formatAmountInWords(1_005_000));
        assertEquals("Hai triệu bốn trăm nghìn đồng", FormatUtils.formatAmountInWords(2_400_000));
    }

    @Test
    public void extractMeasurementsParsesKwhAndCubicMeters() {
        String desc = "Chỉ số điện: 142 kWh • Nước: 8 m³";
        assertEquals(142.0, FormatUtils.extractMentionedKwh(desc), 0.001);
        assertEquals(8.0, FormatUtils.extractMentionedWaterM3(desc), 0.001);
        assertNull(FormatUtils.extractMentionedKwh("Tiền phòng KTX tháng 12/2026"));
        assertNull(FormatUtils.extractMentionedWaterM3("Tiền phòng KTX tháng 12/2026"));
    }

    @Test
    public void mockQrMatrixGeneratesValidFinderPatterns() {
        boolean[][] matrix = VietQrGenerator.buildMockQrMatrix("KTX 123 22110001|243000");
        assertEquals(25, matrix.length);
        assertEquals(25, matrix[0].length);
        assertTrue(matrix[0][0]);
        assertTrue(matrix[3][3]);
        assertFalse(matrix[1][1]);
        assertTrue(matrix[0][24]);
        assertTrue(matrix[24][0]);
    }

    @Test
    public void billingDaysComputesInclusiveRangeCorrectly() {
        assertEquals(Integer.valueOf(31), FormatUtils.computeBillingDays("01/12/2026", "31/12/2026"));
        assertEquals(Integer.valueOf(30), FormatUtils.computeBillingDays("01/11/2026", "30/11/2026"));
        assertNull(FormatUtils.computeBillingDays("31/12/2026", "01/12/2026"));
        assertNull(FormatUtils.computeBillingDays("invalid", "31/12/2026"));
    }
}
