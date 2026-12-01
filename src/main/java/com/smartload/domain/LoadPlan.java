package com.smartload.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * The outcome of an optimization run: which orders go on the truck and what they add up to.
 */
public record LoadPlan(
        Truck truck,
        List<Order> selectedOrders,
        long totalPayoutCents,
        long totalWeightLbs,
        long totalVolumeCuft) {

    public static LoadPlan empty(Truck truck) {
        return new LoadPlan(truck, List.of(), 0L, 0L, 0L);
    }

    public double weightUtilizationPercent() {
        return percent(totalWeightLbs, truck.maxWeightLbs());
    }

    public double volumeUtilizationPercent() {
        return percent(totalVolumeCuft, truck.maxVolumeCuft());
    }

    private static double percent(long used, long capacity) {
        return BigDecimal.valueOf(used)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(capacity), 2, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
