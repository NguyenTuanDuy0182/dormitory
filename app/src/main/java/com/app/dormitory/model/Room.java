package com.app.dormitory.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.app.dormitory.core.Constants;

public class Room {

    private String roomId;
    private String wing;
    private String type;
    private int capacity;
    private int currentCount;
    private String occupancyStatus;

    public Room() {
    }

    public Room(String roomId, String wing, String type, int capacity,
                int currentCount, String occupancyStatus) {
        this.roomId = roomId;
        this.wing = wing;
        this.type = type;
        this.capacity = capacity;
        this.currentCount = currentCount;
        this.occupancyStatus = occupancyStatus;
    }

    @NonNull
    public static String formatType(@Nullable String type) {
        if (Constants.ROOM_TYPE_6_STUDENTS.equals(type)) {
            return "Phòng 6 sinh viên";
        }
        if (Constants.ROOM_TYPE_8_STUDENTS.equals(type)) {
            return "Phòng 8 sinh viên";
        }
        if (Constants.ROOM_TYPE_SERVICE_4.equals(type)) {
            return "Phòng dịch vụ 4 sinh viên";
        }
        if (Constants.ROOM_TYPE_GUEST.equals(type)) {
            return "Phòng khách";
        }
        return type != null ? type : "Chưa rõ";
    }

    public String getRoomId() {
        return roomId;
    }

    public void setRoomId(String roomId) {
        this.roomId = roomId;
    }

    public String getWing() {
        return wing;
    }

    public void setWing(String wing) {
        this.wing = wing;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public int getCapacity() {
        return capacity;
    }

    public void setCapacity(int capacity) {
        this.capacity = capacity;
    }

    public int getCurrentCount() {
        return currentCount;
    }

    public void setCurrentCount(int currentCount) {
        this.currentCount = currentCount;
    }

    public String getOccupancyStatus() {
        return occupancyStatus;
    }

    public void setOccupancyStatus(String occupancyStatus) {
        this.occupancyStatus = occupancyStatus;
    }
}
