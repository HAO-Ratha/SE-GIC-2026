package edu.itc.shop.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import edu.itc.shop.config.JwtConfig;
import edu.itc.shop.config.SecurityProps;
import edu.itc.shop.repository.UserAccountRepository;
import edu.itc.shop.web.dto.TokenResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AuthenticationManager authentication;
    private final UserAccountRepository accounts;
    private final RefreshTokenService refreshTokens;
    private final JwtEncoder encoder;
    private final SecurityProps settings;
    private final Clock clock;

    public AuthService(AuthenticationManager authentication, UserAccountRepository accounts,
            RefreshTokenService refreshTokens, JwtEncoder encoder, SecurityProps settings, Clock clock) {
        this.authentication = authentication;
        this.accounts = accounts;
        this.refreshTokens = refreshTokens;
        this.encoder = encoder;
        this.settings = settings;
        this.clock = clock;
    }

    @Transactional(noRollbackFor = AuthenticationException.class)
    public TokenResponse login(String username, String password) {
        // Serialize the credential check and the event-driven counter update for this account.
        accounts.lockByUsername(username);
        var user = authentication.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(username, password));
        List<String> roles = user.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_")).sorted().toList();
        return issue(user.getName(), roles, refreshTokens.issue(user.getName()));
    }

    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public TokenResponse refresh(String raw) {
        RefreshTokenService.Rotation rotation = refreshTokens.rotate(raw);
        return issue(rotation.username(), rotation.roles(), rotation.raw());
    }

    private TokenResponse issue(String username, List<String> roles, String refreshToken) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(JwtConfig.ISSUER)
                .subject(username)
                .issuedAt(now)
                .expiresAt(now.plus(settings.accessTokenTtl()))
                .claim("roles", roles)
                .id(UUID.randomUUID().toString())
                .build();
        String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        return new TokenResponse(token, "Bearer", settings.accessTokenTtl().toSeconds(),
                refreshToken, refreshTokens.lifetimeSeconds());
    }
}
