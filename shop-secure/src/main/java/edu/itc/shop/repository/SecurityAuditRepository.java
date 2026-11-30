package edu.itc.shop.repository;

import java.util.List;

import edu.itc.shop.domain.SecurityAudit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SecurityAuditRepository extends JpaRepository<SecurityAudit, Long> {

    List<SecurityAudit> findAllByOrderByIdDesc();

    List<SecurityAudit> findByUsernameOrderByIdDesc(String username);
}
