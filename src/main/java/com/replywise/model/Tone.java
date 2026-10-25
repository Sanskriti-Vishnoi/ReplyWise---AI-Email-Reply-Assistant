package com.replywise.model;

public enum Tone {
    PROFESSIONAL("Professional", "professional, clear and polite"),
    FRIENDLY("Friendly", "warm, friendly and conversational"),
    FORMAL("Formal", "formal and respectful, suitable for official correspondence"),
    CONCISE("Concise", "brief and direct, only a few sentences");

    private final String label;
    private final String description;

    Tone(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String getLabel() { return label; }
    public String getDescription() { return description; }
}
