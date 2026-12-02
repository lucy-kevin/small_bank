package com.example.smallbank;

import com.example.smallbank.accounts.AccountInfo;
import com.example.smallbank.accounts.AccountService;
import com.example.smallbank.accounts.InsufficientFundsException;
import com.example.smallbank.users.UserInfo;
import com.example.smallbank.users.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("postgres")
class ConcurrentWithdrawalTest {

    private static final int ROUNDS = 20;

    @Autowired
    private UserService userService;

    @Autowired
    private AccountService accountService;

    @Test
    void doubleWithdrawalMustNotBothSucceed() throws Exception {
        List<Integer> successesPerRound = new ArrayList<>();
        int roundsWithBothSucceeding = 0;

        for (int round = 1; round <= ROUNDS; round++) {
            UserInfo user = userService.create("concurrent-user-" + round + "-" + System.nanoTime());
            AccountInfo account = accountService.open(user.id(), 500_000L);

            CyclicBarrier barrier = new CyclicBarrier(2);
            ExecutorService pool = Executors.newFixedThreadPool(2);
            try {
                Callable<Boolean> withdraw = () -> {
                    barrier.await();
                    try {
                        accountService.debit(account.id(), 400_000L);
                        return true;
                    } catch (InsufficientFundsException e) {
                        return false;
                    }
                };

                Future<Boolean> first = pool.submit(withdraw);
                Future<Boolean> second = pool.submit(withdraw);

                int successes = 0;
                int failures = 0;
                for (Future<Boolean> f : List.of(first, second)) {
                    if (f.get(30, TimeUnit.SECONDS)) {
                        successes++;
                    } else {
                        failures++;
                    }
                }

                long finalBalance = accountService.getBalance(account.id());
                System.out.printf("round %2d: successes=%d failures=%d finalBalance=%d%n",
                        round, successes, failures, finalBalance);

                successesPerRound.add(successes);
                if (successes == 2) {
                    roundsWithBothSucceeding++;
                }
            } finally {
                pool.shutdownNow();
            }
        }

        System.out.printf("rounds where both calls succeeded: %d of %d%n",
                roundsWithBothSucceeding, ROUNDS);

        assertThat(successesPerRound)
                .as("successful debit calls per round (list index = round - 1); each round must have exactly 1")
                .containsOnly(1);
    }
}
