package com.yourerp.client.license.web;

import com.yourerp.client.license.exception.LicenseViolationException;
import com.yourerp.client.license.model.LicenseEntitlements;
import com.yourerp.client.license.service.LicenseManagerService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@RequiredArgsConstructor
public class LicenseDomainFilter extends OncePerRequestFilter {

    private final LicenseManagerService licenseManager;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if ("/actuator/health".equals(request.getRequestURI())) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            LicenseEntitlements entitlements = licenseManager.getCurrentEntitlements();
            String requestHost = request.getServerName();

            if (!entitlements.isDomainAllowed(requestHost)) {
                response.sendError(HttpStatus.FORBIDDEN.value(),
                        "Access denied: Domain '" + requestHost + "' is not licensed.");
                return;
            }

            filterChain.doFilter(request, response);
        } catch (LicenseViolationException ex) {
            response.sendError(HttpStatus.FORBIDDEN.value(), ex.getMessage());
        }
    }
}
