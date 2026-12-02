package com.example.smallbank.accounts;

import com.example.smallbank.accounts.internal.AccountEntity;
import com.example.smallbank.accounts.internal.AccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final AccountRepository accountRepository;

    public AccountService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Transactional
    public AccountInfo open(Long userId, long openingBalance) {
        AccountEntity account = new AccountEntity(userId, openingBalance);
        AccountEntity saved = accountRepository.save(account);
        return new AccountInfo(saved.getId(), saved.getUserId(), saved.getBalance());
    }

    @Transactional(readOnly = true)
    public AccountInfo accountOfUser(Long userId) {
        return accountRepository.findByUserId(userId)
                .map(account -> new AccountInfo(account.getId(), account.getUserId(), account.getBalance()))
                .orElseThrow(() -> new AccountNotFoundException(userId));
    }

    @Transactional(readOnly = true)
    public long getBalance(Long accountId) {
        return accountRepository.findById(accountId)
                .map(AccountEntity::getBalance)
                .orElseThrow();
    }

    @Transactional
    public void debit(Long accountId, long amount) {
        AccountEntity account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow();
        if (account.getBalance() < amount) {
            throw new InsufficientFundsException(accountId);
        }
        account.setBalance(account.getBalance() - amount);
        accountRepository.save(account);
    }

    @Transactional
    public void credit(Long accountId, long amount) {
        AccountEntity account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow();
        account.setBalance(account.getBalance() + amount);
        accountRepository.save(account);
    }

    @Transactional
    public void debitOptimistic(Long accountId, long amount) {
        AccountEntity account = accountRepository.findById(accountId)
                .orElseThrow();
        if (account.getBalance() < amount) {
            throw new InsufficientFundsException(accountId);
        }
        account.setBalance(account.getBalance() - amount);
        accountRepository.save(account);
    }
}

