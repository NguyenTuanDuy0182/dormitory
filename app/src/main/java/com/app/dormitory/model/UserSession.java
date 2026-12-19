package com.app.dormitory.model;

import com.google.firebase.firestore.PropertyName;

public class UserSession {

    private String uid;
    private String cccd;
    private String email;
    private String role;
    private String profileId;
    private String name;
    private boolean isHmcMember;
    private String dob;
    private String gender;
    private String school;
    private String major;
    private String academicYear;
    private String phone;
    private String address;
    private String avatarUrl;
    private String cccdFrontUrl;
    private String cccdBackUrl;

    public UserSession() {
    }

    public UserSession(String uid, String cccd, String email, String role,
                       String profileId, String name, boolean isHmcMember) {
        this.uid = uid;
        this.cccd = cccd;
        this.email = email;
        this.role = role;
        this.profileId = profileId;
        this.name = name;
        this.isHmcMember = isHmcMember;
    }

    public String getUid() {
        return uid;
    }

    public void setUid(String uid) {
        this.uid = uid;
    }

    public String getCccd() {
        return cccd;
    }

    public void setCccd(String cccd) {
        this.cccd = cccd;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getProfileId() {
        return profileId;
    }

    public void setProfileId(String profileId) {
        this.profileId = profileId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    @PropertyName("isHmcMember")
    public boolean isHmcMember() {
        return isHmcMember;
    }

    @PropertyName("isHmcMember")
    public void setHmcMember(boolean hmcMember) {
        isHmcMember = hmcMember;
    }

    public String getDob() {
        return dob;
    }

    public void setDob(String dob) {
        this.dob = dob;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public String getSchool() {
        return school;
    }

    public void setSchool(String school) {
        this.school = school;
    }

    public String getMajor() {
        return major;
    }

    public void setMajor(String major) {
        this.major = major;
    }

    public String getAcademicYear() {
        return academicYear;
    }

    public void setAcademicYear(String academicYear) {
        this.academicYear = academicYear;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public void setAvatarUrl(String avatarUrl) {
        this.avatarUrl = avatarUrl;
    }

    public String getCccdFrontUrl() {
        return cccdFrontUrl;
    }

    public void setCccdFrontUrl(String cccdFrontUrl) {
        this.cccdFrontUrl = cccdFrontUrl;
    }

    public String getCccdBackUrl() {
        return cccdBackUrl;
    }

    public void setCccdBackUrl(String cccdBackUrl) {
        this.cccdBackUrl = cccdBackUrl;
    }
}
