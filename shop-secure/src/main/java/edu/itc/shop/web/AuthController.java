package edu.itc.shop.web;

import edu.itc.shop.service.AuthService;
import edu.itc.shop.service.InvalidRefreshTokenException;
import edu.itc.shop.service.LoginRateLimiter;
import edu.itc.shop.service.RefreshTokenService;
import edu.itc.shop.web.dto.LoginRequest;
import edu.itc.shop.web.dto.RefreshRequest;
import edu.itc.shop.web.dto.TokenResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;
    private final RefreshTokenService refreshTokens;
    private final LoginRateLimiter rateLimiter;

    public AuthController(AuthService auth, RefreshTokenService refreshTokens, LoginRateLimiter rateLimiter) {
        this.auth = auth;
        this.refreshTokens = refreshTokens;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/login")
    ResponseEntity<?> login(@Valid @RequestBody LoginRequest request, BindingResult errors, HttpServletRequest http) {
        long delay = rateLimiter.retryAfter(http.getRemoteAddr(), request.username());
        if (delay > 0) {
            ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many login attempts");
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .header(HttpHeaders.RETRY_AFTER, Long.toString(delay)).body(problem);
        }
        if (errors.hasErrors()) {
            throw new BadCredentialsException("Bad credentials");
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(auth.login(request.username(), request.password()));
    }

    @PostMapping("/refresh")
    ResponseEntity<TokenResponse> refresh(@Valid @RequestBody RefreshRequest request, BindingResult errors) {
        if (errors.hasErrors()) throw new InvalidRefreshTokenException();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(auth.refresh(request.refreshToken()));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(@Valid @RequestBody RefreshRequest request, BindingResult errors) {
        if (errors.hasErrors()) throw new InvalidRefreshTokenException();
        refreshTokens.logout(request.refreshToken());
    }

    @ExceptionHandler(AuthenticationException.class)
    ProblemDetail invalidCredentials() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Bad credentials");
    }

    @ExceptionHandler(InvalidRefreshTokenException.class)
    ProblemDetail invalidRefreshToken() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Refresh token invalid");
    }
}
