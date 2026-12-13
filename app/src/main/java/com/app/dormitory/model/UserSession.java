package com.app.dormitory.model;

import com.google.firebase.firestore.PropertyName;

public class UserSession {

    private String uid;
    private String email;
    private String role;
    private String profileId;
    private String name;
    private boolean isHmcMember;

    public UserSession() {
    }

    public UserSession(String uid, String email, String role, String profileId, String name, boolean isHmcMember) {
        this.uid = uid;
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
}
