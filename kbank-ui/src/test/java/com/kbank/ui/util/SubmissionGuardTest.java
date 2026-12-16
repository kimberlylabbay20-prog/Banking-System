package com.kbank.ui.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies duplicate submissions are blocked until the first one finishes.
 */
class SubmissionGuardTest {

    @Test
    void startsIdle() {
        SubmissionGuard guard = new SubmissionGuard();

        assertFalse(guard.isRunning());
    }

    @Test
    void secondBeginIsRejectedWhileRunning() {
        SubmissionGuard guard = new SubmissionGuard();

        assertTrue(guard.begin());
        assertTrue(guard.isRunning());
        assertFalse(guard.begin());
        assertTrue(guard.isRunning());
    }

    @Test
    void finishAllowsTheNextSubmission() {
        SubmissionGuard guard = new SubmissionGuard();
        assertTrue(guard.begin());

        guard.finish();

        assertFalse(guard.isRunning());
        assertTrue(guard.begin());
    }
}
