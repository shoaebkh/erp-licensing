package com.yourerp.licensing.controller;

import com.yourerp.licensing.dto.HandshakeRequest;
import com.yourerp.licensing.dto.HandshakeResponse;
import com.yourerp.licensing.service.HandshakeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/licenses")
@RequiredArgsConstructor
public class LicenseHandshakeController {

    private final HandshakeService handshakeService;

    @Value("${licensing.admin-api-token}")
    private String adminApiToken;

    @PostMapping("/heartbeat")
    public HandshakeResponse heartbeat(@Valid @RequestBody HandshakeRequest request,
                                       HttpServletRequest httpRequest) {
        String forwardedFor = httpRequest.getHeader("X-Forwarded-For");
        String sourceIp = (forwardedFor != null && !forwardedFor.isBlank())
                ? forwardedFor.split(",")[0].trim()
                : httpRequest.getRemoteAddr();
        return handshakeService.processHandshake(request, sourceIp);
    }

    @PostMapping("/offline-issue/{contractId}")
    public HandshakeResponse issueOffline(@RequestHeader("X-Admin-Token") String token,
                                          @PathVariable UUID contractId,
                                          @RequestParam(defaultValue = "365") int ttlDays) {
        if (!adminApiToken.equals(token)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid admin token");
        }
        return handshakeService.issueOfflineLicense(contractId, ttlDays);
    }
}
