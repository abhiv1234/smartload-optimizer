package com.smartload.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Tunables for the optimizer, bound from the "smartload.*" properties.
 */
@ConfigurationProperties(prefix = "smartload")
public record SmartLoadProperties(int maxOrders, long maxPayloadBytes, int cacheSize) {

    public SmartLoadProperties {
        if (maxOrders <= 0) {
            maxOrders = 22;
        }
        if (maxPayloadBytes <= 0) {
            maxPayloadBytes = 1_048_576;
        }
        if (cacheSize < 0) {
            cacheSize = 0;
        }
    }
}
