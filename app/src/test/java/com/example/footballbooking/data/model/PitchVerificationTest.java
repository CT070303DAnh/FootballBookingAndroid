package com.example.footballbooking.data.model;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PitchVerificationTest {

    @Test
    public void isCompleteRequiresAllThreeHttpsUrls() {
        PitchVerification pv = new PitchVerification();
        assertFalse(pv.isComplete());

        pv.setCccdFrontUrl("https://firebasestorage.googleapis.com/v0/b/x/o/front.jpg");
        pv.setCccdBackUrl("https://firebasestorage.googleapis.com/v0/b/x/o/back.jpg");
        assertFalse(pv.isComplete());

        pv.setLegalDocUrl("http://insecure.local/doc.jpg");
        assertFalse(pv.isComplete());

        pv.setLegalDocUrl("https://firebasestorage.googleapis.com/v0/b/x/o/legal.jpg");
        assertTrue(pv.isComplete());
    }
}
