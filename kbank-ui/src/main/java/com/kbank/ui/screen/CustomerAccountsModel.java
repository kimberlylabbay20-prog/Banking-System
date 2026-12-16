package com.kbank.ui.screen;

import com.kbank.ui.model.CustomerAccount;

import java.util.ArrayList;
import java.util.List;

/**
 * Presentation state for the customer accounts list. Free of JavaFX so the
 * loading/empty/ready/error transitions can be unit tested.
 */
public final class CustomerAccountsModel {

    public enum State {
        LOADING,
        EMPTY,
        READY,
        ERROR
    }

    private State state = State.LOADING;
    private List<CustomerAccount> accounts = List.of();
    private String errorMessage;

    public State state() {
        return state;
    }

    public List<CustomerAccount> accounts() {
        return accounts;
    }

    public String errorMessage() {
        return errorMessage;
    }

    public int activeCount() {
        return countMatching(AccountFilter.ACTIVE);
    }

    public int frozenCount() {
        return countMatching(AccountFilter.FROZEN);
    }

    public int closedCount() {
        return countMatching(AccountFilter.CLOSED);
    }

    public void loading() {
        state = State.LOADING;
        accounts = List.of();
        errorMessage = null;
    }

    public void loaded(List<CustomerAccount> loadedAccounts) {
        List<CustomerAccount> safe = new ArrayList<>();
        if (loadedAccounts != null) {
            for (CustomerAccount account : loadedAccounts) {
                if (account != null) {
                    safe.add(account);
                }
            }
        }
        accounts = List.copyOf(safe);
        errorMessage = null;
        state = accounts.isEmpty() ? State.EMPTY : State.READY;
    }

    public void failed(String message) {
        state = State.ERROR;
        accounts = List.of();
        errorMessage = message == null || message.isBlank()
                ? "Something went wrong. Please try again."
                : message;
    }

    private int countMatching(AccountFilter filter) {
        return (int) accounts.stream().filter(filter::matches).count();
    }

    private enum AccountFilter {
        ACTIVE {
            @Override
            boolean matches(CustomerAccount account) {
                return account.isActive();
            }
        },
        FROZEN {
            @Override
            boolean matches(CustomerAccount account) {
                return account.isFrozen();
            }
        },
        CLOSED {
            @Override
            boolean matches(CustomerAccount account) {
                return account.isClosed();
            }
        };

        abstract boolean matches(CustomerAccount account);
    }
}
