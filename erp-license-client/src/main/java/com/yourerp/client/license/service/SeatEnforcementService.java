package com.yourerp.client.license.service;

import com.yourerp.client.license.exception.LicenseViolationException;
import com.yourerp.client.license.model.LicenseEntitlements;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SeatEnforcementService {

    private final LicenseManagerService licenseManager;
    private final JdbcTemplate jdbcTemplate;

    public void assertSeatAvailableForNewUser() {
        LicenseEntitlements entitlements = licenseManager.getCurrentEntitlements();
        Integer activeCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE is_active = TRUE",
                Integer.class
        );

        int current = activeCount != null ? activeCount : 0;
        if (current >= entitlements.maxUsers()) {
            throw new LicenseViolationException(
                    "Seat limit reached (" + current + "/" + entitlements.maxUsers()
                            + "). Upgrade your license to add more active users.");
        }
    }

    public void assertUserWithinLicensedSeats(UUID userId) {
        LicenseEntitlements entitlements = licenseManager.getCurrentEntitlements();
        String sql = "SELECT COUNT(*) FROM (" +
                     "SELECT id FROM users WHERE is_active = TRUE ORDER BY created_at ASC, id ASC LIMIT ?" +
                     ") licensed_users WHERE id = ?";
        Integer withinLimit = jdbcTemplate.queryForObject(sql, Integer.class, entitlements.maxUsers(), userId);

        if (withinLimit == null || withinLimit == 0) {
            throw new LicenseViolationException(
                    "Login blocked: Your account exceeds the licensed seat limit of "
                            + entitlements.maxUsers() + " active users.");
        }
    }
}
