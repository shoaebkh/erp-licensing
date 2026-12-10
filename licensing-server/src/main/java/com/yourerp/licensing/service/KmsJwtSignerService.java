package com.yourerp.licensing.service;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.impl.ECDSA;
import com.nimbusds.jose.util.Base64URL;
import com.nimbusds.jwt.JWTClaimsSet;
import com.yourerp.licensing.domain.LicenseContract;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.kms.KmsClient;
import software.amazon.awssdk.services.kms.model.MessageType;
import software.amazon.awssdk.services.kms.model.SignRequest;
import software.amazon.awssdk.services.kms.model.SignResponse;
import software.amazon.awssdk.services.kms.model.SigningAlgorithmSpec;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class KmsJwtSignerService {

    private final KmsClient kmsClient;

    @Value("${licensing.issuer}")
    private String issuer;

    @Value("${licensing.kms-key-id}")
    private String kmsKeyId;

    /**
     * Builds and signs a JWT using AWS KMS (ES256 / ECDSA_SHA_256).
     * The private key never leaves AWS KMS hardware.
     */
    public String signLicenseJwt(LicenseContract contract, int ttlDays) {
        try {
            Instant now = Instant.now();
            Instant desiredExpiry = now.plus(ttlDays, ChronoUnit.DAYS);
            Instant effectiveExpiry = desiredExpiry.isAfter(contract.getContractExpiresAt())
                    ? contract.getContractExpiresAt()
                    : desiredExpiry;

            Map<String, Object> entitlements = Map.of(
                    "awsAccountId", contract.getAwsAccountId(),
                    "whitelistedDomains", contract.getWhitelistedDomains(),
                    "maxUsers", contract.getMaxUsers(),
                    "modules", contract.getEnabledModules()
            );

            JWTClaimsSet claims = new JWTClaimsSet.Builder()
                    .issuer(issuer)
                    .subject(contract.getCustomer().getCustomerCode())
                    .audience("erp-enterprise-runtime")
                    .issueTime(Date.from(now))
                    .expirationTime(Date.from(effectiveExpiry))
                    .claim("contractId", contract.getId().toString())
                    .claim("entitlements", entitlements)
                    .build();

            JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.ES256)
                    .type(JOSEObjectType.JWT)
                    .keyID(kmsKeyId)
                    .build();

            String encodedHeader = header.toBase64URL().toString();
            String encodedPayload = Base64URL.encode(claims.toString().getBytes(StandardCharsets.UTF_8)).toString();
            String signingInput = encodedHeader + "." + encodedPayload;

            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] messageHash = digest.digest(signingInput.getBytes(StandardCharsets.UTF_8));

            SignResponse signResponse = kmsClient.sign(SignRequest.builder()
                    .keyId(kmsKeyId)
                    .message(SdkBytes.fromByteArray(messageHash))
                    .messageType(MessageType.DIGEST)
                    .signingAlgorithm(SigningAlgorithmSpec.ECDSA_SHA_256)
                    .build());

            byte[] derSignature = signResponse.signature().asByteArray();
            byte[] jwsSignature = ECDSA.transcodeSignatureToConcat(derSignature, 64);

            return signingInput + "." + Base64URL.encode(jwsSignature);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to sign license JWT with AWS KMS", e);
        }
    }
}
