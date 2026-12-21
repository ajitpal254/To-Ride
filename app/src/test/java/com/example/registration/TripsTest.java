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
}
