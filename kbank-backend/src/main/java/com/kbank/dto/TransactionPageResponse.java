package com.kbank.dto;

import java.util.List;

public class TransactionPageResponse {

    private List<TransactionResponse> transactions;
    private long totalElements;
    private int totalPages;
    private int page;
    private int size;

    public static TransactionPageResponse from(List<TransactionResponse> transactions,
                                               long totalElements,
                                               int totalPages,
                                               int page,
                                               int size) {
        TransactionPageResponse response = new TransactionPageResponse();
        response.setTransactions(transactions);
        response.setTotalElements(totalElements);
        response.setTotalPages(totalPages);
        response.setPage(page);
        response.setSize(size);
        return response;
    }

    public List<TransactionResponse> getTransactions() {
        return transactions;
    }

    public void setTransactions(List<TransactionResponse> transactions) {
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