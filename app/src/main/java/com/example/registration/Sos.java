package com.example.registration;

import java.util.Locale;

/** Pure helpers for the SOS screen. */
final class Sos {
    private Sos() {}

    /** Local emergency number for an ISO country code. 112 works on any GSM network, so it is the fallback. */
    static String emergencyNumber(String country) {
        if (country == null) return "112";
        switch (country.toUpperCase(Locale.ROOT)) {
            case "US":
            case "CA":
                return "911";
            case "AU":
                return "000";
            case "NZ":
                return "111";
            default:
                return "112";
        }
    }

    /** Text to send to a contact; the link opens in any maps app. Null location sends the plain request. */
    static String helpMessage(Double lat, Double lon) {
        if (lat == null || lon == null) return "I need help. I could not get my location.";
        return String.format(Locale.US, "I need help. My location: https://maps.google.com/?q=%.5f,%.5f", lat, lon);
    }
}
