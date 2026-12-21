package com.settleup.entity;

public enum ExpenseCategory {
    FOOD("Food"),
    TRAVEL("Travel"),
    SHOPPING("Shopping"),
    TRANSPORT("Transport"),
    ACCOMMODATION("Accommodation"),
    ENTERTAINMENT("Entertainment"),
    UTILITIES("Utilities"),
    OTHER("Other");

    private final String displayName;

    ExpenseCategory(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
