package com.example.smallbank.transactions;

import com.example.smallbank.accounts.AccountInfo;
import com.example.smallbank.accounts.AccountService;
import com.example.smallbank.transactions.internal.TransferRecordEntity;
import com.example.smallbank.transactions.internal.TransferRecordRepository;
import com.example.smallbank.users.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransferService {

    private final UserService userService;
    private final AccountService accountService;
    private final TransferRecordRepository transferRecords;

    public TransferService(UserService userService, AccountService accountService,
                           TransferRecordRepository transferRecords) {
        this.userService = userService;
        this.accountService = accountService;
        this.transferRecords = transferRecords;
    }

    @Transactional
    public void transfer(Long fromUserId, Long toUserId, long amount) {
        // a) check both users exist via UserService.getUser(...).orElseThrow()
        userService.getUser(fromUserId).orElseThrow();
        userService.getUser(toUserId).orElseThrow();

        // b) from = accounts.accountOfUser(fromUserId)
        AccountInfo from = accountService.accountOfUser(fromUserId);

        // c) accounts.debit(from.id(), amount)
        accountService.debit(from.id(), amount);

        // d) to = accounts.accountOfUser(toUserId)
        // Deliberately resolved after the debit so that if looking up the recipient's account fails,
        // the transaction rolls back and undoes the preceding debit.
        AccountInfo to = accountService.accountOfUser(toUserId);

        // e) accounts.credit(to.id(), amount)
        accountService.credit(to.id(), amount);
    }

    @Transactional
    public void transfer(String idempotencyKey, Long fromUserId, Long toUserId, long amount) {
        // A repeated key is a retry of a transfer that already happened: do nothing.
        if (transferRecords.findByIdempotencyKey(idempotencyKey).isPresent()) {
            return;
        }
        transfer(fromUserId, toUserId, amount);
        // The unique constraint on idempotencyKey is the safety net for two concurrent requests
        // with the same key: the loser's insert fails here and the whole transaction rolls back.
        transferRecords.saveAndFlush(new TransferRecordEntity(idempotencyKey, fromUserId, toUserId, amount));
    }
}

