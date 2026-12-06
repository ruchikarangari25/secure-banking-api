package com.securebank.account;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AccountController {
    record TransferRequest(@NotBlank String fromAccount, @NotBlank String toAccount,
                           @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount) {}
    record DepositRequest(@NotBlank String toAccount,
                          @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount) {}
    record AccountView(String accountNumber, BigDecimal balance) {
        static AccountView of(Account a) { return new AccountView(a.getAccountNumber(), a.getBalance()); }
    }
    record TransactionView(Long id, String fromAccount, String toAccount, BigDecimal amount, Instant createdAt) {
        static TransactionView of(Transaction t) {
            return new TransactionView(t.getId(), t.getFromAccount(), t.getToAccount(), t.getAmount(), t.getCreatedAt());
        }
    }
    record PageView(List<TransactionView> items, int page, long total) {}

    private final AccountService service;

    AccountController(AccountService service) { this.service = service; }

    @PostMapping("/accounts") @ResponseStatus(HttpStatus.CREATED)
    AccountView open(@AuthenticationPrincipal Jwt jwt) { return AccountView.of(service.open(userId(jwt))); }

    @GetMapping("/accounts")
    List<AccountView> list(@AuthenticationPrincipal Jwt jwt) {
        return service.list(userId(jwt)).stream().map(AccountView::of).toList();
    }

    @GetMapping("/accounts/{number}/transactions")
    PageView history(@AuthenticationPrincipal Jwt jwt, @PathVariable("number") String number,
                     @RequestParam(name = "page", defaultValue = "0") int page,
                     @RequestParam(name = "size", defaultValue = "20") int size) {
        var result = service.history(userId(jwt), number, page, size);
        return new PageView(result.map(TransactionView::of).getContent(), result.getNumber(), result.getTotalElements());
    }

    @PostMapping("/transfers")
    TransactionView transfer(@AuthenticationPrincipal Jwt jwt,
                             @RequestHeader("Idempotency-Key") String key,
                             @Valid @RequestBody TransferRequest r) {
        return TransactionView.of(service.transfer(userId(jwt), r.fromAccount(), r.toAccount(), r.amount(), key));
    }

    @PostMapping("/admin/deposits")
    TransactionView deposit(@AuthenticationPrincipal Jwt jwt,
                            @RequestHeader("Idempotency-Key") String key,
                            @Valid @RequestBody DepositRequest r) {
        return TransactionView.of(service.deposit(userId(jwt), r.toAccount(), r.amount(), key));
    }

    private static Long userId(Jwt jwt) { return Long.valueOf(jwt.getSubject()); }
}
