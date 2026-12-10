package com.yourerp.licensing.repository;

import com.yourerp.licensing.domain.HandshakeAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HandshakeAuditLogRepository extends JpaRepository<HandshakeAuditLog, Long> {
}
