package com.app.dormitory.model;

import com.app.dormitory.core.Constants;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Exclude;

import java.util.Date;

public class Fee {

    private String feeId;
    private String studentId;
    private String studentName;
    private double amount;
    private Timestamp dueDate;
    private String status;
    private String paymentMethod;
    private String txRef;
    private String adminId;
    private String adminName;
    private String collectedNote;
    private Timestamp submittedAt;
    private Timestamp collectedAt;

    public Fee() {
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
    public long getCollectedTimeMillis() {
        return collectedAt != null ? collectedAt.toDate().getTime() : 0L;
    }

    @Exclude
    public boolean isOverdue() {
        return !Constants.STATUS_PAID.equals(status)
                && dueDate != null
                && dueDate.toDate().getTime() < System.currentTimeMillis();
    }

    public String getFeeId() {
        return feeId;
    }

    public void setFeeId(String feeId) {
        this.feeId = feeId;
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

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public Timestamp getDueDate() {
        return dueDate;
    }

    public void setDueDate(Timestamp dueDate) {
        this.dueDate = dueDate;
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
}
