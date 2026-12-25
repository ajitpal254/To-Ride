package com.example.registration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TripsTest {
    @Test
    public void ratingMustBeOneToFive() {
        assertFalse(Trips.validRating(0));
        assertTrue(Trips.validRating(1));
        assertTrue(Trips.validRating(5));
        assertFalse(Trips.validRating(6));
    }

    @Test
    public void starsFillToTheRating() {
        assertEquals("★★★☆☆", Trips.stars(3));
        assertEquals("☆☆☆☆☆", Trips.stars(0));
        assertEquals("★★★★★", Trips.stars(5));
    }

    @Test
    public void reportTextMustBeFiveToFiveHundredChars() {
        assertFalse(Trips.validReportText(null));
        assertFalse(Trips.validReportText("hi"));
        assertTrue(Trips.validReportText("brake"));
        assertTrue(Trips.validReportText("x".repeat(500)));
        assertFalse(Trips.validReportText("x".repeat(501)));
    }

    @Test
    public void rideIsActiveUntilEndedOrExpired() {
        assertTrue(Trips.active(0, 1, false, 3_599_999));
        assertFalse(Trips.active(0, 1, false, 3_600_000));
        assertFalse(Trips.active(0, 1, true, 1));
    }
}
