package edu.itc.shop.security;

import java.time.Clock;

import edu.itc.shop.domain.AuditType;
import edu.itc.shop.domain.UserAccount;
import edu.itc.shop.repository.UserAccountRepository;
import edu.itc.shop.service.AuditService;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class LockoutListener {

    private final UserAccountRepository accounts;
    private final AuditService audit;
    private final Clock clock;

    public LockoutListener(UserAccountRepository accounts, AuditService audit, Clock clock) {
        this.accounts = accounts;
        this.audit = audit;
        this.clock = clock;
    }

    @EventListener
    @Transactional
    public void loginSucceeded(AuthenticationSuccessEvent event) {
        if (event.getAuthentication() instanceof UsernamePasswordAuthenticationToken login) {
            accounts.lockByUsername(login.getName()).ifPresent(UserAccount::resetFailures);
            audit.record(AuditType.LOGIN_OK, login.getName(), "Password authentication succeeded");
        }
    }

    @EventListener
    @Transactional
    public void loginFailed(AbstractAuthenticationFailureEvent event) {
        if (!(event.getAuthentication() instanceof UsernamePasswordAuthenticationToken login)) return;
        String username = login.getName();
        if (event.getException() instanceof LockedException) {
            audit.record(AuditType.LOCKED, username, "Login refused while account is locked");
            return;
        }
        audit.record(AuditType.LOGIN_FAILED, username, "Password authentication failed");
        if (event instanceof AuthenticationFailureBadCredentialsEvent) {
            accounts.lockByUsername(username).ifPresent(account -> {
                if (account.registerFailure(clock.instant())) {
                    audit.record(AuditType.LOCKED, username, "Account locked for 15 minutes");
                }
            });
        }
    }
}
