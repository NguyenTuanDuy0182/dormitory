package com.app.dormitory.model;

import com.app.dormitory.core.Constants;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Exclude;

import java.util.Date;
import java.util.List;

public class Fee {

    private String feeId;
    private String issuerUnit;
    private String taxCode;
    private String invoiceSerial;
    private String studentId;
    private String studentName;
    private String title;
    private String description;
    private String feeType;
    private String billingPeriod;
    private String periodStartDate;
    private String periodEndDate;
    private Integer billingDays;
    private String building;
    private String roomId;
    private double amount;
    private Double roomTotalAmount;
    private String amountInWords;
    private Timestamp createdAt;
    private Timestamp dueDate;
    private Timestamp holdExpiresAt;
    private String status;
    private String paymentMethod;
    private String txRef;
    private String adminId;
    private String adminName;
    private String collectedNote;
    private Timestamp submittedAt;
    private Timestamp collectedAt;

    private Integer roomShareCount;
    private String electricMeterCode;
    private Double electricOldIndex;
    private Double electricNewIndex;
    private Double electricMultiplier;
    private Double electricUnitPrice;
    private Double electricSubtotal;
    private Double electricVatRate;
    private Double electricVatAmount;
    private Double electricAmount;

    private String waterMeterCode;
    private Double waterOldIndex;
    private Double waterNewIndex;
    private Double waterUnitPrice;
    private Double waterSubtotal;
    private Double waterEnvFee;
    private Double waterVatRate;
    private Double waterVatAmount;
    private Double waterAmount;

    private List<FeeLineItem> items;

    public Fee() {
    }

    @Exclude
    public long getCreatedTimeMillis() {
        return createdAt != null ? createdAt.toDate().getTime() : 0L;
    }

    @Exclude
    public long getDueTimeMillis() {
        return dueDate != null ? dueDate.toDate().getTime() : 0L;
    }

    @Exclude
    public void setDueTimeMillis(long millis) {
        this.dueDate = millis > 0 ? new Timestamp(new Date(millis)) : null;
    }

    @Exclude
    public long getSubmittedTimeMillis() {
        return submittedAt != null ? submittedAt.toDate().getTime() : 0L;
    }

    @Exclude
    public long getCollectedTimeMillis() {
        return collectedAt != null ? collectedAt.toDate().getTime() : 0L;
    }

    @Exclude
    public long getHoldExpiresTimeMillis() {
        return holdExpiresAt != null ? holdExpiresAt.toDate().getTime() : 0L;
    }

    @Exclude
    public boolean hasRoomHoldTimer() {
        return Constants.FEE_TYPE_ROOM.equals(feeType)
                && Constants.STATUS_UNPAID.equals(status)
                && holdExpiresAt != null;
    }

    @Exclude
    public long getEffectiveHoldExpiresTimeMillis() {
        return getHoldExpiresTimeMillis();
    }

    @Exclude
    public boolean isRoomHoldExpired() {
        if (!hasRoomHoldTimer()) {
            return false;
        }
        long expiresAt = getEffectiveHoldExpiresTimeMillis();
        return expiresAt > 0L && expiresAt <= System.currentTimeMillis();
    }

    @Exclude
    public boolean hasElectricDetails() {
        return electricOldIndex != null
                || electricNewIndex != null
                || electricUnitPrice != null
                || electricSubtotal != null
                || electricAmount != null;
    }

    @Exclude
    public boolean hasWaterDetails() {
        return waterOldIndex != null
                || waterNewIndex != null
                || waterUnitPrice != null
                || waterSubtotal != null
                || waterEnvFee != null
                || waterAmount != null;
    }

    @Exclude
    public double getEffectiveElectricMultiplier() {
        return electricMultiplier != null && electricMultiplier > 0 ? electricMultiplier : 1.0;
    }

    @Exclude
    public Double getElectricUsage() {
        if (electricOldIndex == null || electricNewIndex == null) {
            return null;
        }
        return Math.max(0.0, electricNewIndex - electricOldIndex) * getEffectiveElectricMultiplier();
    }

    @Exclude
    public Double getEffectiveElectricSubtotal() {
        if (electricSubtotal != null) {
            return electricSubtotal;
        }
        Double usage = getElectricUsage();
        if (usage != null && electricUnitPrice != null) {
            return Math.round(usage * electricUnitPrice) * 1.0;
        }
        return null;
    }

    @Exclude
    public Double getEffectiveElectricVatAmount() {
        if (electricVatAmount != null) {
            return electricVatAmount;
        }
        Double sub = getEffectiveElectricSubtotal();
        if (sub != null && electricVatRate != null && electricVatRate > 0) {
            return Math.round(sub * electricVatRate / 100.0) * 1.0;
        }
        return null;
    }

