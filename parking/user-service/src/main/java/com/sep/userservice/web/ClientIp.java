package com.sep.userservice.web;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Address of the browser for the audit log. Requests arrive through parking-gateway, which adds the original
 * address as the first entry of {@code X-Forwarded-For}.
 */
public final class ClientIp {

    private ClientIp() {
    }

    public static String of(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].strip();
        }
        return request.getRemoteAddr();
    }
}
