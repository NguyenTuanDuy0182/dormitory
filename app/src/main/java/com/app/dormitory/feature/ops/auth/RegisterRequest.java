package com.app.dormitory.feature.ops.auth;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class RegisterRequest {

    public final String cccd;
    public final String name;
    public final String profileId;
    public final String dob;
    public final String gender;
    public final String school;
    public final String major;
    public final String academicYear;
    public final String phone;
    public final String address;
    public final String email;
    public final String password;
    @Nullable
    public final byte[] cccdFrontBytes;
    @Nullable
    public final byte[] cccdBackBytes;
    @Nullable
    public final byte[] avatarBytes;

    public RegisterRequest(@NonNull String cccd, @NonNull String name, @NonNull String profileId,
                           @NonNull String dob, @NonNull String gender, @NonNull String school,
                           @NonNull String major, @NonNull String academicYear, @NonNull String phone,
                           @NonNull String address, @NonNull String email, @NonNull String password,
                           @Nullable byte[] cccdFrontBytes, @Nullable byte[] cccdBackBytes,
                           @Nullable byte[] avatarBytes) {
        this.cccd = cccd.trim();
        this.name = name.trim();
        this.profileId = profileId.trim();
        this.dob = dob.trim();
        this.gender = gender.trim();
        this.school = school.trim();
        this.major = major.trim();
        this.academicYear = academicYear.trim();
        this.phone = phone.trim();
        this.address = address.trim();
        this.email = email.trim();
        this.password = password;
        this.cccdFrontBytes = cccdFrontBytes;
        this.cccdBackBytes = cccdBackBytes;
        this.avatarBytes = avatarBytes;
    }
}
