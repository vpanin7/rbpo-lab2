package ru.student.lab3.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.filter.OncePerRequestFilter;

public class JwtAccessFilter extends OncePerRequestFilter {
    private final JwtTokens jwt;
    private final Accounts accounts;

    public JwtAccessFilter(JwtTokens jwt, Accounts accounts) {
        this.jwt = jwt;
        this.accounts = accounts;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            try {
                String subject = jwt.accessSubject(header.substring(7));
                var account = accounts.loadUserByUsername(subject);
                if (account.isEnabled() && subject.equals(account.getUsername())) {
                    var auth = UsernamePasswordAuthenticationToken.authenticated(
                            account, null, account.getAuthorities());
                    var context = SecurityContextHolder.createEmptyContext();
                    context.setAuthentication(auth);
                    SecurityContextHolder.setContext(context);
                }
            } catch (JwtException | IllegalArgumentException | UsernameNotFoundException ignored) {
                // На защищённом маршруте отсутствие аутентификации даст 401.
            }
        }
        chain.doFilter(request, response);
    }
}
