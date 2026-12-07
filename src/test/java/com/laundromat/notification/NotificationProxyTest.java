package com.laundromat.notification;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static com.laundromat.testsupport.ApiTestSupport.registerAndLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "app.notifications.url=http://localhost:1")  // nothing listens here
@AutoConfigureMockMvc
class NotificationProxyTest {

    @Autowired MockMvc mvc;

    @Test
    void requiresLogin() throws Exception {
        mvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
    }

    @Test
    void serviceFailureBecomes503WithAFriendlyMessage() throws Exception {
        mvc.perform(get("/api/notifications").session(registerAndLogin(mvc)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Notifications are temporarily unavailable"));
    }
}
