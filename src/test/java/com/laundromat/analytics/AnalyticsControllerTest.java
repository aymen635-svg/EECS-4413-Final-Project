package com.laundromat.analytics;
import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.laundromat.model.Machine;
import com.laundromat.repository.MachineRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;


import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;


import static com.laundromat.testsupport.ApiTestSupport.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@SpringBootTest
@AutoConfigureMockMvc
class AnalyticsControllerTest {


   @Autowired MockMvc mvc;
   @Autowired ObjectMapper json;
   @Autowired MachineRepository machines;


   private JsonNode summary(MockHttpSession admin) throws Exception {
       return json.readTree(mvc.perform(get("/api/admin/analytics/summary").session(admin))
               .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
   }


   @Test
   void onlyAdminsCanReadTheSummary() throws Exception {
       mvc.perform(get("/api/admin/analytics/summary")).andExpect(status().isUnauthorized());
       mvc.perform(get("/api/admin/analytics/summary").session(registerAndLogin(mvc))).andExpect(status().isForbidden());
   }


   @Test
   void summaryReflectsNewMachinesReservationsAndPayments() throws Exception {
       MockHttpSession admin = loginAdmin(mvc);
       JsonNode before = summary(admin);


       MockHttpSession customer = registerAndLogin(mvc);
       Machine machine = machines.save(new Machine("ANL-" + unique(), "WASHER"));
       LocalDateTime start = LocalDateTime.now().plusDays(5).truncatedTo(ChronoUnit.MINUTES);


       String created = mvc.perform(post("/api/reservations").session(customer).contentType(APPLICATION_JSON)
                       .content(reservationBody(machine.getId(), start, 60)))
               .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
       long reservationId = json.readTree(created).get("reservationId").asLong();


       mvc.perform(post("/api/payments").session(customer).contentType(APPLICATION_JSON)
                       .content("{\"reservationId\":" + reservationId + ",\"paymentToken\":\"tok_visa\"}"))
               .andExpect(status().isCreated());


       JsonNode after = summary(admin);
       assertEquals(before.at("/machines/total").asLong() + 1, after.at("/machines/total").asLong());
       assertEquals(before.at("/reservations/total").asLong() + 1, after.at("/reservations/total").asLong());
       assertEquals(before.at("/payments/byStatus/SUCCEEDED").asLong() + 1, after.at("/payments/byStatus/SUCCEEDED").asLong());
       // a 60 minute washer booking costs 5.00 (app.pricing.washer-per-hour)
       BigDecimal delta = after.at("/revenue/net").decimalValue().subtract(before.at("/revenue/net").decimalValue());
       assertEquals(0, new BigDecimal("5.00").compareTo(delta));
   }
}
