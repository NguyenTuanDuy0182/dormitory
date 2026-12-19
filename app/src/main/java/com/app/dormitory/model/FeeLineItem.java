package com.app.dormitory.model;

/**
 * Line-item breakdown entry stored inside a dormitory fee invoice.
 */
public class FeeLineItem {

    private String name;
    private String detail;
    private double amount;

    public FeeLineItem() {
    }

    public FeeLineItem(String name, String detail, double amount) {
        this.name = name;
        this.detail = detail;
        this.amount = amount;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDetail() {
        return detail;
    }

    public void setDetail(String detail) {
        this.detail = detail;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }
}

