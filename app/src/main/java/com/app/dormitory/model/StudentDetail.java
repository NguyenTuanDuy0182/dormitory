package com.app.dormitory.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class StudentDetail {

    private final Student student;
    @Nullable
    private final Room room;
    @Nullable
    private final Vehicle vehicle;

    public StudentDetail(@NonNull Student student, @Nullable Room room, @Nullable Vehicle vehicle) {
        this.student = student;
        this.room = room;
        this.vehicle = vehicle;
    }

    @NonNull
    public Student getStudent() {
        return student;
    }

    @Nullable
    public Room getRoom() {
        return room;
    }

    @Nullable
    public Vehicle getVehicle() {
        return vehicle;
    }
}
