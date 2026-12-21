package com.example.registration;

/** Helpers for Trips/<id> records, which the payment server writes. */
final class Trips {
    static final int MIN_RATING = 1;
    static final int MAX_RATING = 5;

    private Trips() {}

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
