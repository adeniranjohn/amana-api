package com.amana.api.worker;

/** Languages Amana supports on WhatsApp, and that workers list on their profile. */
public enum SpokenLanguage {
    ENGLISH("English"),
    PIDGIN("Pidgin"),
    HAUSA("Hausa"),
    YORUBA("Yoruba"),
    IGBO("Igbo");

    private final String label;

    SpokenLanguage(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
