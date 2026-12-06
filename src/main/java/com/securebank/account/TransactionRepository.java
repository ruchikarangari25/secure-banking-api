package com.securebank.account;

import java.util.Optional;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {
    Optional<Transaction> findByInitiatedByAndIdempotencyKey(Long initiatedBy, String key);
    Page<Transaction> findByFromAccountOrToAccount(String from, String to, Pageable pageable);
}
