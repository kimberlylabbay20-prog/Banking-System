package com.kbank.ui.util;

import com.kbank.ui.api.ApiException;
import javafx.application.Platform;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Runs blocking API work off the JavaFX Application Thread and delivers the
 * result back on it. Errors are reduced to safe messages before they reach
 * the UI.
 */
public final class Async {

    private Async() {
    }

    public static <T> void call(Supplier<T> work,
                                Consumer<T> onSuccess,
                                Consumer<ApiException> onError) {
        Thread worker = new Thread(() -> {
            T result = null;
            ApiException error = null;
            try {
                result = work.get();
            } catch (ApiException e) {
                error = e;
            } catch (Exception e) {
                error = new ApiException(-1, "An unexpected problem occurred. Please try again.");
            }
            final T value = result;
            final ApiException apiError = error;
            Platform.runLater(() -> {
                if (apiError == null) {
                    onSuccess.accept(value);
                } else {
                    onError.accept(apiError);
                }
            });
        }, "kbank-api-worker");
        worker.setDaemon(true);
        worker.start();
    }
}