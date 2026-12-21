package com.example.registration;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class UserTimeTest {
    @Test
    public void price_matchesPrototype() {
        assertEquals(8.13, UserTime.price(1), 1e-9);
        assertEquals(13.26, UserTime.price(2), 1e-9);
        assertEquals(64.56, UserTime.price(12), 1e-9);
    }

    @Test
    public void clampHours_staysInRange() {
        assertEquals(1, UserTime.clampHours(0));
        assertEquals(12, UserTime.clampHours(13));
        assertEquals(5, UserTime.clampHours(5));
    }
}
