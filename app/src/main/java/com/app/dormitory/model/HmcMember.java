package com.app.dormitory.model;

import com.app.dormitory.core.Constants;

public class HmcMember {

    private String memberId;
    private String studentId;
    private String studentName;
    private String wardenId;
    private String wing;
    private String floor;
    private String contact;

    public HmcMember() {
    }

    public String getMemberId() {
        return memberId;
    }

    public void setMemberId(String memberId) {
        this.memberId = memberId;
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

    public String getWardenId() {
        return wardenId;
    }

    public void setWardenId(String wardenId) {
        this.wardenId = wardenId;
    }

    public String getWing() {
        return wing;
    }

    public void setWing(String wing) {
        this.wing = wing;
    }

    public String getFloor() {
        return floor;
    }

    public void setFloor(String floor) {
        this.floor = floor;
    }

    public String getContact() {
        return contact;
    }

    public void setContact(String contact) {
        this.contact = contact;
    }

    public StaffMember toStaffMember() {
        StaffMember dto = new StaffMember();
        dto.setId(memberId);
        dto.setRole(Constants.ROLE_HMC);
        dto.setName(studentName != null && !studentName.isEmpty() ? studentName : studentId);
        dto.setStudentId(studentId);
        dto.setManagerId(wardenId);
        dto.setWing(wing);
        dto.setFloor(floor);
        dto.setContact(contact);
        return dto;
    }
}
