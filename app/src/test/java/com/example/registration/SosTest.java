package com.example.registration;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class SosTest {
    @Test
    public void emergencyNumberByCountry() {
        assertEquals("911", Sos.emergencyNumber("US"));
        assertEquals("911", Sos.emergencyNumber("ca"));
        assertEquals("000", Sos.emergencyNumber("AU"));
        assertEquals("111", Sos.emergencyNumber("NZ"));
        assertEquals("112", Sos.emergencyNumber("GB"));
        assertEquals("112", Sos.emergencyNumber(""));
        assertEquals("112", Sos.emergencyNumber(null));
    }

    @Test
    public void helpMessageHasAMapsLinkWithDotDecimals() {
        assertEquals("I need help. My location: https://maps.google.com/?q=43.67067,-79.79129",
                Sos.helpMessage(43.670670, -79.791290));
    }

    @Test
    public void helpMessageWithoutLocationStillAsksForHelp() {
        assertEquals("I need help. I could not get my location.", Sos.helpMessage(null, null));
    }
}
