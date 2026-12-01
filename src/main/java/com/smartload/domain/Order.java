package com.smartload.domain;

import java.time.LocalDate;

/**
 * A single shipment. Money is always kept in cents as a long.
 */
public record Order(
        String id,
        long payoutCents,
        long weightLbs,
        long volumeCuft,
        String origin,
        String destination,
        LocalDate pickupDate,
        LocalDate deliveryDate,
        boolean hazmat) {

    /** Lane key used to decide if two orders can ride on the same truck. */
    public String lane() {
        return normalize(origin) + "->" + normalize(destination);
    }

    private static String normalize(String city) {
        return city.trim().replaceAll("\\s+", " ").toLowerCase();
    }
}
