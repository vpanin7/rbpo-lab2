package ru.student.lab3.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

import org.springframework.web.bind.annotation.*;

import ru.student.lab3.security.AccountPrincipal;
import ru.student.lab3.security.Accounts;
import ru.student.lab3.exception.ApiException;
import ru.student.lab3.service.TokenSessionService;
import ru.student.lab3.service.TokenSessionService.TokenPair;

@RestController
public class AuthController {
    private final Accounts accounts;
    private final TokenSessionService tokens;

    public AuthController(Accounts accounts, TokenSessionService tokens) {
        this.accounts = accounts;
        this.tokens = tokens;
    }

    public record Registration(String name, String email, String password, String deviceId) {
        @Override public String toString() { return "Registration[password=hidden]"; }
    }
    public record Login(@com.fasterxml.jackson.annotation.JsonAlias({"email", "login"}) String username,
                        String password, String deviceId) {
        @Override public String toString() { return "Login[password=hidden]"; }
    }
    public record Refresh(String refreshToken) {
        @Override public String toString() { return "Refresh[token=hidden]"; }
    }
    public record Profile(long userId, String email, String role) {}
    public record AccountState(Boolean enabled) {}

    @PostMapping("/auth/register")
    public ResponseEntity<TokenPair> register(@RequestBody Registration form) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(tokens.register(form.name(), form.email(), form.password(), form.deviceId()));
    }

    @PostMapping("/auth/login")
    public ResponseEntity<TokenPair> login(@RequestBody Login form) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(tokens.login(form.username(), form.password(), form.deviceId()));
    }

    @PostMapping("/auth/refresh")
    public ResponseEntity<TokenPair> refresh(@RequestBody Refresh form) {
        var pair = tokens.rotate(form.refreshToken()).orElseThrow(
                () -> new ApiException(HttpStatus.UNAUTHORIZED, "Недействительная refresh-сессия"));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(pair);
    }

    @GetMapping("/api/auth/me")
    public Profile me(@AuthenticationPrincipal AccountPrincipal user) {
        return new Profile(user.getUserId(), user.getUsername(), user.getRole());
    }

    @PatchMapping("/api/users/{id}/account")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void account(@PathVariable long id, @RequestBody AccountState state) {
        if (state.enabled() == null) {
            throw ru.student.lab3.exception.ApiException.badRequest("Укажите enabled");
        }
        accounts.setEnabled(id, state.enabled());
    }
}
