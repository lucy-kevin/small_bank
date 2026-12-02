package com.example.smallbank;

import com.example.smallbank.accounts.AccountInfo;
import com.example.smallbank.accounts.AccountService;
import com.example.smallbank.transactions.TransferService;
import com.example.smallbank.users.UserInfo;
import com.example.smallbank.users.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("postgres")
class ConcurrentIdempotentTransferTest {

    private static final int ROUNDS = 20;

    @Autowired
    private UserService userService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private TransferService transferService;

    @Test
    void sameKeyTwiceInARowMovesMoneyOnce() {
        UserInfo employer = userService.create("Employer");
        UserInfo applicant = userService.create("Applicant");

        AccountInfo employerAccount = accountService.open(employer.id(), 1_000_000L);
        AccountInfo applicantAccount = accountService.open(applicant.id(), 0L);

        String key = UUID.randomUUID().toString();
        transferService.transfer(key, employer.id(), applicant.id(), 400_000L);
        transferService.transfer(key, employer.id(), applicant.id(), 400_000L);

        assertThat(accountService.getBalance(employerAccount.id())).isEqualTo(600_000L);
        assertThat(accountService.getBalance(applicantAccount.id())).isEqualTo(400_000L);
    }

    @Test
    void sameKeyAtTheSameInstantMovesMoneyOnce() throws Exception {
        Map<String, Integer> outcomeCounts = new TreeMap<>();

        try {
            for (int round = 1; round <= ROUNDS; round++) {
                UserInfo employer = userService.create("employer-" + round + "-" + System.nanoTime());
                UserInfo applicant = userService.create("applicant-" + round + "-" + System.nanoTime());

                AccountInfo employerAccount = accountService.open(employer.id(), 1_000_000L);
                AccountInfo applicantAccount = accountService.open(applicant.id(), 0L);

                String key = UUID.randomUUID().toString();
                CyclicBarrier barrier = new CyclicBarrier(2);
                ExecutorService pool = Executors.newFixedThreadPool(2);
                List<String> outcomes = new ArrayList<>();
                try {
                    Callable<String> transfer = () -> {
                        barrier.await();
                        try {
                            transferService.transfer(key, employer.id(), applicant.id(), 400_000L);
                            return "returned normally";
                        } catch (RuntimeException e) {
                            return e.getClass().getSimpleName();
                        }
                    };

                    Future<String> first = pool.submit(transfer);
                    Future<String> second = pool.submit(transfer);
                    for (Future<String> f : List.of(first, second)) {
                        String outcome = f.get(30, TimeUnit.SECONDS);
                        outcomes.add(outcome);
                        outcomeCounts.merge(outcome, 1, Integer::sum);
                    }
                } finally {
                    pool.shutdownNow();
                }

                long employerBalance = accountService.getBalance(employerAccount.id());
                long applicantBalance = accountService.getBalance(applicantAccount.id());
                System.out.printf("round %2d: outcomes=%s employerBalance=%d applicantBalance=%d%n",
                        round, outcomes, employerBalance, applicantBalance);

                assertThat(employerBalance)
                        .as("employer balance after round %d (exactly one transfer of 400,000)", round)
                        .isEqualTo(600_000L);
                assertThat(applicantBalance)
                        .as("applicant balance after round %d (exactly one transfer of 400,000)", round)
                        .isEqualTo(400_000L);
            }
        } finally {
            System.out.println("outcome counts across all calls:");
            outcomeCounts.forEach((outcome, count) ->
                    System.out.printf("  %s: %d%n", outcome, count));
        }
    }
}
