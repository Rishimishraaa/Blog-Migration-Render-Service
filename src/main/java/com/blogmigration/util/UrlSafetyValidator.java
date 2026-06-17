package com.blogmigration.util;

import com.blogmigration.config.RenderProperties;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;

@Component
public class UrlSafetyValidator {

    private final RenderProperties properties;

    public UrlSafetyValidator(RenderProperties properties) {
        this.properties = properties;
    }

    public URI validate(String rawUrl) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("URL is required.");
        }

        URI uri;
        try {
            uri = URI.create(rawUrl.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid URL: " + rawUrl);
        }

        String scheme = uri.getScheme();
        if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
            throw new IllegalArgumentException("Only http and https URLs are supported.");
        }
        if (uri.getHost() == null || uri.getHost().trim().isEmpty()) {
            throw new IllegalArgumentException("URL must include a host name.");
        }

        if (properties.getSecurity().isBlockPrivateNetworks() && isBlockedHost(uri.getHost())) {
            throw new IllegalArgumentException("Target host is not allowed: " + uri.getHost());
        }
        return uri;
    }

    private boolean isBlockedHost(String host) {
        String normalized = host.trim().toLowerCase();
        if ("localhost".equals(normalized) || normalized.endsWith(".localhost")) {
            return true;
        }
        if ("0.0.0.0".equals(normalized) || "::1".equals(normalized)) {
            return true;
        }
        try {
            InetAddress address = InetAddress.getByName(normalized);
            if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()) {
                return true;
            }
            if (address.isSiteLocalAddress()) {
                return true;
            }
            byte[] bytes = address.getAddress();
            if (bytes.length == 4) {
                int b0 = bytes[0] & 0xFF;
                int b1 = bytes[1] & 0xFF;
                if (b0 == 10) {
                    return true;
                }
                if (b0 == 172 && b1 >= 16 && b1 <= 31) {
                    return true;
                }
                if (b0 == 192 && b1 == 168) {
                    return true;
                }
                if (b0 == 127) {
                    return true;
                }
            }
        } catch (UnknownHostException ignored) {
            return false;
        }
        return false;
    }
}
