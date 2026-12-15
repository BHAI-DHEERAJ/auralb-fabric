package com.auralb.client.module;

public enum Category {
    COMBAT("Combat", 0xFFFF6B6B),
    RENDER("Render", 0xFF66D9EF),
    MOVEMENT("Movement", 0xFFF9E2AF),
    WORLD("World", 0xFFA6E3A1),
    CLIENT("Client", 0xFFCBA6F7);

    private final String label;
    private final int color;

    Category(String label, int color) {
        this.label = label;
        this.color = color;
    }

    public String getLabel() {
        return label;
    }

    public int getColor() {
        return color;
    }
}
