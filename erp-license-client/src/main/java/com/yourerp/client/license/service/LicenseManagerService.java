package com.yourerp.client.license.service;

import com.yourerp.client.license.config.LicenseProperties;
import com.yourerp.client.license.exception.LicenseViolationException;
import com.yourerp.client.license.model.LicenseEntitlements;
import com.yourerp.client.license.security.JwtLicenseVerifier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import software.amazon.awssdk.services.sts.StsClient;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

@Service
@RequiredArgsConstructor
@Slf4j
public class LicenseManagerService implements ApplicationRunner {

    private final LicenseProperties properties;
    private final JwtLicenseVerifier jwtVerifier;
    private final JdbcTemplate jdbcTemplate;

    private final AtomicReference<LicenseEntitlements> activeEntitlements = new AtomicReference<>();
    private final RestClient restClient = RestClient.create();

    @Override
    public void run(ApplicationArguments args) {
        refreshLicense(true);
    }

    @Scheduled(fixedRateString = "PT6H", initialDelayString = "PT6H")
    public void scheduledRefresh() {
        if (properties.getMode() == LicenseProperties.Mode.ONLINE) {
            refreshLicense(false);
        }
    }

    public synchronized void refreshLicense(boolean failStartupOnError) {
        try {
            String jwt = switch (properties.getMode()) {
                case OFFLINE -> properties.getOfflineJwt();
                case ONLINE -> fetchOnlineOrFallbackToCache();
            };

            if (jwt == null || jwt.isBlank()) {
                throw new LicenseViolationException("No valid license JWT found");
            }

            LicenseEntitlements entitlements = jwtVerifier.verifyAndParse(jwt);
            verifyAwsAccountBinding(entitlements);

            activeEntitlements.set(entitlements);
            log.info("ERP License verified for customer [{}], expires at [{}], modules={}",
                    entitlements.customerCode(), entitlements.expiresAt(), entitlements.enabledModules());
        } catch (Exception e) {
            log.error("ERP License verification error: {}", e.getMessage());
            if (failStartupOnError && activeEntitlements.get() == null) {
                throw new IllegalStateException("Application startup halted due to invalid ERP license", e);
            }
        }
    }

    public LicenseEntitlements getCurrentEntitlements() {
        LicenseEntitlements current = activeEntitlements.get();
        if (current == null || current.isExpired()) {
            throw new LicenseViolationException("ERP License is missing or has expired");
        }
        return current;
    }

    private String fetchOnlineOrFallbackToCache() {
        try {
            String currentAwsAccount = resolveCurrentAwsAccountId();
            Map<String, String> payload = Map.of(
                    "apiKey", properties.getApiKey(),
                    "domain", properties.getPrimaryDomain(),
                    "awsAccountId", currentAwsAccount
            );

            @SuppressWarnings("unchecked")
            Map<String, Object> response = restClient.post()
                    .uri(properties.getServerUrl())
                    .body(payload)
                    .retrieve()
                    .body(Map.class);

            if (response != null && response.get("licenseJwt") instanceof String freshJwt) {
                saveJwtToLocalCache(freshJwt);
                return freshJwt;
            }
        } catch (Exception ex) {
            log.warn("Online license handshake failed ({}); attempting fallback to cached JWT", ex.getMessage());
        }

        return loadJwtFromLocalCache()
                .orElseThrow(() -> new LicenseViolationException("Unable to reach licensing server and no valid cached license exists"));
    }

    private void verifyAwsAccountBinding(LicenseEntitlements entitlements) {
        if (!properties.isVerifyAwsAccount()) {
            return;
        }
        String currentAccount = resolveCurrentAwsAccountId();
        if (!entitlements.awsAccountId().equals(currentAccount)) {
            throw new LicenseViolationException("License AWS Account mismatch. Expected "
                    + entitlements.awsAccountId() + " but running in " + currentAccount);
        }
    }

    private String resolveCurrentAwsAccountId() {
        if (!properties.isVerifyAwsAccount()) {
            return "000000000000";
        }
        try (StsClient sts = StsClient.create()) {
            return sts.getCallerIdentity().account();
        }
    }

    private void saveJwtToLocalCache(String jwt) {
        try {
            jdbcTemplate.update(
                    "INSERT INTO sys_license_cache (id, license_jwt, updated_at) VALUES (1, ?, NOW()) " +
                    "ON CONFLICT (id) DO UPDATE SET license_jwt = EXCLUDED.license_jwt, updated_at = NOW()",
                    jwt
            );
        } catch (Exception e) {
            log.debug("Could not persist license JWT to sys_license_cache: {}", e.getMessage());
        }
    }

    private Optional<String> loadJwtFromLocalCache() {
        try {
            return jdbcTemplate.query(
                    "SELECT license_jwt FROM sys_license_cache WHERE id = 1",
                    rs -> rs.next() ? Optional.of(rs.getString(1)) : Optional.empty()
            );
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
