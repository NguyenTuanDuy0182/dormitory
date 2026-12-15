package com.app.dormitory.model;

import java.util.Objects;

public class GuestRoomBooking {

    private String bookingId;
    private String requesterId;
    private String requesterName;
    private String requestedRoomId;
    private String allocatedRoomId;
    private String bookingDate;
    private int duration;
    private String approvalStatus;
    private String wardenId;

    public GuestRoomBooking() {
    }

    public GuestRoomBooking(
            String bookingId,
            String requesterId,
            String requesterName,
            String requestedRoomId,
            String allocatedRoomId,
            String bookingDate,
            int duration,
            String approvalStatus,
            String wardenId
    ) {
        this.bookingId = bookingId;
        this.requesterId = requesterId;
        this.requesterName = requesterName;
        this.requestedRoomId = requestedRoomId;
        this.allocatedRoomId = allocatedRoomId;
        this.bookingDate = bookingDate;
        this.duration = duration;
        this.approvalStatus = approvalStatus;
        this.wardenId = wardenId;
    }

    public String getBookingId() {
        return bookingId;
    }

    public void setBookingId(String bookingId) {
        this.bookingId = bookingId;
    }

    public String getRequesterId() {
        return requesterId;
    }

    public void setRequesterId(String requesterId) {
        this.requesterId = requesterId;
    }

    public String getRequesterName() {
        return requesterName;
    }

    public void setRequesterName(String requesterName) {
        this.requesterName = requesterName;
    }

    public String getRequestedRoomId() {
        return requestedRoomId;
    }

    public void setRequestedRoomId(String requestedRoomId) {
        this.requestedRoomId = requestedRoomId;
    }

    public String getAllocatedRoomId() {
        return allocatedRoomId;
    }

    public void setAllocatedRoomId(String allocatedRoomId) {
        this.allocatedRoomId = allocatedRoomId;
    }

    public String getBookingDate() {
        return bookingDate;
    }

    public void setBookingDate(String bookingDate) {
        this.bookingDate = bookingDate;
    }

    public int getDuration() {
        return duration;
    }

    public void setDuration(int duration) {
        this.duration = duration;
    }

    public String getApprovalStatus() {
        return approvalStatus;
    }

    public void setApprovalStatus(String approvalStatus) {
        this.approvalStatus = approvalStatus;
    }

    public String getWardenId() {
        return wardenId;
    }

    public void setWardenId(String wardenId) {
        this.wardenId = wardenId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof GuestRoomBooking)) {
            return false;
        }
        GuestRoomBooking that = (GuestRoomBooking) o;
        return duration == that.duration
                && Objects.equals(bookingId, that.bookingId)
                && Objects.equals(requesterId, that.requesterId)
                && Objects.equals(requesterName, that.requesterName)
                && Objects.equals(requestedRoomId, that.requestedRoomId)
                && Objects.equals(allocatedRoomId, that.allocatedRoomId)
                && Objects.equals(bookingDate, that.bookingDate)
                && Objects.equals(approvalStatus, that.approvalStatus)
                && Objects.equals(wardenId, that.wardenId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                bookingId,
                requesterId,
                requesterName,
                requestedRoomId,
                allocatedRoomId,
                bookingDate,
                duration,
                approvalStatus,
                wardenId
        );
    }
}
