package com.example.registration;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CompleteProfileTest {
    @Test
    public void phoneMustBeTenDigits() {
        assertTrue(CompleteProfile.validPhone("4165550123"));
        assertFalse(CompleteProfile.validPhone("416555012"));
        assertFalse(CompleteProfile.validPhone("+14165550123"));
        assertFalse(CompleteProfile.validPhone(null));
    }
}
