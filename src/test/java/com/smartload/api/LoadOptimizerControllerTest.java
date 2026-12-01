package com.smartload.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LoadOptimizerControllerTest {

    private static final String URL = "/api/v1/load-optimizer/optimize";

    @Autowired
    private MockMvc mvc;

    @Test
    void returnsTheOptimalLoadForTheSampleRequest() throws Exception {
        String body = Files.readString(Path.of("sample-request.json"));

        post(body)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.truck_id").value("truck-123"))
                .andExpect(jsonPath("$.selected_order_ids[0]").value("ord-001"))
                .andExpect(jsonPath("$.selected_order_ids[1]").value("ord-002"))
                .andExpect(jsonPath("$.total_payout_cents").value(430000))
                .andExpect(jsonPath("$.total_weight_lbs").value(30000))
                .andExpect(jsonPath("$.total_volume_cuft").value(2100))
                .andExpect(jsonPath("$.utilization_weight_percent").value(68.18))
                .andExpect(jsonPath("$.utilization_volume_percent").value(70.0));
    }

    @Test
    void emptyOrderListIsAValidRequest() throws Exception {
        post("""
                {"truck": {"id": "t1", "max_weight_lbs": 44000, "max_volume_cuft": 3000}, "orders": []}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selected_order_ids", hasSize(0)))
                .andExpect(jsonPath("$.total_payout_cents").value(0))
                .andExpect(jsonPath("$.utilization_weight_percent").value(0.0));
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        post("{ not json").andExpect(status().isBadRequest());
    }

    @Test
    void rejectsMissingTruck() throws Exception {
        post("{\"orders\": []}").andExpect(status().isBadRequest());
    }

    @Test
    void rejectsNegativeWeight() throws Exception {
        post(requestWithOrder("\"weight_lbs\": -5", "2025-12-05", "2025-12-09"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0]").exists());
    }

    @Test
    void rejectsPickupAfterDelivery() throws Exception {
        post(requestWithOrder("\"weight_lbs\": 100", "2025-12-12", "2025-12-09"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsBadDateFormat() throws Exception {
        post(requestWithOrder("\"weight_lbs\": 100", "05/12/2025", "2025-12-09"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsDuplicateOrderIds() throws Exception {
        String order = orderJson("dup", "\"weight_lbs\": 100", "2025-12-05", "2025-12-09");
        post("{\"truck\": {\"id\": \"t\", \"max_weight_lbs\": 1000, \"max_volume_cuft\": 1000}, "
                + "\"orders\": [" + order + "," + order + "]}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsMoreOrdersThanTheLimit() throws Exception {
        String orders = IntStream.range(0, 23)
                .mapToObj(i -> orderJson("o" + i, "\"weight_lbs\": 100", "2025-12-05", "2025-12-09"))
                .collect(Collectors.joining(","));

        post("{\"truck\": {\"id\": \"t\", \"max_weight_lbs\": 1000, \"max_volume_cuft\": 1000}, "
                + "\"orders\": [" + orders + "]}")
                .andExpect(status().isPayloadTooLarge());
    }

    @Test
    void rejectsOversizedBodies() throws Exception {
        String filler = "x".repeat(1_100_000);
        post("{\"truck\": {\"id\": \"" + filler + "\"}}")
                .andExpect(status().isPayloadTooLarge());
    }

    @Test
    void rejectsNonJsonContentType() throws Exception {
        mvc.perform(MockMvcRequestBuilders.post(URL).contentType(MediaType.TEXT_PLAIN).content("hello"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void healthEndpointIsUp() throws Exception {
        mvc.perform(MockMvcRequestBuilders.get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    private ResultActions post(String body) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post(URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private static String requestWithOrder(String weightField, String pickup, String delivery) {
        return "{\"truck\": {\"id\": \"t1\", \"max_weight_lbs\": 44000, \"max_volume_cuft\": 3000}, "
                + "\"orders\": [" + orderJson("o1", weightField, pickup, delivery) + "]}";
    }

    private static String orderJson(String id, String weightField, String pickup, String delivery) {
        return "{\"id\": \"" + id + "\", \"payout_cents\": 1000, " + weightField + ", "
                + "\"volume_cuft\": 10, \"origin\": \"Los Angeles, CA\", \"destination\": \"Dallas, TX\", "
                + "\"pickup_date\": \"" + pickup + "\", \"delivery_date\": \"" + delivery + "\", "
                + "\"is_hazmat\": false}";
    }
}
