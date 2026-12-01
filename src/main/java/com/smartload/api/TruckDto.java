package com.smartload.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.smartload.domain.Truck;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record TruckDto(
        @NotBlank String id,
        @NotNull @Positive @Max(10_000_000L)
        @JsonProperty("max_weight_lbs") Long maxWeightLbs,
        @NotNull @Positive @Max(10_000_000L)
        @JsonProperty("max_volume_cuft") Long maxVolumeCuft) {

    public Truck toDomain() {
        return new Truck(id, maxWeightLbs, maxVolumeCuft);
    }
}
