package com.example.registration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Map;

import org.junit.Test;

public class TripsTest {
    @Test
    public void newTripHasEveryFieldTheRulesRequire() {
        Map<String, Object> t = Trips.newTrip("renter", "lender", 3, 18.39);
        assertEquals("renter", t.get("renterUid"));
        assertEquals("lender", t.get("lenderUid"));
        assertEquals(3, t.get("hours"));
        assertEquals(18.39, (double) t.get("amount"), 0.0001);
        assertTrue(t.containsKey("startedAt"));
        assertEquals(5, t.size());
    }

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
}
