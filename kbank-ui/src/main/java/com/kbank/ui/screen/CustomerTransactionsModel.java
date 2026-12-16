package com.kbank.ui.screen;

import com.kbank.ui.model.AdminTransaction;
import com.kbank.ui.model.TransactionPage;

import java.util.ArrayList;
import java.util.List;

/**
 * Presentation state for a page of customer transactions. Free of JavaFX so
 * the loading/empty/ready/error and pagination transitions can be unit tested.
 * <p>
 * Page numbers come from the backend response and are never guessed. The
 * model only reports whether navigation is possible and what to display.
 */
public final class CustomerTransactionsModel {

    public enum State {
        LOADING,
        EMPTY,
        READY,
        ERROR
    }

    private State state = State.LOADING;
    private List<AdminTransaction> transactions = List.of();
    private int page;
    private int size;
    private int totalPages;
    private long totalElements;
    private String errorMessage;

    public State state() {
        return state;
    }

    public List<AdminTransaction> transactions() {
        return transactions;
    }

    public int page() {
        return page;
    }

    public int size() {
        return size;
    }

    public int totalPages() {
        return totalPages;
    }

    public long totalElements() {
        return totalElements;
    }

    public String errorMessage() {
        return errorMessage;
    }

    /** One-based page number for display. */
    public int displayPage() {
        return Math.max(0, page) + 1;
    }

    /** At least one page is shown even when the backend reports none. */
    public int displayTotalPages() {
        return Math.max(1, totalPages);
    }

    public boolean hasPrevious() {
        return (state == State.READY || state == State.EMPTY) && page > 0;
    }

    public boolean hasNext() {
        return (state == State.READY || state == State.EMPTY)
                && page < displayTotalPages() - 1;
    }

    public void loading() {
        state = State.LOADING;
        transactions = List.of();
        errorMessage = null;
    }

    public void loaded(TransactionPage data) {
        List<AdminTransaction> safe = new ArrayList<>();
        if (data != null && data.getTransactions() != null) {
            for (AdminTransaction transaction : data.getTransactions()) {
                if (transaction != null) {
                    safe.add(transaction);
                }
            }
        }
        transactions = List.copyOf(safe);

        page = data == null ? 0 : Math.max(0, data.getPage());
        size = data == null ? 0 : Math.max(0, data.getSize());
        totalPages = data == null ? 0 : Math.max(0, data.getTotalPages());
        totalElements = data == null ? 0 : Math.max(0, data.getTotalElements());
        errorMessage = null;
        state = transactions.isEmpty() ? State.EMPTY : State.READY;
    }

    public void failed(String message) {
        state = State.ERROR;
        transactions = List.of();
        errorMessage = message == null || message.isBlank()
                ? "Something went wrong. Please try again."
                : message;
    }
}
