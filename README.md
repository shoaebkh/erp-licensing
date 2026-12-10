# ERP Licensing System (Vendor Control Plane + Customer Verification Engine)

Complete Java 21 / Spring Boot 3.3 reference implementation for AWS KMS-backed asymmetric JWT (`ES256`) licensing with online handshake, offline air-gapped fallback, domain binding, AWS Account ID binding, per-module AOP enforcement, and per-user seat enforcement.

## Architecture Overview

1. **`licensing-server/` (Your AWS Account - Control Plane)**
   - **Database Schema (`V1__init_licensing_schema.sql`)**: PostgreSQL tables for `customers`, `license_contracts`, and `handshake_audit_logs`.
   - **AWS KMS Signing (`KmsJwtSignerService.java`)**: Builds a structured JWT with customer entitlements (`awsAccountId`, `whitelistedDomains`, `maxUsers`, `modules`) and signs the SHA-256 digest using AWS KMS (`kms:Sign` with `ECDSA_SHA_256`). Never exposes the private key.
   - **Handshake Endpoint (`LicenseHandshakeController.java`)**: `POST /api/v1/licenses/heartbeat` validates customer API key, checks AWS Account ID and domain against the whitelist, records an audit log, and issues a short-lived JWT (default 7 days).
   - **Offline License Endpoint**: `POST /api/v1/licenses/offline-issue/{contractId}` allows vendor admins to mint long-lived (e.g., 365-day) JWTs for air-gapped deployments.

2. **`erp-license-client/` (Customer AWS Account - Verification Engine)**
   - **Public Key Verification (`JwtLicenseVerifier.java`)**: Verifies JWT signature locally in memory using Nimbus JOSE + JWT (`ECDSAVerifier`) against the embedded/configured EC P-256 public key.
   - **Lifecycle & Heartbeat (`LicenseManagerService.java`)**:
     - Supports `ONLINE` mode (startup handshake + 6-hour scheduled refresh + local cache persistence in PostgreSQL `sys_license_cache` for outage resilience) and `OFFLINE` mode (reads static JWT from AWS Secrets Manager / config).
     - Verifies runtime AWS Account ID via AWS STS (`StsClient.getCallerIdentity()`).
   - **Domain Enforcement (`LicenseDomainFilter.java`)**: `OncePerRequestFilter` rejecting requests whose `Host` / server name is not in `whitelistedDomains` (HTTP 403).
   - **Per-Module Enforcement (`@RequiresModule` + `ModuleLicenseAspect.java`)**: Spring AOP aspect guarding services/controllers by checking `modules` claims.
   - **Per-User Seat Enforcement (`SeatEnforcementService.java`)**: Enforces `maxUsers` both when creating/activating users and during login (checking rank by `created_at ASC` so direct DB inserts cannot bypass seat limits).

## Quick Start

### 1. Create an Asymmetric Key in AWS KMS
```bash
aws kms create-key \
  --key-spec ECC_NIST_P256 \
  --key-usage SIGN_VERIFY \
  --description "ERP License Signing Key"
```
Export the public key for the customer ERP client:
```bash
aws kms get-public-key --key-id <YOUR_KEY_ID> --output text --query PublicKey | base64 -d > public.der
openssl ec -pubin -inform DER -in public.der -outform PEM -out public.pem
```

### 2. Run the Licensing Server (`licensing-server`)
Configure `AWS_KMS_KEY_ID` and PostgreSQL credentials in `licensing-server/src/main/resources/application.yml`, then run:
```bash
cd licensing-server
mvn spring-boot:run
```

### 3. Integrate `erp-license-client` into Your Customer ERP
Include `erp-license-client` as a Maven dependency (or copy the package into your ERP backend), configure `erp.license.*` properties in `application.yml`, and annotate module endpoints with `@RequiresModule("INVENTORY")`.
