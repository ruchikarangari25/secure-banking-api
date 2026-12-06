package com.securebank.account;

import com.securebank.common.ApiException;
import jakarta.persistence.*;
import java.math.BigDecimal;
import org.springframework.http.HttpStatus;

@Entity
public class Account {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true)
    private String accountNumber;
    @Column(nullable = false)
    private Long ownerId;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance = BigDecimal.ZERO.setScale(2);

    protected Account() {}

    Account(String accountNumber, Long ownerId) {
        this.accountNumber = accountNumber; this.ownerId = ownerId;
    }

    void credit(BigDecimal amount) { balance = balance.add(amount); }

    void debit(BigDecimal amount) {
        if (balance.compareTo(amount) < 0)
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Insufficient funds");
        balance = balance.subtract(amount);
    }

    public Long getId() { return id; }
    public String getAccountNumber() { return accountNumber; }
    public Long getOwnerId() { return ownerId; }
    public BigDecimal getBalance() { return balance; }
}
