package com.bjjeire.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The key member codes are computed with (spec 010 research R6). It is not the staff key and not the kiosk key.
 *
 * @param codeKey a base64 HMAC secret. Under the {@code local} profile a blank value is generated for the run; anywhere
 *     else a blank value stops the API
 */
@ConfigurationProperties(prefix = "bjj-platform.attendance")
public record AttendanceProperties(String codeKey) {
    public AttendanceProperties {
        codeKey = codeKey == null ? "" : codeKey.trim();
    }

    @Override
    public String toString() {
        return "AttendanceProperties[codeKey=" + (codeKey.isEmpty() ? "" : "***") + "]";
    }
}
