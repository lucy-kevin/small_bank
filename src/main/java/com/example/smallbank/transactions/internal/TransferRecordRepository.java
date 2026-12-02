package com.example.smallbank.transactions.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TransferRecordRepository extends JpaRepository<TransferRecordEntity, Long> {
    Optional<TransferRecordEntity> findByIdempotencyKey(String idempotencyKey);
}
