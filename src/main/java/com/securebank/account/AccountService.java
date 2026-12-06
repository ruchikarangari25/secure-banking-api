package com.securebank.account;

import com.securebank.common.ApiException;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AccountService {
    private final AccountRepository accounts;
    private final TransactionRepository transactions;
    private final SecureRandom random = new SecureRandom();

    AccountService(AccountRepository accounts, TransactionRepository transactions) {
        this.accounts = accounts; this.transactions = transactions;
    }

    public Account open(Long userId) {
        String number = String.format("%012d", random.nextLong(1_000_000_000_000L));
        return accounts.save(new Account(number, userId));
    }

    @Transactional(readOnly = true)
    public List<Account> list(Long userId) { return accounts.findByOwnerId(userId); }

    public Transaction transfer(Long userId, String from, String to, BigDecimal amount, String key) {
        if (from.equals(to)) throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot transfer to the same account");

        // Always lock in the same order so opposite transfers cannot deadlock.
        boolean fromFirst = from.compareTo(to) < 0;
        Account first = lock(fromFirst ? from : to);
        Account second = lock(fromFirst ? to : from);
        Account source = fromFirst ? first : second;
        Account target = fromFirst ? second : first;
        requireOwner(source, userId);

        // Checked after locking, so two retries of one request cannot both pass.
        var previous = transactions.findByInitiatedByAndIdempotencyKey(userId, key);
        if (previous.isPresent()) return replay(previous.get(), from, to, amount);

        source.debit(amount);
        target.credit(amount);
        return transactions.save(new Transaction(from, to, amount, userId, key));
    }

    public Transaction deposit(Long adminId, String to, BigDecimal amount, String key) {
        Account target = lock(to);
        var previous = transactions.findByInitiatedByAndIdempotencyKey(adminId, key);
        if (previous.isPresent()) return replay(previous.get(), null, to, amount);
        target.credit(amount);
        return transactions.save(new Transaction(null, to, amount, adminId, key));
    }

    @Transactional(readOnly = true)
    public Page<Transaction> history(Long userId, String number, int page, int size) {
        Account account = accounts.findByAccountNumber(number).orElseThrow(this::notFound);
        requireOwner(account, userId);
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
            Sort.by(Sort.Direction.DESC, "id"));
        return transactions.findByFromAccountOrToAccount(number, number, pageable);
    }

    private Transaction replay(Transaction t, String from, String to, BigDecimal amount) {
        if (!Objects.equals(t.getFromAccount(), from) || !t.getToAccount().equals(to)
                || t.getAmount().compareTo(amount) != 0)
            throw new ApiException(HttpStatus.CONFLICT, "Idempotency key reused with different details");
        return t;
    }

    private Account lock(String number) { return accounts.lockByNumber(number).orElseThrow(this::notFound); }

    // 404 rather than 403, so account numbers of other users are not confirmed.
    private void requireOwner(Account a, Long userId) {
        if (!a.getOwnerId().equals(userId)) throw notFound();
    }

    private ApiException notFound() { return new ApiException(HttpStatus.NOT_FOUND, "Account not found"); }
}
