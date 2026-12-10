package com.yourerp.licensing.dto;

import jakarta.validation.constraints.NotBlank;

public record HandshakeRequest(
        @NotBlank String apiKey,
        @NotBlank String domain,
        @NotBlank String awsAccountId,
        String instanceId
) {}
