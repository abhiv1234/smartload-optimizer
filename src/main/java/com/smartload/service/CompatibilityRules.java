package com.smartload.service;

import com.smartload.domain.Order;

/**
 * Decides whether two orders may share a truck.
 *
 * <ul>
 *   <li>same origin and destination lane</li>
 *   <li>hazmat is never mixed with non-hazmat freight (hazmat with hazmat is fine)</li>
 *   <li>the pickup/delivery windows overlap, so the truck can collect everything before
 *       it has to drop anything off</li>
 * </ul>
 *
 * Every rule is pairwise, which lets the optimizer precompute a compatibility mask per
 * order and avoid re-checking rules inside the search loop.
 */
final class CompatibilityRules {

    private CompatibilityRules() {
    }

    static boolean compatible(Order a, Order b) {
        return a.lane().equals(b.lane())
                && a.hazmat() == b.hazmat()
                && windowsOverlap(a, b);
    }

    private static boolean windowsOverlap(Order a, Order b) {
        return !a.pickupDate().isAfter(b.deliveryDate())
                && !b.pickupDate().isAfter(a.deliveryDate());
    }
}
