package com.securebank.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    record RegisterRequest(@NotBlank @Email String email, @NotNull @Size(min = 8, max = 64) String password) {}
    record LoginRequest(@NotBlank String email, @NotBlank String password) {}
    record RefreshRequest(@NotBlank String refreshToken) {}

    private final AuthService auth;

    AuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED)
    void register(@Valid @RequestBody RegisterRequest r) { auth.register(r.email(), r.password()); }

    @PostMapping("/login")
    AuthService.Tokens login(@Valid @RequestBody LoginRequest r) { return auth.login(r.email(), r.password()); }

    @PostMapping("/refresh")
    AuthService.Tokens refresh(@Valid @RequestBody RefreshRequest r) { return auth.refresh(r.refreshToken()); }

    @PostMapping("/logout") @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(@Valid @RequestBody RefreshRequest r) { auth.logout(r.refreshToken()); }
}
