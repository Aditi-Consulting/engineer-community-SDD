package com.aditi.timeoff.model;

/**
 * Represents an employee with an annual time-off balance.
 * Balance is mutable — reduced on approval, restored on cancellation of an approved request.
 */
public class Employee {

    private String id;
    private String name;
    private int remainingBalanceDays;

    public Employee(String id, String name, int remainingBalanceDays) {
        this.id = id;
        this.name = name;
        this.remainingBalanceDays = remainingBalanceDays;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public int getRemainingBalanceDays() { return remainingBalanceDays; }
    public void setRemainingBalanceDays(int remainingBalanceDays) {
        this.remainingBalanceDays = remainingBalanceDays;
    }
}
