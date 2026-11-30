package edu.itc.shop.service;

import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.itc.shop.domain.AuditType;
import edu.itc.shop.domain.Role;
import edu.itc.shop.domain.UserAccount;
import edu.itc.shop.repository.UserAccountRepository;

@Service
public class AccountService {
    private final UserAccountRepository users;
    private final PasswordEncoder encoder;
    private final ApplicationEventPublisher events;

    public AccountService(UserAccountRepository users, PasswordEncoder encoder, ApplicationEventPublisher events) {
        this.users = users;
        this.encoder = encoder;
        this.events = events;
    }

    @Transactional
    public UserAccount register(String username, String rawPassword, Set<Role> roles) {
        if (users.existsByUsername(username)) {
            throw new UsernameTakenException(username);
        }
        UserAccount account = new UserAccount(username, encoder.encode(rawPassword), roles);
        try {
            return users.saveAndFlush(account);
        } catch (DataIntegrityViolationException exception) {
            throw new UsernameTakenException(username, exception);
        }
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public boolean changeRoles(String username, Set<Role> roles) {
        var account = users.lockByUsername(username);
        if (account.isEmpty()) return false;
        UserAccount user = account.get();
        if (!user.getRoles().equals(roles)) {
            user.replaceRoles(roles);
            String actor = SecurityContextHolder.getContext().getAuthentication().getName();
            events.publishEvent(new AuditService.CommittedEvent(AuditType.ROLE_CHANGED, username,
                    "Changed by " + actor + " to " + roles.stream().sorted().toList()));
        }
        return true;
    }
}
