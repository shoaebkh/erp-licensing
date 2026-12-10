package com.yourerp.licensing.dto;

import java.time.Instant;

public record HandshakeResponse(
        String licenseJwt,
        Instant expiresAt,
        int refreshIntervalHours
) {}
