package com.app.dormitory.model;

import java.util.Objects;

public class FacilityAppointment {

    private String appointmentId;
    private String studentId;
    private String studentName;
    private String type;
    private String date;
    private String time;
    private int duration;
    private String status;
    private String supervisorId;
    private String reviewReason;

    public FacilityAppointment() {
    }

    public FacilityAppointment(
            String appointmentId,
            String studentId,
            String studentName,
            String type,
            String date,
            String time,
            int duration,
            String status,
            String supervisorId,
            String reviewReason
    ) {
        this.appointmentId = appointmentId;
        this.studentId = studentId;
        this.studentName = studentName;
        this.type = type;
        this.date = date;
        this.time = time;
        this.duration = duration;
        this.status = status;
        this.supervisorId = supervisorId;
        this.reviewReason = reviewReason;
    }

    public String getAppointmentId() {
        return appointmentId;
    }

    public void setAppointmentId(String appointmentId) {
        this.appointmentId = appointmentId;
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

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public String getTime() {
        return time;
    }

    public void setTime(String time) {
        this.time = time;
    }

    public int getDuration() {
        return duration;
    }

    public void setDuration(int duration) {
        this.duration = duration;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getSupervisorId() {
        return supervisorId;
    }

    public void setSupervisorId(String supervisorId) {
        this.supervisorId = supervisorId;
    }

    public String getReviewReason() {
        return reviewReason;
    }

    public void setReviewReason(String reviewReason) {
        this.reviewReason = reviewReason;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof FacilityAppointment)) {
            return false;
        }
        FacilityAppointment that = (FacilityAppointment) o;
        return duration == that.duration
                && Objects.equals(appointmentId, that.appointmentId)
                && Objects.equals(studentId, that.studentId)
                && Objects.equals(studentName, that.studentName)
                && Objects.equals(type, that.type)
                && Objects.equals(date, that.date)
                && Objects.equals(time, that.time)
                && Objects.equals(status, that.status)
                && Objects.equals(supervisorId, that.supervisorId)
                && Objects.equals(reviewReason, that.reviewReason);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                appointmentId,
                studentId,
                studentName,
                type,
                date,
                time,
                duration,
                status,
                supervisorId,
                reviewReason
        );
    }
}