    @Exclude
    public Double getEffectiveElectricRoomTotal() {
        Double sub = getEffectiveElectricSubtotal();
        if (sub != null) {
            Double vat = getEffectiveElectricVatAmount();
            return sub + (vat != null ? vat : 0.0);
        }
        return electricAmount;
    }

    @Exclude
    public Double getEffectiveElectricAmount() {
        if (electricAmount != null) {
            return electricAmount;
        }
        return getEffectiveElectricRoomTotal();
    }

    @Exclude
    public Double getWaterUsage() {
        if (waterOldIndex == null || waterNewIndex == null) {
            return null;
        }
        return Math.max(0.0, waterNewIndex - waterOldIndex);
    }

    @Exclude
    public Double getEffectiveWaterSubtotal() {
        if (waterSubtotal != null) {
            return waterSubtotal;
        }
        Double usage = getWaterUsage();
        if (usage != null && waterUnitPrice != null) {
            return Math.round(usage * waterUnitPrice) * 1.0;
        }
        return null;
    }

    @Exclude
    public Double getEffectiveWaterVatAmount() {
        if (waterVatAmount != null) {
            return waterVatAmount;
        }
        Double sub = getEffectiveWaterSubtotal();
        if (sub != null && waterVatRate != null && waterVatRate > 0) {
            double taxable = sub + (waterEnvFee != null ? waterEnvFee : 0.0);
            return Math.round(taxable * waterVatRate / 100.0) * 1.0;
        }
        return null;
    }

    @Exclude
    public Double getEffectiveWaterRoomTotal() {
        Double sub = getEffectiveWaterSubtotal();
        if (sub != null) {
            double env = waterEnvFee != null ? waterEnvFee : 0.0;
            Double vat = getEffectiveWaterVatAmount();
            return sub + env + (vat != null ? vat : 0.0);
        }
        return waterAmount;
    }

    @Exclude
    public Double getEffectiveWaterAmount() {
        if (waterAmount != null) {
            return waterAmount;
        }
        return getEffectiveWaterRoomTotal();
    }

    public String getFeeId() {
        return feeId;
    }

    public void setFeeId(String feeId) {
        this.feeId = feeId;
    }

    public String getIssuerUnit() {
        return issuerUnit;
    }

    public void setIssuerUnit(String issuerUnit) {
        this.issuerUnit = issuerUnit;
    }

    public String getTaxCode() {
        return taxCode;
    }

    public void setTaxCode(String taxCode) {
        this.taxCode = taxCode;
    }

    public String getInvoiceSerial() {
        return invoiceSerial;
    }

    public void setInvoiceSerial(String invoiceSerial) {
        this.invoiceSerial = invoiceSerial;
    }

    public String getStudentId() {
        return studentId;
    }

    public void setStudentId(String studentId) {
        this.studentId = studentId;
    }

    public String getStudentName() {
        return studentName;
    }

