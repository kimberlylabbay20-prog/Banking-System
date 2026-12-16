package com.kbank.ui.model;

import java.util.List;

/**
 * Paged transaction payload shared by the admin and customer transaction
 * endpoints. The backend returns the same {@code TransactionPageResponse}
 * shape from GET /api/admin/transactions and
 * GET /api/accounts/{accountId}/transactions.
 */
public class TransactionPage {

    private List<AdminTransaction> transactions;
    private long totalElements;
    private int totalPages;
    private int page;
    private int size;

    public TransactionPage() {
    }

    public List<AdminTransaction> getTransactions() {
        return transactions == null ? List.of() : transactions;
    }

    public void setTransactions(List<AdminTransaction> transactions) {
        this.transactions = transactions;
    }

    public long getTotalElements() {
        return totalElements;
    }

    public void setTotalElements(long totalElements) {
        this.totalElements = totalElements;
    }

    public int getTotalPages() {
        return totalPages;
    }

    public void setTotalPages(int totalPages) {
        this.totalPages = totalPages;
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }

    public int getSize() {
        return size;
    }

    public void setSize(int size) {
        this.size = size;
    }
}