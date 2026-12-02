package com.example.smallbank.accounts;

public class InsufficientFundsException extends RuntimeException {

    public InsufficientFundsException(Long accountId) {
        super("Not enough money in account " + accountId);
    }
}

