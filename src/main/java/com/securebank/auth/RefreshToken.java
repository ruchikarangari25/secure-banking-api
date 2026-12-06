package com.securebank.auth;

import com.securebank.user.User;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
public class RefreshToken {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true)
    private String tokenHash;
    @ManyToOne(optional = false)
    private User user;
    private Instant expiresAt;

    protected RefreshToken() {}

    RefreshToken(String tokenHash, User user, Instant expiresAt) {
        this.tokenHash = tokenHash; this.user = user; this.expiresAt = expiresAt;
    }

    User getUser() { return user; }
    boolean isExpired() { return expiresAt.isBefore(Instant.now()); }
}