    public void setStudentName(String studentName) {
        this.studentName = studentName;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getFeeType() {
        return feeType;
    }

    public void setFeeType(String feeType) {
        this.feeType = feeType;
    }

    public String getBillingPeriod() {
        return billingPeriod;
    }

    public void setBillingPeriod(String billingPeriod) {
        this.billingPeriod = billingPeriod;
    }

    public String getPeriodStartDate() {
        return periodStartDate;
    }

    public void setPeriodStartDate(String periodStartDate) {
        this.periodStartDate = periodStartDate;
    }

    public String getPeriodEndDate() {
        return periodEndDate;
    }

    public void setPeriodEndDate(String periodEndDate) {
        this.periodEndDate = periodEndDate;
    }

    public Integer getBillingDays() {
        return billingDays;
    }

    public void setBillingDays(Integer billingDays) {
        this.billingDays = billingDays;
    }

    public String getBuilding() {
        return building;
    }

    public void setBuilding(String building) {
        this.building = building;
    }

    public String getRoomId() {
        return roomId;
    }

    public void setRoomId(String roomId) {
        this.roomId = roomId;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public Double getRoomTotalAmount() {
        return roomTotalAmount;
    }

    public void setRoomTotalAmount(Double roomTotalAmount) {
        this.roomTotalAmount = roomTotalAmount;
    }

    public String getAmountInWords() {
        return amountInWords;
    }

    public void setAmountInWords(String amountInWords) {
        this.amountInWords = amountInWords;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public Timestamp getDueDate() {
        return dueDate;
    }

    public void setDueDate(Timestamp dueDate) {
        this.dueDate = dueDate;
    }

    public Timestamp getHoldExpiresAt() {
        return holdExpiresAt;
    }

    public void setHoldExpiresAt(Timestamp holdExpiresAt) {
        this.holdExpiresAt = holdExpiresAt;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getTxRef() {
        return txRef;
    }

    public void setTxRef(String txRef) {
        this.txRef = txRef;
    }

    public String getAdminId() {
        return adminId;
    }

    public void setAdminId(String adminId) {
        this.adminId = adminId;
    }

    public String getAdminName() {
        return adminName;
    }

    public void setAdminName(String adminName) {
        this.adminName = adminName;
    }

    public String getCollectedNote() {
        return collectedNote;
    }

    public void setCollectedNote(String collectedNote) {
        this.collectedNote = collectedNote;
    }

    public Timestamp getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(Timestamp submittedAt) {
        this.submittedAt = submittedAt;
    }

    public Timestamp getCollectedAt() {
        return collectedAt;
    }

    public void setCollectedAt(Timestamp collectedAt) {
        this.collectedAt = collectedAt;
    }

    public Integer getRoomShareCount() {
        return roomShareCount;
    }

    public void setRoomShareCount(Integer roomShareCount) {
        this.roomShareCount = roomShareCount;
    }

    public String getElectricMeterCode() {
        return electricMeterCode;
    }

    public void setElectricMeterCode(String electricMeterCode) {
        this.electricMeterCode = electricMeterCode;
    }

    public Double getElectricOldIndex() {
        return electricOldIndex;
    }

    public void setElectricOldIndex(Double electricOldIndex) {
        this.electricOldIndex = electricOldIndex;
    }

    public Double getElectricNewIndex() {
        return electricNewIndex;
    }

    public void setElectricNewIndex(Double electricNewIndex) {
        this.electricNewIndex = electricNewIndex;
    }

    public Double getElectricMultiplier() {
        return electricMultiplier;
    }

    public void setElectricMultiplier(Double electricMultiplier) {
        this.electricMultiplier = electricMultiplier;
    }

    public Double getElectricUnitPrice() {
        return electricUnitPrice;
    }

    public void setElectricUnitPrice(Double electricUnitPrice) {
        this.electricUnitPrice = electricUnitPrice;
    }

    public Double getElectricSubtotal() {
        return electricSubtotal;
    }

    public void setElectricSubtotal(Double electricSubtotal) {
        this.electricSubtotal = electricSubtotal;
    }

    public Double getElectricVatRate() {
        return electricVatRate;
    }

    public void setElectricVatRate(Double electricVatRate) {
        this.electricVatRate = electricVatRate;
    }

    public Double getElectricVatAmount() {
        return electricVatAmount;
    }

    public void setElectricVatAmount(Double electricVatAmount) {
        this.electricVatAmount = electricVatAmount;
    }

    public Double getElectricAmount() {
        return electricAmount;
    }

    public void setElectricAmount(Double electricAmount) {
        this.electricAmount = electricAmount;
    }

    public String getWaterMeterCode() {
        return waterMeterCode;
    }

    public void setWaterMeterCode(String waterMeterCode) {
        this.waterMeterCode = waterMeterCode;
    }

    public Double getWaterOldIndex() {
        return waterOldIndex;
    }

    public void setWaterOldIndex(Double waterOldIndex) {
        this.waterOldIndex = waterOldIndex;
    }

    public Double getWaterNewIndex() {
        return waterNewIndex;
    }

    public void setWaterNewIndex(Double waterNewIndex) {
        this.waterNewIndex = waterNewIndex;
    }

    public Double getWaterUnitPrice() {
        return waterUnitPrice;
    }

    public void setWaterUnitPrice(Double waterUnitPrice) {
        this.waterUnitPrice = waterUnitPrice;
    }

    public Double getWaterSubtotal() {
        return waterSubtotal;
    }

    public void setWaterSubtotal(Double waterSubtotal) {
        this.waterSubtotal = waterSubtotal;
    }

    public Double getWaterEnvFee() {
        return waterEnvFee;
    }

    public void setWaterEnvFee(Double waterEnvFee) {
        this.waterEnvFee = waterEnvFee;
    }

    public Double getWaterVatRate() {
        return waterVatRate;
    }

    public void setWaterVatRate(Double waterVatRate) {
        this.waterVatRate = waterVatRate;
    }

    public Double getWaterVatAmount() {
        return waterVatAmount;
    }

    public void setWaterVatAmount(Double waterVatAmount) {
        this.waterVatAmount = waterVatAmount;
    }

    public Double getWaterAmount() {
        return waterAmount;
    }

    public void setWaterAmount(Double waterAmount) {
        this.waterAmount = waterAmount;
    }

    public List<FeeLineItem> getItems() {
        return items;
    }

    public void setItems(List<FeeLineItem> items) {
        this.items = items;
    }
}
