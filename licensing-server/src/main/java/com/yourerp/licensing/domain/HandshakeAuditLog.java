package com.yourerp.licensing.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "handshake_audit_logs")
@Getter
@Setter
@NoArgsConstructor
public class HandshakeAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "contract_id")
    private UUID contractId;

    @Column(name = "customer_code")
    private String customerCode;

    @Column(name = "reported_domain")
    private String reportedDomain;

    @Column(name = "reported_aws_account_id")
    private String reportedAwsAccountId;

    @Column(name = "source_ip")
    private String sourceIp;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "failure_reason")
    private String failureReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}
