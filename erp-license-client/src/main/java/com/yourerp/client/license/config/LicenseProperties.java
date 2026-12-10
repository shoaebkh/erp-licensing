package com.yourerp.client.license.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "erp.license")
@Getter
@Setter
public class LicenseProperties {

    public enum Mode {
        ONLINE,
        OFFLINE
    }

    private Mode mode = Mode.ONLINE;
    private String serverUrl;
    private String apiKey;
    private String primaryDomain;
    private String offlineJwt;
    private boolean verifyAwsAccount = true;
    private String publicKeyPem;
}
