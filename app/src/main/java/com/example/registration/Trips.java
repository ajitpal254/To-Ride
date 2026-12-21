package com.example.registration;

import com.google.firebase.database.ServerValue;

import java.util.HashMap;
import java.util.Map;

/** Shape of a paid rental under Trips/&lt;id&gt;. Must match firebase/database.rules.json. */
final class Trips {
    static final int MIN_RATING = 1;
    static final int MAX_RATING = 5;

    private Trips() {}

    static Map<String, Object> newTrip(String renterUid, String lenderUid, int hours, double amount) {
        Map<String, Object> trip = new HashMap<>();
        trip.put("renterUid", renterUid);
        trip.put("lenderUid", lenderUid);
        trip.put("hours", hours);
        trip.put("amount", amount);
        trip.put("startedAt", ServerValue.TIMESTAMP);
        return trip;
    }

    static boolean validRating(int rating) {
        return rating >= MIN_RATING && rating <= MAX_RATING;
    }

    /** "★★★☆☆" for a 0-5 rating. */
    static String stars(int rating) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= MAX_RATING; i++) sb.append(i <= rating ? '★' : '☆');
        return sb.toString();
    }
}
