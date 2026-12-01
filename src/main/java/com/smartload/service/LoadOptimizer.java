package com.smartload.service;

import com.smartload.domain.LoadPlan;
import com.smartload.domain.Order;
import com.smartload.domain.Truck;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Finds the most profitable set of mutually compatible orders that fits on a truck.
 *
 * This is a two-dimensional knapsack (weight and volume) with a pairwise compatibility
 * constraint on top. With at most ~22 orders a depth-first search over include/exclude
 * decisions is plenty fast, as long as we prune well:
 *
 * <ul>
 *   <li>orders that can never fit on the truck on their own are dropped up front</li>
 *   <li>orders are sorted by payout (highest first) so good solutions show up early</li>
 *   <li>a branch is abandoned when even taking every remaining order cannot beat the best
 *       payout found so far</li>
 *   <li>compatibility is tracked as a bitmask, so excluding an incompatible order is a
 *       single AND</li>
 * </ul>
 *
 * Ties on payout are resolved in favour of whichever solution the search finds first, which
 * makes results deterministic for a given input.
 */
public class LoadOptimizer {

    // subsets are tracked in an int bitmask
    private static final int MAX_SEARCHABLE_ORDERS = 30;

    public LoadPlan optimize(Truck truck, List<Order> orders) {
        List<Order> candidates = new ArrayList<>();
        for (Order order : orders) {
            if (order.weightLbs() <= truck.maxWeightLbs() && order.volumeCuft() <= truck.maxVolumeCuft()) {
                candidates.add(order);
            }
        }
        if (candidates.isEmpty()) {
            return LoadPlan.empty(truck);
        }
        if (candidates.size() > MAX_SEARCHABLE_ORDERS) {
            throw new IllegalArgumentException("Cannot optimize more than " + MAX_SEARCHABLE_ORDERS + " orders at once");
        }
        candidates.sort(Comparator.comparingLong(Order::payoutCents).reversed());

        Search search = new Search(truck, candidates);
        search.run();
        return search.toPlan();
    }

    private static final class Search {

        private final Truck truck;
        private final List<Order> orders;
        private final int n;
        private final long[] weight;
        private final long[] volume;
        private final long[] payout;
        private final int[] compatibleWith;
        private final long[] payoutFromIndex;

        private long bestPayout = 0;
        private int bestMask = 0;

        Search(Truck truck, List<Order> orders) {
            this.truck = truck;
            this.orders = orders;
            this.n = orders.size();
            this.weight = new long[n];
            this.volume = new long[n];
            this.payout = new long[n];
            this.compatibleWith = new int[n];
            this.payoutFromIndex = new long[n + 1];

            for (int i = 0; i < n; i++) {
                Order o = orders.get(i);
                weight[i] = o.weightLbs();
                volume[i] = o.volumeCuft();
                payout[i] = o.payoutCents();
                for (int j = 0; j < n; j++) {
                    if (i == j || CompatibilityRules.compatible(o, orders.get(j))) {
                        compatibleWith[i] |= 1 << j;
                    }
                }
            }
            for (int i = n - 1; i >= 0; i--) {
                payoutFromIndex[i] = payoutFromIndex[i + 1] + payout[i];
            }
        }

        void run() {
            explore(0, 0, 0L, 0L, 0L, (1 << n) - 1);
        }

        private void explore(int index, int chosen, long usedWeight, long usedVolume, long earned, int stillAllowed) {
            if (earned > bestPayout) {
                bestPayout = earned;
                bestMask = chosen;
            }
            if (index == n) {
                return;
            }
            // even grabbing everything that is left would not beat what we already have
            if (earned + payoutFromIndex[index] <= bestPayout) {
                return;
            }

            boolean canTake = (stillAllowed & (1 << index)) != 0
                    && usedWeight + weight[index] <= truck.maxWeightLbs()
                    && usedVolume + volume[index] <= truck.maxVolumeCuft();
            if (canTake) {
                explore(index + 1,
                        chosen | (1 << index),
                        usedWeight + weight[index],
                        usedVolume + volume[index],
                        earned + payout[index],
                        stillAllowed & compatibleWith[index]);
            }
            explore(index + 1, chosen, usedWeight, usedVolume, earned, stillAllowed);
        }

        LoadPlan toPlan() {
            List<Order> picked = new ArrayList<>();
            long totalWeight = 0;
            long totalVolume = 0;
            for (int i = 0; i < n; i++) {
                if ((bestMask & (1 << i)) != 0) {
                    picked.add(orders.get(i));
                    totalWeight += weight[i];
                    totalVolume += volume[i];
                }
            }
            return new LoadPlan(truck, List.copyOf(picked), bestPayout, totalWeight, totalVolume);
        }
    }
}
