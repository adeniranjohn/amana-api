package com.amana.api.common;

public final class Names {

    private Names() {}

    /** "Emeka Okafor" becomes "Emeka O.", for showing people in public without their full name. */
    public static String shortName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "";
        }
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0];
        }
        return parts[0] + " " + parts[parts.length - 1].charAt(0) + ".";
    }
}
