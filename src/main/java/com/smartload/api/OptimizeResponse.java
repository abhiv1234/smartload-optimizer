package com.smartload.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.smartload.domain.LoadPlan;
import com.smartload.domain.Order;

import java.util.List;

public record OptimizeResponse(
        @JsonProperty("truck_id") String truckId,
        @JsonProperty("selected_order_ids") List<String> selectedOrderIds,
        @JsonProperty("total_payout_cents") long totalPayoutCents,
        @JsonProperty("total_weight_lbs") long totalWeightLbs,
        @JsonProperty("total_volume_cuft") long totalVolumeCuft,
        @JsonProperty("utilization_weight_percent") double utilizationWeightPercent,
        @JsonProperty("utilization_volume_percent") double utilizationVolumePercent) {

    public static OptimizeResponse from(LoadPlan plan) {
        List<String> ids = plan.selectedOrders().stream().map(Order::id).toList();
        return new OptimizeResponse(
                plan.truck().id(),
                ids,
                plan.totalPayoutCents(),
                plan.totalWeightLbs(),
                plan.totalVolumeCuft(),
                plan.weightUtilizationPercent(),
                plan.volumeUtilizationPercent());
    }
}
