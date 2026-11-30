package edu.itc.shop.service;

import java.time.Clock;
import java.util.List;

import edu.itc.shop.domain.AuditType;
import edu.itc.shop.domain.SecurityAudit;
import edu.itc.shop.repository.SecurityAuditRepository;
import org.slf4j.MDC;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

@Service
public class AuditService {

    private final SecurityAuditRepository audits;
    private final Clock clock;

    public AuditService(SecurityAuditRepository audits, Clock clock) {
        this.audits = audits;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AuditType type, String username, String detail) {
        String subject = username == null ? "anonymous" : safe(username, 120);
        audits.save(new SecurityAudit(clock.instant(), type, subject, MDC.get("ip"), MDC.get("rid"), safe(detail, 255)));
    }

    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordCommitted(CommittedEvent event) {
        record(event.type(), event.username(), event.detail());
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public List<SecurityAudit> list(String username) {
        return username == null ? audits.findAllByOrderByIdDesc() : audits.findByUsernameOrderByIdDesc(username);
    }

    private static String safe(String value, int maximumLength) {
        return value.substring(0, Math.min(value.length(), maximumLength))
                .replaceAll("[\\p{Cntrl}\\p{Zl}\\p{Zp}]", "_");
    }

    public record CommittedEvent(AuditType type, String username, String detail) {
    }
}
