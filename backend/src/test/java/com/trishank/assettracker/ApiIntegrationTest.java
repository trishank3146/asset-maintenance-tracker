package com.trishank.assettracker;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.jayway.jsonpath.JsonPath;
import com.trishank.assettracker.workorder.WorkOrder;
import com.trishank.assettracker.workorder.WorkOrderRepository;

/**
 * Integration tests: the whole application (controllers, services, JPA, Flyway migrations)
 * running against a real PostgreSQL 16 database started in Docker by Testcontainers.
 * Each test runs in a transaction that is rolled back, so tests don't affect each other.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class ApiIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private WorkOrderRepository workOrderRepository;

    // ---------------------------------------------------------------- helpers

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createAsset(String tag, String type) throws Exception {
        String body = """
                {"assetTag": "%s", "name": "Test asset %s", "type": "%s",
                 "location": "Building 1", "criticality": "HIGH", "installDate": "2020-05-01"}
                """.formatted(tag, tag, type);
        String json = postJson("/api/assets", body).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private long createWorkOrder(long assetId, String type, String priority, String assignedTo) throws Exception {
        String assigned = assignedTo == null ? "null" : "\"" + assignedTo + "\"";
        String body = """
                {"assetId": %d, "title": "Job on asset %d", "type": "%s", "priority": "%s", "assignedTo": %s}
                """.formatted(assetId, assetId, type, priority, assigned);
        String json = postJson("/api/work-orders", body).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private ResultActions changeStatus(long workOrderId, String newStatus) throws Exception {
        return mvc.perform(patch("/api/work-orders/{id}/status", workOrderId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"" + newStatus + "\"}"));
    }

    // ---------------------------------------------------------------- assets

    @Test
    void createAndFetchAsset() throws Exception {
        String json = postJson("/api/assets", """
                {"assetTag": " hvac-0100 ", "name": "Chiller", "type": "HVAC",
                 "location": "Basement", "criticality": "HIGH"}
                """)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/assets/")))
                .andExpect(jsonPath("$.assetTag").value("HVAC-0100"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.openWorkOrders").value(0))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(json, "$.id")).longValue();

        mvc.perform(get("/api/assets/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Chiller"));
    }

    @Test
    void duplicateAssetTagIsAConflict() throws Exception {
        createAsset("GEN-0100", "ELECTRICAL");
        postJson("/api/assets", """
                {"assetTag": "gen-0100", "name": "Copy", "type": "ELECTRICAL", "location": "Yard", "criticality": "LOW"}
                """)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("already exists")));
    }

    @Test
    void invalidAssetReturnsFieldErrors() throws Exception {
        postJson("/api/assets", """
                {"assetTag": "bad tag!", "name": "", "type": "HVAC", "location": "Roof",
                 "installDate": "2999-01-01"}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.assetTag").exists())
                .andExpect(jsonPath("$.fieldErrors.name").value("name is required"))
                .andExpect(jsonPath("$.fieldErrors.criticality").value("criticality is required"))
                .andExpect(jsonPath("$.fieldErrors.installDate").exists());
    }

    @Test
    void unknownEnumValueIsABadRequest() throws Exception {
        postJson("/api/assets", """
                {"assetTag": "X-1", "name": "Rocket", "type": "SPACESHIP", "location": "Moon", "criticality": "LOW"}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Malformed request")));
    }

    @Test
    void unknownAssetIsNotFound() throws Exception {
        mvc.perform(get("/api/assets/{id}", 999_999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void listAssetsWithFilters() throws Exception {
        createAsset("HVAC-0201", "HVAC");
        createAsset("HVAC-0202", "HVAC");
        createAsset("ELEV-0201", "ELEVATOR");

        mvc.perform(get("/api/assets").param("type", "HVAC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].assetTag").value("HVAC-0201"));   // sorted by tag
        mvc.perform(get("/api/assets").param("search", "elev"))
                .andExpect(jsonPath("$", hasSize(1)));
    }

    // ---------------------------------------------------------------- work orders

    @Test
    void urgentCorrectiveWorkFlowsThroughItsLifecycle() throws Exception {
        long assetId = createAsset("HVAC-0300", "HVAC");

        String json = postJson("/api/work-orders", """
                {"assetId": %d, "title": "Compressor tripping", "type": "CORRECTIVE", "priority": "CRITICAL"}
                """.formatted(assetId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.dueDate").value(LocalDate.now().plusDays(1).toString()))
                .andExpect(jsonPath("$.allowedNextStatuses", hasSize(2)))
                .andReturn().getResponse().getContentAsString();
        long workOrderId = ((Number) JsonPath.read(json, "$.id")).longValue();

        // Urgent corrective work takes the asset out of service
        mvc.perform(get("/api/assets/{id}", assetId))
                .andExpect(jsonPath("$.status").value("UNDER_MAINTENANCE"))
                .andExpect(jsonPath("$.openWorkOrders").value(1));

        // Can't start without a technician, then start with one
        changeStatus(workOrderId, "IN_PROGRESS").andExpect(status().isConflict());
        mvc.perform(patch("/api/work-orders/{id}/status", workOrderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"IN_PROGRESS\", \"assignedTo\": \"Ravi Kumar\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedTo").value("Ravi Kumar"))
                .andExpect(jsonPath("$.startedAt", notNullValue()));

        // Finishing the job returns the asset to service
        changeStatus(workOrderId, "COMPLETED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedAt", notNullValue()))
                .andExpect(jsonPath("$.allowedNextStatuses", hasSize(0)));
        mvc.perform(get("/api/assets/{id}", assetId))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.openWorkOrders").value(0));

        // Completed is final
        changeStatus(workOrderId, "OPEN").andExpect(status().isConflict());
    }

    @Test
    void invalidTransitionIsAConflict() throws Exception {
        long assetId = createAsset("FIRE-0300", "FIRE_SAFETY");
        long workOrderId = createWorkOrder(assetId, "INSPECTION", "MEDIUM", null);

        changeStatus(workOrderId, "COMPLETED")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("OPEN to COMPLETED")));
    }

    @Test
    void workOrderValidation() throws Exception {
        long assetId = createAsset("IT-0300", "IT_EQUIPMENT");
        postJson("/api/work-orders", """
                {"assetId": %d, "title": "", "type": "PREVENTIVE", "dueDate": "2000-01-01"}
                """.formatted(assetId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title").value("title is required"))
                .andExpect(jsonPath("$.fieldErrors.priority").value("priority is required"))
                .andExpect(jsonPath("$.fieldErrors.dueDate").value("dueDate cannot be in the past"));

        postJson("/api/work-orders", """
                {"assetId": 999999, "title": "Ghost", "type": "PREVENTIVE", "priority": "LOW"}
                """)
                .andExpect(status().isNotFound());
    }

    @Test
    void retiredAssetsCannotGetNewWorkAndOpenWorkBlocksRetirement() throws Exception {
        long assetId = createAsset("VAN-0300", "VEHICLE");
        String retire = """
                {"assetTag": "VAN-0300", "name": "Van", "type": "VEHICLE", "location": "Car park",
                 "criticality": "LOW", "status": "RETIRED"}
                """;
        long workOrderId = createWorkOrder(assetId, "PREVENTIVE", "LOW", "Anita");

        // Open work blocks retirement
        mvc.perform(put("/api/assets/{id}", assetId).contentType(MediaType.APPLICATION_JSON).content(retire))
                .andExpect(status().isConflict());

        // After cancelling the work, the asset can be retired
        changeStatus(workOrderId, "CANCELLED").andExpect(status().isOk());
        mvc.perform(put("/api/assets/{id}", assetId).contentType(MediaType.APPLICATION_JSON).content(retire))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RETIRED"));

        // Retired assets can't get new work orders
        postJson("/api/work-orders", """
                {"assetId": %d, "title": "Oil change", "type": "PREVENTIVE", "priority": "LOW"}
                """.formatted(assetId))
                .andExpect(status().isConflict());
    }

    @Test
    void assetsWithHistoryCannotBeDeleted() throws Exception {
        long withHistory = createAsset("ELEV-0400", "ELEVATOR");
        createWorkOrder(withHistory, "INSPECTION", "LOW", null);
        mvc.perform(delete("/api/assets/{id}", withHistory)).andExpect(status().isConflict());

        long unused = createAsset("ELEV-0401", "ELEVATOR");
        mvc.perform(delete("/api/assets/{id}", unused)).andExpect(status().isNoContent());
        mvc.perform(get("/api/assets/{id}", unused)).andExpect(status().isNotFound());
    }

    @Test
    void overdueFilterAndOrdering() throws Exception {
        long assetId = createAsset("GEN-0500", "ELECTRICAL");
        long late = createWorkOrder(assetId, "PREVENTIVE", "LOW", null);
        createWorkOrder(assetId, "PREVENTIVE", "CRITICAL", null);

        // Push one work order's due date into the past
        WorkOrder workOrder = workOrderRepository.findById(late).orElseThrow();
        workOrder.setDueDate(LocalDate.now().minusDays(3));
        workOrderRepository.flush();

        mvc.perform(get("/api/work-orders").param("overdue", "true").param("assetId", String.valueOf(assetId)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(late))
                .andExpect(jsonPath("$[0].overdue").value(true));

        // Queue order: most urgent first
        mvc.perform(get("/api/work-orders").param("assetId", String.valueOf(assetId)))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].priority").value("CRITICAL"));
    }

    // ---------------------------------------------------------------- reports and ops

    @Test
    void summaryReport() throws Exception {
        long assetId = createAsset("HVAC-0600", "HVAC");
        long repair = createWorkOrder(assetId, "CORRECTIVE", "HIGH", "Ravi");
        createWorkOrder(assetId, "PREVENTIVE", "LOW", null);
        changeStatus(repair, "IN_PROGRESS").andExpect(status().isOk());
        changeStatus(repair, "COMPLETED").andExpect(status().isOk());
        // Write pending changes to PostgreSQL so the report's native SQL queries can see them
        workOrderRepository.flush();

        mvc.perform(get("/api/reports/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assetsByStatus.ACTIVE").value(1))
                .andExpect(jsonPath("$.assetsByStatus.RETIRED").value(0))
                .andExpect(jsonPath("$.workOrdersByStatus.COMPLETED").value(1))
                .andExpect(jsonPath("$.workOrdersByStatus.OPEN").value(1))
                .andExpect(jsonPath("$.openWorkOrdersByPriority.LOW").value(1))
                .andExpect(jsonPath("$.overdueWorkOrders").value(0))
                .andExpect(jsonPath("$.meanTimeToRepairHours", notNullValue()))
                .andExpect(jsonPath("$.topProblemAssets[0].assetTag").value("HVAC-0600"))
                .andExpect(jsonPath("$.topProblemAssets[0].correctiveCount").value(1));
    }

    @Test
    void emptySummaryHasNoRepairTime() throws Exception {
        mvc.perform(get("/api/reports/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meanTimeToRepairHours", nullValue()))
                .andExpect(jsonPath("$.topProblemAssets", hasSize(0)));
    }

    @Test
    void healthEndpointsForOpenShiftProbes() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
    }

    @Test
    void unknownUrlReturnsJson404() throws Exception {
        mvc.perform(get("/api/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
