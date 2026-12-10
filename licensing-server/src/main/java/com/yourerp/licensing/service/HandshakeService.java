package com.yourerp.licensing.service;

import com.yourerp.licensing.domain.HandshakeAuditLog;
import com.yourerp.licensing.domain.LicenseContract;
import com.yourerp.licensing.dto.HandshakeRequest;
import com.yourerp.licensing.dto.HandshakeResponse;
import com.yourerp.licensing.repository.HandshakeAuditLogRepository;
import com.yourerp.licensing.repository.LicenseContractRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class HandshakeService {

    private final LicenseContractRepository contractRepository;
    private final HandshakeAuditLogRepository auditLogRepository;
    private final KmsJwtSignerService jwtSignerService;

    @Value("${licensing.default-token-ttl-days:7}")
    private int defaultTokenTtlDays;

    @Transactional
    public HandshakeResponse processHandshake(HandshakeRequest request, String sourceIp) {
        String apiKeyHash = sha256Hex(request.apiKey());
        LicenseContract contract = contractRepository.findByApiKeyHashWithCustomer(apiKeyHash)
                .orElseThrow(() -> {
                    recordAudit(null, null, request, sourceIp, "REJECTED", "Invalid API key");
                    return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid license API key");
                });

        String customerCode = contract.getCustomer().getCustomerCode();

        if (!contract.getCustomer().isActive() || contract.isRevoked()) {
            recordAudit(contract.getId(), customerCode, request, sourceIp, "REJECTED", "Contract or customer revoked");
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "License has been revoked");
        }

        if (Instant.now().isAfter(contract.getContractExpiresAt())) {
            recordAudit(contract.getId(), customerCode, request, sourceIp, "REJECTED", "Contract expired");
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "License contract has expired");
        }

        if (!contract.getAwsAccountId().equals(request.awsAccountId().trim())) {
            recordAudit(contract.getId(), customerCode, request, sourceIp, "REJECTED",
                    "AWS Account mismatch: expected " + contract.getAwsAccountId());
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Unauthorized AWS Account ID");
        }

        String normalizedDomain = normalizeDomain(request.domain());
        boolean domainAllowed = contract.getWhitelistedDomains().stream()
                .map(this::normalizeDomain)
                .anyMatch(d -> d.equals(normalizedDomain));

        if (!domainAllowed) {
            recordAudit(contract.getId(), customerCode, request, sourceIp, "REJECTED",
                    "Domain not whitelisted: " + normalizedDomain);
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Domain is not whitelisted for this license");
        }

        String jwt = jwtSignerService.signLicenseJwt(contract, defaultTokenTtlDays);
        Instant expiresAt = Instant.now().plus(defaultTokenTtlDays, ChronoUnit.DAYS);
        if (expiresAt.isAfter(contract.getContractExpiresAt())) {
            expiresAt = contract.getContractExpiresAt();
        }

        recordAudit(contract.getId(), customerCode, request, sourceIp, "SUCCESS", null);
        return new HandshakeResponse(jwt, expiresAt, 6);
    }

    @Transactional(readOnly = true)
    public HandshakeResponse issueOfflineLicense(UUID contractId, int ttlDays) {
        LicenseContract contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contract not found"));

        if (contract.isRevoked() || !contract.getCustomer().isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot issue offline token for revoked contract");
        }

        String jwt = jwtSignerService.signLicenseJwt(contract, ttlDays);
        Instant expiresAt = Instant.now().plus(ttlDays, ChronoUnit.DAYS);
        return new HandshakeResponse(jwt, expiresAt, 0);
    }

    private void recordAudit(UUID contractId, String customerCode, HandshakeRequest req,
                             String sourceIp, String status, String reason) {
        HandshakeAuditLog log = new HandshakeAuditLog();
        log.setContractId(contractId);
        log.setCustomerCode(customerCode);
        log.setReportedDomain(req.domain());
        log.setReportedAwsAccountId(req.awsAccountId());
        log.setSourceIp(sourceIp);
        log.setStatus(status);
        log.setFailureReason(reason);
        auditLogRepository.save(log);
    }

    private String normalizeDomain(String domain) {
        return domain.trim().toLowerCase()
                .replaceFirst("^https?://", "")
                .replaceAll("/+$", "");
    }

    public static String sha256Hex(String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
