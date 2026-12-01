package com.smartload.service;

import com.smartload.domain.LoadPlan;
import com.smartload.domain.Order;
import com.smartload.domain.Truck;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoadOptimizerTest {

    private static final Truck TRUCK = new Truck("truck-123", 44_000, 3_000);

    private final LoadOptimizer optimizer = new LoadOptimizer();

    @Test
    void picksBestCombinationFromTheSampleInput() {
        List<Order> orders = List.of(
                order("ord-001", 250_000, 18_000, 1_200, "2025-12-05", "2025-12-09", false),
                order("ord-002", 180_000, 12_000, 900, "2025-12-04", "2025-12-10", false),
                order("ord-003", 320_000, 30_000, 1_800, "2025-12-06", "2025-12-08", true));

        LoadPlan plan = optimizer.optimize(TRUCK, orders);

        assertEquals(List.of("ord-001", "ord-002"), ids(plan));
        assertEquals(430_000, plan.totalPayoutCents());
        assertEquals(30_000, plan.totalWeightLbs());
        assertEquals(2_100, plan.totalVolumeCuft());
        assertEquals(68.18, plan.weightUtilizationPercent());
        assertEquals(70.0, plan.volumeUtilizationPercent());
    }

    @Test
    void returnsEmptyPlanWhenThereAreNoOrders() {
        LoadPlan plan = optimizer.optimize(TRUCK, List.of());

        assertTrue(plan.selectedOrders().isEmpty());
        assertEquals(0, plan.totalPayoutCents());
        assertEquals(0.0, plan.weightUtilizationPercent());
    }

    @Test
    void returnsEmptyPlanWhenNothingFits() {
        List<Order> orders = List.of(
                order("big-1", 900_000, 50_000, 1_000, "2025-12-05", "2025-12-09", false),
                order("big-2", 800_000, 10_000, 4_000, "2025-12-05", "2025-12-09", false));

        assertTrue(optimizer.optimize(TRUCK, orders).selectedOrders().isEmpty());
    }

    @Test
    void neverMixesHazmatWithRegularFreight() {
        List<Order> orders = List.of(
                order("regular", 100_000, 10_000, 500, "2025-12-05", "2025-12-09", false),
                order("hazmat", 120_000, 10_000, 500, "2025-12-05", "2025-12-09", true));

        LoadPlan plan = optimizer.optimize(TRUCK, orders);

        assertEquals(List.of("hazmat"), ids(plan));
    }

    @Test
    void allowsSeveralHazmatOrdersTogether() {
        List<Order> orders = List.of(
                order("h1", 100_000, 10_000, 500, "2025-12-05", "2025-12-09", true),
                order("h2", 120_000, 10_000, 500, "2025-12-05", "2025-12-09", true),
                order("regular", 150_000, 10_000, 500, "2025-12-05", "2025-12-09", false));

        LoadPlan plan = optimizer.optimize(TRUCK, orders);

        assertEquals(List.of("h1", "h2"), ids(plan));
        assertEquals(220_000, plan.totalPayoutCents());
    }

    @Test
    void skipsOrdersWhoseTimeWindowsDoNotOverlap() {
        List<Order> orders = List.of(
                order("early", 100_000, 10_000, 500, "2025-12-01", "2025-12-03", false),
                order("late", 100_000, 10_000, 500, "2025-12-10", "2025-12-12", false),
                order("middle", 90_000, 10_000, 500, "2025-12-02", "2025-12-04", false));

        LoadPlan plan = optimizer.optimize(TRUCK, orders);

        assertEquals(List.of("early", "middle"), ids(plan));
    }

    @Test
    void keepsOrdersOnDifferentLanesApart() {
        Order dallas = order("dallas", 100_000, 10_000, 500, "2025-12-05", "2025-12-09", false);
        Order phoenix = new Order("phoenix", 150_000, 10_000, 500, "Los Angeles, CA", "Phoenix, AZ",
                LocalDate.parse("2025-12-05"), LocalDate.parse("2025-12-09"), false);

        LoadPlan plan = optimizer.optimize(TRUCK, List.of(dallas, phoenix));

        assertEquals(List.of("phoenix"), ids(plan));
    }

    @Test
    void treatsLaneNamesCaseAndWhitespaceInsensitively() {
        Order a = order("a", 100_000, 10_000, 500, "2025-12-05", "2025-12-09", false);
        Order b = new Order("b", 100_000, 10_000, 500, "  los angeles,  ca ", "DALLAS, TX",
                LocalDate.parse("2025-12-05"), LocalDate.parse("2025-12-09"), false);

        assertEquals(2, optimizer.optimize(TRUCK, List.of(a, b)).selectedOrders().size());
    }

    @Test
    void respectsBothWeightAndVolumeLimits() {
        List<Order> orders = List.of(
                order("heavy", 500_000, 40_000, 100, "2025-12-05", "2025-12-09", false),
                order("bulky", 400_000, 1_000, 2_900, "2025-12-05", "2025-12-09", false),
                order("small", 50_000, 2_000, 50, "2025-12-05", "2025-12-09", false));

        LoadPlan plan = optimizer.optimize(TRUCK, orders);

        // heavy + bulky would be 41,000 lbs but 3,000 cuft which is exactly the limit
        assertEquals(List.of("bulky", "heavy"), ids(plan));
        assertTrue(plan.totalWeightLbs() <= TRUCK.maxWeightLbs());
        assertTrue(plan.totalVolumeCuft() <= TRUCK.maxVolumeCuft());
    }

    @Test
    void handlesPayoutsLargerThanAnInt() {
        List<Order> orders = List.of(
                order("a", 3_000_000_000L, 20_000, 1_000, "2025-12-05", "2025-12-09", false),
                order("b", 3_000_000_000L, 20_000, 1_000, "2025-12-05", "2025-12-09", false));

        assertEquals(6_000_000_000L, optimizer.optimize(TRUCK, orders).totalPayoutCents());
    }

    @Test
    void matchesBruteForceOnRandomInputs() {
        Random random = new Random(42);
        for (int round = 0; round < 60; round++) {
            List<Order> orders = randomOrders(random, 12);

            LoadPlan plan = optimizer.optimize(TRUCK, orders);

            assertEquals(bruteForceBestPayout(TRUCK, orders), plan.totalPayoutCents(), "round " + round);
            assertTrue(plan.totalWeightLbs() <= TRUCK.maxWeightLbs());
            assertTrue(plan.totalVolumeCuft() <= TRUCK.maxVolumeCuft());
        }
    }

    @Test
    void solves22OrdersWellUnderTheTimeLimit() {
        Random random = new Random(7);
        List<Order> orders = new ArrayList<>();
        for (int i = 0; i < 22; i++) {
            // payout tracks size, so the payout bound prunes poorly and the search has real work to do
            long weight = 2_500 + random.nextInt(4_000);
            long volume = 150 + random.nextInt(300);
            long payout = weight * 10 + volume * 50 + random.nextInt(2_000);
            orders.add(order("ord-" + i, payout, weight, volume, "2025-12-05", "2025-12-09", false));
        }

        assertTimeout(Duration.ofMillis(800), () -> {
            optimizer.optimize(TRUCK, orders);
        });
    }

    // helpers

    private static List<Order> randomOrders(Random random, int count) {
        List<Order> orders = new ArrayList<>();
        String[] destinations = {"Dallas, TX", "Dallas, TX", "Phoenix, AZ"};
        for (int i = 0; i < count; i++) {
            int startDay = 1 + random.nextInt(10);
            int endDay = startDay + random.nextInt(8);
            orders.add(new Order("o" + i,
                    10_000 + random.nextInt(400_000),
                    2_000 + random.nextInt(20_000),
                    100 + random.nextInt(1_400),
                    "Los Angeles, CA",
                    destinations[random.nextInt(destinations.length)],
                    LocalDate.of(2025, 12, startDay),
                    LocalDate.of(2025, 12, endDay),
                    random.nextInt(5) == 0));
        }
        return orders;
    }

    private static long bruteForceBestPayout(Truck truck, List<Order> orders) {
        int n = orders.size();
        long best = 0;
        for (int mask = 0; mask < (1 << n); mask++) {
            long weight = 0, volume = 0, payout = 0;
            boolean ok = true;
            for (int i = 0; i < n && ok; i++) {
                if ((mask & (1 << i)) == 0) {
                    continue;
                }
                Order a = orders.get(i);
                weight += a.weightLbs();
                volume += a.volumeCuft();
                payout += a.payoutCents();
                for (int j = i + 1; j < n && ok; j++) {
                    if ((mask & (1 << j)) != 0 && !CompatibilityRules.compatible(a, orders.get(j))) {
                        ok = false;
                    }
                }
            }
            if (ok && weight <= truck.maxWeightLbs() && volume <= truck.maxVolumeCuft()) {
                best = Math.max(best, payout);
            }
        }
        return best;
    }

    private static Order order(String id, long payout, long weight, long volume,
                               String pickup, String delivery, boolean hazmat) {
        return new Order(id, payout, weight, volume, "Los Angeles, CA", "Dallas, TX",
                LocalDate.parse(pickup), LocalDate.parse(delivery), hazmat);
    }

    private static List<String> ids(LoadPlan plan) {
        return plan.selectedOrders().stream().map(Order::id).sorted().toList();
    }
}
