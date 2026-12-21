package com.example.registration;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class LocationHelperTest {
    @Test
    public void approximate_roundsToTwoDecimals() {
        assertEquals(43.67, LocationHelper.approximate(43.670670), 0.0);
        assertEquals(-79.79, LocationHelper.approximate(-79.791290), 0.0);
    }

    @Test
    public void approximate_neverExposesExactPosition() {
        double exact = 43.6532601;
        assertEquals(43.65, LocationHelper.approximate(exact), 0.0);
    }

    @Test
    public void approximate_keepsEdgesInRange() {
        assertEquals(90.0, LocationHelper.approximate(89.999), 0.0);
        assertEquals(-180.0, LocationHelper.approximate(-180.0), 0.0);
        assertEquals(0.0, LocationHelper.approximate(0.004), 0.0);
    }
}
