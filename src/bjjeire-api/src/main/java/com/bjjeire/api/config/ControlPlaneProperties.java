package com.bjjeire.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where this API asks the control plane for the athlete's other organisations (ADR-0023). Blank until that service is
 * deployed: the members' app then offers only this organisation.
 *
 * @param baseUrl the control plane origin, without a trailing slash
 */
@ConfigurationProperties(prefix = "bjj-platform.control-plane")
public record ControlPlaneProperties(String baseUrl) {
    public ControlPlaneProperties {
        baseUrl = baseUrl == null ? "" : baseUrl.trim().replaceAll("/+$", "");
    }
}
