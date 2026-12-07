
package com.laundromat.testsupport;

import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public final class ApiTestSupport {

    private ApiTestSupport() {
    }

    public static String unique() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    public static MockHttpSession registerAndLogin(MockMvc mvc) throws Exception {
        String email = "test-" + unique() + "@test.com";
        String password = "password123";

        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test\",\"email\":\"" + email +
                                "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isCreated());

        return (MockHttpSession) mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email +
                                "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }

    public static MockHttpSession loginAdmin(MockMvc mvc) throws Exception {
        return (MockHttpSession) mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@laundromat.com\"," +
                                "\"password\":\"admin12345\"}"))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }

    public static String reservationBody(
            Long machineId,
            LocalDateTime start,
            int minutes) {

        return "{\"machineId\":" + machineId +
                ",\"startTime\":\"" + start +
                "\",\"endTime\":\"" + start.plusMinutes(minutes) + "\"}";
    }
}
