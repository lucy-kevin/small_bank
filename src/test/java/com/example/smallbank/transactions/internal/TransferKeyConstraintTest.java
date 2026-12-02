package com.example.smallbank.transactions.internal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("postgres")
class TransferKeyConstraintTest {

    @Autowired
    private TransferRecordRepository transferRecords;

    @Test
    void duplicateIdempotencyKeyIsRejectedByUniqueConstraint() {
        String key = "same-key-" + UUID.randomUUID();

        transferRecords.saveAndFlush(new TransferRecordEntity(key, 1L, 2L, 400_000L));

        RuntimeException thrown = null;
        try {
            transferRecords.saveAndFlush(new TransferRecordEntity(key, 1L, 2L, 400_000L));
        } catch (RuntimeException e) {
            thrown = e;
        }

        assertThat(thrown).as("second insert with the same key must throw").isNotNull();
        System.out.println("second insert with same key threw: " + thrown.getClass().getName());
        assertThat(thrown).isInstanceOf(DataIntegrityViolationException.class);

        long recordsWithKey = transferRecords.findAll().stream()
                .filter(r -> key.equals(r.getIdempotencyKey()))
                .count();
        assertThat(recordsWithKey).isEqualTo(1L);
    }
}
