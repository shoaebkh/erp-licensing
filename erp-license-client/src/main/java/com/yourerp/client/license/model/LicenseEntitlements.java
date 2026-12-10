package com.yourerp.client.license.model;

import java.time.Instant;
import java.util.Set;

public record LicenseEntitlements(
        String customerCode,
        String contractId,
        String awsAccountId,
        Set<String> whitelistedDomains,
        int maxUsers,
        Set<String> enabledModules,
        Instant expiresAt
) {
    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }

    public boolean hasModule(String moduleCode) {
        return enabledModules != null && enabledModules.contains(moduleCode.toUpperCase());
    }

    public boolean isDomainAllowed(String host) {
        if (host == null || whitelistedDomains == null) {
            return false;
        }
        String cleanHost = host.trim().toLowerCase().replaceAll(":\\d+$", "");
        return whitelistedDomains.stream()
                .map(d -> d.trim().toLowerCase().replaceFirst("^https?://", "").replaceAll("/+$", ""))
                .anyMatch(d -> d.equals(cleanHost));
    }
}
