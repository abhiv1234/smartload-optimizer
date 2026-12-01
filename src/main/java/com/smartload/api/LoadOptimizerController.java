package com.smartload.api;

import com.smartload.domain.LoadPlan;
import com.smartload.domain.Order;
import com.smartload.service.OptimizationService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/load-optimizer")
public class LoadOptimizerController {

    private final OptimizationService service;

    public LoadOptimizerController(OptimizationService service) {
        this.service = service;
    }

    @PostMapping(value = "/optimize",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public OptimizeResponse optimize(@Valid @RequestBody OptimizeRequest request) {
        List<Order> orders = request.orders().stream().map(OrderDto::toDomain).toList();
        LoadPlan plan = service.optimize(request.truck().toDomain(), orders);
        return OptimizeResponse.from(plan);
    }
}
