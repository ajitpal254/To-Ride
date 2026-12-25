package com.example.registration;

/** Helpers for Trips/<id> records, which the payment server writes. */
final class Trips {
    static final int MIN_RATING = 1;
    static final int MAX_RATING = 5;

    private Trips() {}

    static boolean validRating(int rating) {
        return rating >= MIN_RATING && rating <= MAX_RATING;
    }

    static final int MIN_REPORT = 5;
    static final int MAX_REPORT = 500;

    /** Matches the rules: 5 to 500 characters. */
    static boolean validReportText(String text) {
        return text != null && text.length() >= MIN_REPORT && text.length() <= MAX_REPORT;
    }

    /** Booked until the rider ends it or the paid hours run out. Matches the server. */
    static boolean active(long startedAt, long hours, boolean ended, long now) {
        return !ended && now < startedAt + hours * 3_600_000L;
    }

    /** "★★★☆☆" for a 0-5 rating. */
    static String stars(int rating) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= MAX_RATING; i++) sb.append(i <= rating ? '★' : '☆');
        return sb.toString();
    }
}
