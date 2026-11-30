package edu.itc.shop.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import edu.itc.shop.domain.AuditType;
import edu.itc.shop.domain.RefreshToken;
import edu.itc.shop.domain.UserAccount;
import edu.itc.shop.repository.RefreshTokenRepository;
import edu.itc.shop.repository.UserAccountRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RefreshTokenService {

    private static final Duration TTL = Duration.ofDays(7);

    private final RefreshTokenRepository tokens;
    private final UserAccountRepository accounts;
    private final AuditService audit;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public RefreshTokenService(RefreshTokenRepository tokens, UserAccountRepository accounts, AuditService audit,
            ApplicationEventPublisher events, Clock clock) {
        this.tokens = tokens;
        this.accounts = accounts;
        this.audit = audit;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public String issue(String username) {
        return create(username, UUID.randomUUID(), clock.instant()).raw();
    }

    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public Rotation rotate(String raw) {
        String hash = hash(raw);
        UserAccount account = lockOwner(hash);
        RefreshToken current = tokens.findByTokenHash(hash).orElseThrow(InvalidRefreshTokenException::new);
        Instant now = clock.instant();
        // A replaced token remains identifiable even after logout or expiry.
        if (current.getReplacedBy() != null) {
            tokens.revokeFamily(current.getFamilyId(), now);
            audit.record(AuditType.REFRESH_REUSE_DETECTED, account.getUsername(), "Family " + current.getFamilyId());
            throw new InvalidRefreshTokenException();
        }
        if (current.getRevokedAt() != null || !now.isBefore(current.getExpiresAt())
                || !account.isEnabled() || account.isLocked(now)) {
            throw new InvalidRefreshTokenException();
        }
        Issued next = create(account.getUsername(), current.getFamilyId(), now);
        current.replaceWith(next.token().getId(), now);
        events.publishEvent(new AuditService.CommittedEvent(AuditType.TOKEN_REFRESHED,
                account.getUsername(), "Family " + current.getFamilyId()));
        List<String> roles = account.getRoles().stream().map(role -> "ROLE_" + role.name()).sorted().toList();
        return new Rotation(account.getUsername(), roles, next.raw());
    }

    @Transactional
    public void logout(String raw) {
        String hash = hash(raw);
        UserAccount account = lockOwner(hash);
        RefreshToken token = tokens.findByTokenHash(hash).orElseThrow(InvalidRefreshTokenException::new);
        if (tokens.revokeFamily(token.getFamilyId(), clock.instant()) > 0) {
            events.publishEvent(new AuditService.CommittedEvent(AuditType.LOGOUT,
                    account.getUsername(), "Family " + token.getFamilyId()));
        }
    }

    public long lifetimeSeconds() {
        return TTL.toSeconds();
    }

    private UserAccount lockOwner(String hash) {
        // Read only the username before locking, then load the token after the previous request commits.
        return tokens.findOwner(hash).flatMap(accounts::lockByUsername).orElseThrow(InvalidRefreshTokenException::new);
    }

    private Issued create(String username, UUID family, Instant now) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        RefreshToken token = tokens.save(new RefreshToken(hash(raw), username, family, now.plus(TTL)));
        return new Issued(raw, token);
    }

    private static String hash(String raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }

    private record Issued(String raw, RefreshToken token) {
        @Override
        public String toString() { return "Issued[redacted]"; }
    }

    public record Rotation(String username, List<String> roles, String raw) {
        @Override
        public String toString() { return "Rotation[username=" + username + "]"; }
    }
}
