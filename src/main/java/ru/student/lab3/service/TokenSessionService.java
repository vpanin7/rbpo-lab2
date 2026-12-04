package ru.student.lab3.service;

import io.jsonwebtoken.JwtException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ru.student.lab3.exception.ApiException;
import ru.student.lab3.model.SessionStatus;
import ru.student.lab3.model.UserSession;
import ru.student.lab3.repository.UserSessionRepository;
import ru.student.lab3.security.Accounts;
import ru.student.lab3.security.JwtTokens;

@Service
public class TokenSessionService {
    private final Accounts accounts;
    private final PasswordEncoder passwords;
    private final JwtTokens jwt;
    private final UserSessionRepository sessions;

    public TokenSessionService(Accounts accounts, PasswordEncoder passwords,
                               JwtTokens jwt, UserSessionRepository sessions) {
        this.accounts = accounts;
        this.passwords = passwords;
        this.jwt = jwt;
        this.sessions = sessions;
    }

    @Transactional
    public TokenPair login(String username, String password, String deviceId) {
        require(username, "username");
        require(password, "password");
        try {
            var account = accounts.loadUserByUsername(username);
            if (account.isEnabled() && password.getBytes(StandardCharsets.UTF_8).length <= 72
                    && passwords.matches(password, account.getPassword())) {
                return issue(account.getUsername(), deviceId);
            }
        } catch (UsernameNotFoundException ignored) {
            // Отсутствующий аккаунт и неверный пароль получают одинаковый ответ.
        }
        throw new ApiException(HttpStatus.UNAUTHORIZED, "Неверные учётные данные");
    }

    @Transactional
    public TokenPair register(String name, String email, String password, String deviceId) {
        require(name, "name");
        require(email, "email");
        require(password, "password");
        var user = accounts.register(name, email, password);
        return issue(user.email(), deviceId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Optional<TokenPair> rotate(String refreshToken) {
        require(refreshToken, "refreshToken");
        String subject;
        try {
            subject = jwt.refreshSubject(refreshToken);
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }

        var session = sessions.lockByRefreshToken(refreshToken).orElse(null);
        if (session == null || !subject.equals(session.username())
                || !session.refreshTokenExpiry().isAfter(Instant.now())) {
            return Optional.empty();
        }
        if (session.status() == SessionStatus.USED) {
            sessions.updateStatus(session.id(), SessionStatus.REVOKED);
            // Отказ в HTTP формируется после завершения транзакции.
            return Optional.empty();
        }
        if (session.status() != SessionStatus.ACTIVE) {
            return Optional.empty();
        }
        try {
            var account = accounts.loadUserByUsername(subject);
            if (!account.isEnabled() || !subject.equals(account.getUsername())) {
                return Optional.empty();
            }
        } catch (UsernameNotFoundException ex) {
            return Optional.empty();
        }

        sessions.updateStatus(session.id(), SessionStatus.USED);
        return Optional.of(issue(subject, session.deviceId()));
    }

    private TokenPair issue(String username, String deviceId) {
        var access = jwt.access(username);
        var refresh = jwt.refresh(username);
        sessions.insert(new UserSession(UUID.randomUUID(), username, deviceId, access.value(),
                refresh.value(), access.expiry(), refresh.expiry(), SessionStatus.ACTIVE));
        return new TokenPair(access.value(), refresh.value());
    }

    private void require(String value, String field) {
        if (value == null || value.isBlank()) {
            throw ApiException.badRequest("Укажите " + field);
        }
    }

    public record TokenPair(String accessToken, String refreshToken) {
        @Override public String toString() { return "TokenPair[hidden]"; }
    }
}
