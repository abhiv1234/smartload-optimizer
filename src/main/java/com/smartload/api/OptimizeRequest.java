package com.smartload.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record OptimizeRequest(
        @NotNull @Valid TruckDto truck,
        @NotNull List<@NotNull @Valid OrderDto> orders) {
}
