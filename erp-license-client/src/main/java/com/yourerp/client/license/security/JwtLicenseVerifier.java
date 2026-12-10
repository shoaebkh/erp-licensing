package com.yourerp.client.license.security;

import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.yourerp.client.license.config.LicenseProperties;
import com.yourerp.client.license.exception.LicenseViolationException;
import com.yourerp.client.license.model.LicenseEntitlements;
import org.springframework.stereotype.Component;

import java.security.KeyFactory;
import java.security.interfaces.ECPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Component
public class JwtLicenseVerifier {

    private final ECPublicKey publicKey;

    public JwtLicenseVerifier(LicenseProperties properties) {
        this.publicKey = parseEcPublicKey(properties.getPublicKeyPem());
    }

    @SuppressWarnings("unchecked")
    public LicenseEntitlements verifyAndParse(String jwtString) {
        try {
            SignedJWT signedJWT = SignedJWT.parse(jwtString);
            JWSVerifier verifier = new ECDSAVerifier(publicKey);

            if (!signedJWT.verify(verifier)) {
                throw new LicenseViolationException("License signature verification failed");
            }

            JWTClaimsSet claims = signedJWT.getJWTClaimsSet();
            Date expirationTime = claims.getExpirationTime();
            if (expirationTime == null || Instant.now().isAfter(expirationTime.toInstant())) {
                throw new LicenseViolationException("License token has expired");
            }

            Map<String, Object> entitlementsMap = claims.getJSONObjectClaim("entitlements");
            if (entitlementsMap == null) {
                throw new LicenseViolationException("Malformed license payload: missing entitlements");
            }

            String awsAccountId = Objects.toString(entitlementsMap.get("awsAccountId"), "");
            int maxUsers = ((Number) entitlementsMap.getOrDefault("maxUsers", 0)).intValue();

            List<String> domainsList = (List<String>) entitlementsMap.getOrDefault("whitelistedDomains", List.of());
            Set<String> domains = domainsList.stream()
                    .map(String::toLowerCase)
                    .collect(Collectors.toUnmodifiableSet());

            List<String> modulesList = (List<String>) entitlementsMap.getOrDefault("modules", List.of());
            Set<String> modules = modulesList.stream()
                    .map(String::toUpperCase)
                    .collect(Collectors.toUnmodifiableSet());

            return new LicenseEntitlements(
                    claims.getSubject(),
                    claims.getStringClaim("contractId"),
                    awsAccountId,
                    domains,
                    maxUsers,
                    modules,
                    expirationTime.toInstant()
            );
        } catch (LicenseViolationException e) {
            throw e;
        } catch (Exception e) {
            throw new LicenseViolationException("Invalid or corrupted license token: " + e.getMessage());
        }
    }

    private ECPublicKey parseEcPublicKey(String pem) {
        try {
            String sanitized = pem
                    .replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s+", "");
            byte[] keyBytes = Base64.getDecoder().decode(sanitized);
            X509EncodedKeySpec spec = new X509EncodedKeySpec(keyBytes);
            KeyFactory kf = KeyFactory.getInstance("EC");
            return (ECPublicKey) kf.generatePublic(spec);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load embedded EC public key for license verification", e);
        }
    }
}
