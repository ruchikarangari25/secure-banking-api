package com.securebank.account;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "transactions",
       uniqueConstraints = @UniqueConstraint(columnNames = {"initiatedBy", "idempotencyKey"}))
public class Transaction {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String fromAccount; // null for deposits
    @Column(nullable = false)
    private String toAccount;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;
    @Column(nullable = false)
    private Long initiatedBy;
    @Column(nullable = false)
    private String idempotencyKey;
    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected Transaction() {}

    Transaction(String from, String to, BigDecimal amount, Long initiatedBy, String key) {
        this.fromAccount = from; this.toAccount = to; this.amount = amount;
        this.initiatedBy = initiatedBy; this.idempotencyKey = key;
    }

    public Long getId() { return id; }
    public String getFromAccount() { return fromAccount; }
    public String getToAccount() { return toAccount; }
    public BigDecimal getAmount() { return amount; }
    public Instant getCreatedAt() { return createdAt; }
}
