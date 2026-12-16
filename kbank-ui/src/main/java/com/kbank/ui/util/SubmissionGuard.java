package com.kbank.ui.util;

/**
 * Small UI-thread guard that prevents a second submit while the first request
 * is still in flight. Buttons are disabled as well, but this guard protects
 * against duplicate events that can arrive before a layout pass.
 */
public final class SubmissionGuard {

    private boolean running;

    /**
     * @return {@code true} when the caller may start the operation; {@code false}
     *         when an operation is already running
     */
    public boolean begin() {
        if (running) {
            return false;
        }
        running = true;
        return true;
    }

    public void finish() {
        running = false;
    }

    public boolean isRunning() {
        return running;
    }
}
