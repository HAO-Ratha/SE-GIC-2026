package edu.itc.shop.web;

import java.util.List;

import edu.itc.shop.domain.SecurityAudit;
import edu.itc.shop.service.AccountService;
import edu.itc.shop.service.AuditService;
import edu.itc.shop.web.dto.ChangeRolesRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AuditService audit;
    private final AccountService accounts;

    public AdminController(AuditService audit, AccountService accounts) {
        this.audit = audit;
        this.accounts = accounts;
    }

    @GetMapping("/audit")
    List<SecurityAudit> audit(@RequestParam(required = false) String username) {
        return audit.list(username);
    }

    @PutMapping("/accounts/{username}/roles")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changeRoles(@PathVariable String username, @Valid @RequestBody ChangeRolesRequest request) {
        if (!accounts.changeRoles(username, request.roles())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
        }
    }
}
