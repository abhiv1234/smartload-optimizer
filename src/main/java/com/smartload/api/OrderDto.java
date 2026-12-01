package com.smartload.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.smartload.domain.Order;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.LocalDate;

public record OrderDto(
        @NotBlank String id,
        @NotNull @PositiveOrZero @Max(1_000_000_000_000L)
        @JsonProperty("payout_cents") Long payoutCents,
        @NotNull @Positive @Max(10_000_000L)
        @JsonProperty("weight_lbs") Long weightLbs,
        @NotNull @Positive @Max(10_000_000L)
        @JsonProperty("volume_cuft") Long volumeCuft,
        @NotBlank String origin,
        @NotBlank String destination,
        @NotNull @JsonProperty("pickup_date") LocalDate pickupDate,
        @NotNull @JsonProperty("delivery_date") LocalDate deliveryDate,
        @JsonProperty("is_hazmat") boolean hazmat) {

    public Order toDomain() {
        return new Order(id, payoutCents, weightLbs, volumeCuft,
                origin, destination, pickupDate, deliveryDate, hazmat);
    }
}
