package com.yourerp.client.license.aop;

import com.yourerp.client.license.exception.LicenseViolationException;
import com.yourerp.client.license.model.LicenseEntitlements;
import com.yourerp.client.license.service.LicenseManagerService;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;

@Aspect
@Component
@RequiredArgsConstructor
public class ModuleLicenseAspect {

    private final LicenseManagerService licenseManager;

    @Before("@within(requiresModule)")
    public void checkClassModule(RequiresModule requiresModule) {
        enforce(requiresModule.value());
    }

    @Before("@annotation(requiresModule)")
    public void checkMethodModule(RequiresModule requiresModule) {
        enforce(requiresModule.value());
    }

    private void enforce(String moduleCode) {
        LicenseEntitlements entitlements = licenseManager.getCurrentEntitlements();
        if (!entitlements.hasModule(moduleCode)) {
            throw new LicenseViolationException(
                    "Module '" + moduleCode + "' is not enabled under your current ERP license.");
        }
    }
}
