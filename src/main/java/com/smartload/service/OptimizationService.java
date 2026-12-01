package com.smartload.service;

import com.smartload.config.SmartLoadProperties;
import com.smartload.domain.LoadPlan;
import com.smartload.domain.Order;
import com.smartload.domain.Truck;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Entry point for the load optimization use case: validates the business rules that bean
 * validation can't express, runs the optimizer and caches results for repeated requests.
 *
 * The cache is keyed on the whole (truck, orders) input. Records give us value equality
 * for free, so an identical request is answered without running the search again.
 */
@Service
public class OptimizationService {

    private final LoadOptimizer optimizer = new LoadOptimizer();
    private final LruCache<CacheKey, LoadPlan> cache;
    private final int maxOrders;

    public OptimizationService(SmartLoadProperties properties) {
        this.maxOrders = properties.maxOrders();
        this.cache = new LruCache<>(properties.cacheSize());
    }

    public LoadPlan optimize(Truck truck, List<Order> orders) {
        validate(orders);

        CacheKey key = new CacheKey(truck, List.copyOf(orders));
        return cache.get(key).orElseGet(() -> {
            LoadPlan plan = inInputOrder(optimizer.optimize(truck, orders), orders);
            cache.put(key, plan);
            return plan;
        });
    }

    private void validate(List<Order> orders) {
        if (orders.size() > maxOrders) {
            throw new PayloadTooLargeException(
                    "Too many orders: got " + orders.size() + ", the limit is " + maxOrders);
        }
        Set<String> seen = new HashSet<>();
        for (Order order : orders) {
            if (!seen.add(order.id())) {
                throw new InvalidRequestException("Duplicate order id: " + order.id());
            }
            if (order.pickupDate().isAfter(order.deliveryDate())) {
                throw new InvalidRequestException(
                        "Order " + order.id() + " has a pickup_date after its delivery_date");
            }
        }
    }

    /** The optimizer reorders orders internally; hand them back the way the caller sent them. */
    private LoadPlan inInputOrder(LoadPlan plan, List<Order> original) {
        List<Order> ordered = original.stream()
                .filter(plan.selectedOrders()::contains)
                .toList();
        return new LoadPlan(plan.truck(), ordered,
                plan.totalPayoutCents(), plan.totalWeightLbs(), plan.totalVolumeCuft());
    }

    private record CacheKey(Truck truck, List<Order> orders) {
    }
}
