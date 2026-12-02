package com.example.smallbank.accounts;

public class AccountNotFoundException extends RuntimeException {

    public AccountNotFoundException(Long userId) {
        super("No account for user " + userId);
    }
}

