package edu.itc.shop.security;

import edu.itc.shop.domain.AuditType;
import edu.itc.shop.service.AuditService;
import jakarta.servlet.http.HttpServletRequest;
import org.aopalliance.intercept.MethodInvocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.authorization.event.AuthorizationDeniedEvent;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class SecurityEventLogger {

    private static final Logger LOG = LoggerFactory.getLogger("SECURITY");
    private final AuditService audit;

    public SecurityEventLogger(AuditService audit) {
        this.audit = audit;
    }

    @EventListener
    void loginSucceeded(AuthenticationSuccessEvent event) {
        if (event.getAuthentication() instanceof UsernamePasswordAuthenticationToken login) {
            LOG.info("login.ok user={} type={}", safe(login.getName()), login.getClass().getSimpleName());
        }
    }

    @EventListener
    void loginFailed(AbstractAuthenticationFailureEvent event) {
        if (event.getAuthentication() instanceof UsernamePasswordAuthenticationToken login) {
            LOG.warn("login.failed user={} reason={}", safe(login.getName()),
                    event.getException().getClass().getSimpleName());
        }
    }

    @EventListener
    void accessDenied(AuthorizationDeniedEvent<?> event) {
        var principal = SecurityContextHolder.getContext().getAuthentication();
        String target = switch (event.getObject()) {
            case MethodInvocation method -> method.getMethod().getDeclaringClass().getSimpleName()
                    + "." + method.getMethod().getName();
            case HttpServletRequest request -> safe(request.getRequestURI());
            default -> "request";
        };
        String username = principal == null ? "anonymous" : principal.getName();
        LOG.warn("access.denied user={} object={}", safe(username), target);
        audit.record(AuditType.ACCESS_DENIED, username, target);
    }

    private static String safe(String value) {
        String limited = value.substring(0, Math.min(value.length(), 120));
        return limited.replaceAll("[\\p{Cntrl}\\p{Zl}\\p{Zp}]", "_");
    }
}
