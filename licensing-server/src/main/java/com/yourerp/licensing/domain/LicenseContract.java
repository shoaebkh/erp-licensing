package com.yourerp.licensing.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "license_contracts")
@Getter
@Setter
@NoArgsConstructor
public class LicenseContract {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Column(name = "api_key_hash", nullable = false, unique = true)
    private String apiKeyHash;

    @Column(name = "aws_account_id", nullable = false, length = 12)
    private String awsAccountId;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "whitelisted_domains", columnDefinition = "text[]", nullable = false)
    private List<String> whitelistedDomains;

    @Column(name = "max_users", nullable = false)
    private int maxUsers;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "enabled_modules", columnDefinition = "text[]", nullable = false)
    private List<String> enabledModules;

    @Column(name = "contract_expires_at", nullable = false)
    private Instant contractExpiresAt;

    @Column(name = "is_revoked", nullable = false)
    private boolean revoked = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}
