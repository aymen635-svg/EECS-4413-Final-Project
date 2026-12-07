package com.laundromat.maintenance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.laundromat.model.Machine;
import com.laundromat.repository.MachineRepository;
import com.laundromat.testsupport.RecordingEventPublisher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import static com.laundromat.testsupport.ApiTestSupport.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(RecordingEventPublisher.Config.class)
class MaintenanceControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired MachineRepository machines;
    @Autowired RecordingEventPublisher recorder;

    private String body(Long machineId, String description) {
        return "{\"machineId\":" + machineId + ",\"description\":\"" + description + "\"}";
    }

    @Test
    void openingTakesMachineOutOfServiceAndEmitsEvent_thenCompleteRestoresIt() throws Exception {
        MockHttpSession admin = loginAdmin(mvc);
        Machine machine = machines.save(new Machine("MNT-" + unique(), "DRYER"));

        String created = mvc.perform(post("/api/admin/maintenance").session(admin).contentType(APPLICATION_JSON)
                        .content(body(machine.getId(), "Belt replacement")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.type").value("MANUAL"))
                .andReturn().getResponse().getContentAsString();
        long id = json.readTree(created).get("maintenanceId").asLong();

        assertEquals("OUT_OF_SERVICE", machines.findById(machine.getId()).orElseThrow().getStatus());
        assertEquals(1, recorder.ofType("MaintenanceRequired").stream()
                .filter(s -> json.valueToTree(s.envelope()).at("/data/maintenanceId").asLong() == id).count());

        // a second open record for the same machine is rejected
        mvc.perform(post("/api/admin/maintenance").session(admin).contentType(APPLICATION_JSON)
                .content(body(machine.getId(), "Again"))).andExpect(status().isConflict());

        mvc.perform(patch("/api/admin/maintenance/" + id + "/complete").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        assertEquals("AVAILABLE", machines.findById(machine.getId()).orElseThrow().getStatus());

        mvc.perform(patch("/api/admin/maintenance/" + id + "/complete").session(admin)).andExpect(status().isConflict());
    }

    @Test
    void onlyAdminsMayUseMaintenanceApi() throws Exception {
        mvc.perform(get("/api/admin/maintenance")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/maintenance").session(registerAndLogin(mvc))).andExpect(status().isForbidden());
    }

    @Test
    void invalidInputIsRejected() throws Exception {
        MockHttpSession admin = loginAdmin(mvc);
        mvc.perform(post("/api/admin/maintenance").session(admin).contentType(APPLICATION_JSON)
                .content("{\"machineId\":1,\"description\":\"\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/maintenance").session(admin).contentType(APPLICATION_JSON)
                .content(body(999999L, "Ghost machine"))).andExpect(status().isNotFound());
        mvc.perform(get("/api/admin/maintenance").param("status", "BOGUS").session(admin)).andExpect(status().isBadRequest());
    }
}