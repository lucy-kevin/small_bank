package com.example.smallbank;

import com.example.smallbank.accounts.AccountInfo;
import com.example.smallbank.accounts.AccountNotFoundException;
import com.example.smallbank.accounts.AccountService;
import com.example.smallbank.accounts.InsufficientFundsException;
import com.example.smallbank.transactions.TransferService;
import com.example.smallbank.users.UserInfo;
import com.example.smallbank.users.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class TransferTest {

    @Autowired
    private UserService userService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private TransferService transferService;

    @Test
    void successfulTransferMovesMoney() {
        UserInfo employer = userService.create("Employer");
        UserInfo applicant = userService.create("Applicant");

        AccountInfo employerAccount = accountService.open(employer.id(), 1_000_000L);
        AccountInfo applicantAccount = accountService.open(applicant.id(), 0L);

        transferService.transfer(employer.id(), applicant.id(), 400_000L);

        assertThat(accountService.getBalance(employerAccount.id())).isEqualTo(600_000L);
        assertThat(accountService.getBalance(applicantAccount.id())).isEqualTo(400_000L);
    }

    @Test
    void failedCreditUndoesTheDebit() {
        UserInfo employer = userService.create("Employer");
        UserInfo applicant = userService.create("Applicant");

        AccountInfo employerAccount = accountService.open(employer.id(), 1_000_000L);
        // applicant exists but has NO account

        assertThatThrownBy(() -> transferService.transfer(employer.id(), applicant.id(), 400_000L))
                .isInstanceOf(AccountNotFoundException.class)
                .hasMessage("No account for user " + applicant.id());

        assertThat(accountService.getBalance(employerAccount.id())).isEqualTo(1_000_000L);
    }

    @Test
    void notEnoughMoneyChangesNothing() {
        UserInfo employer = userService.create("Employer");
        UserInfo applicant = userService.create("Applicant");

        AccountInfo employerAccount = accountService.open(employer.id(), 100L);
        AccountInfo applicantAccount = accountService.open(applicant.id(), 0L);

        assertThatThrownBy(() -> transferService.transfer(employer.id(), applicant.id(), 400_000L))
                .isInstanceOf(InsufficientFundsException.class)
                .hasMessage("Not enough money in account " + employerAccount.id());

        assertThat(accountService.getBalance(employerAccount.id())).isEqualTo(100L);
        assertThat(accountService.getBalance(applicantAccount.id())).isEqualTo(0L);
    }
}

