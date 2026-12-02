package com.example.smallbank;

import com.example.smallbank.accounts.AccountInfo;
import com.example.smallbank.accounts.AccountService;
import com.example.smallbank.accounts.InsufficientFundsException;
import com.example.smallbank.users.UserInfo;
import com.example.smallbank.users.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("postgres")
class ConcurrentOptimisticWithdrawalTest {

    private static final int ROUNDS = 20;

    @Autowired
    private UserService userService;

    @Autowired
    private AccountService accountService;

    @Test
    void doubleWithdrawalOptimisticMustNotBothSucceed() throws Exception {
        List<Integer> successesPerRound = new ArrayList<>();
        List<Long> finalBalancesPerRound = new ArrayList<>();
        Map<String, Integer> failureTypeCounts = new TreeMap<>();

        for (int round = 1; round <= ROUNDS; round++) {
            UserInfo user = userService.create("optimistic-user-" + round + "-" + System.nanoTime());
            AccountInfo account = accountService.open(user.id(), 500_000L);

            CyclicBarrier barrier = new CyclicBarrier(2);
            ExecutorService pool = Executors.newFixedThreadPool(2);
            try {
                Callable<String> withdraw = () -> {
                    barrier.await();
                    try {
                        accountService.debitOptimistic(account.id(), 400_000L);
                        return "SUCCESS";
                    } catch (InsufficientFundsException e) {
                        return e.getClass().getSimpleName();
                    } catch (ObjectOptimisticLockingFailureException e) {
                        return e.getClass().getSimpleName();
                    }
                };

                Future<String> first = pool.submit(withdraw);
                Future<String> second = pool.submit(withdraw);

                int successes = 0;
                List<String> failures = new ArrayList<>();
                for (Future<String> f : List.of(first, second)) {
                    String outcome = f.get(30, TimeUnit.SECONDS);
                    if ("SUCCESS".equals(outcome)) {
                        successes++;
                    } else {
                        failures.add(outcome);
                        failureTypeCounts.merge(outcome, 1, Integer::sum);
                    }
                }

                long finalBalance = accountService.getBalance(account.id());
                System.out.printf("round %2d: successes=%d failures=%d failureTypes=%s finalBalance=%d%n",
                        round, successes, failures.size(), failures, finalBalance);

                successesPerRound.add(successes);
                finalBalancesPerRound.add(finalBalance);
            } finally {
                pool.shutdownNow();
            }
        }

        System.out.println("failure type counts across all rounds:");
        failureTypeCounts.forEach((type, count) ->
                System.out.printf("  %s: %d%n", type, count));

        assertThat(successesPerRound)
                .as("successful debit calls per round (list index = round - 1); each round must have exactly 1")
                .containsOnly(1);
        assertThat(finalBalancesPerRound)
                .as("final balance per round (list index = round - 1); each round must end at 100000")
                .containsOnly(100_000L);
    }
}
