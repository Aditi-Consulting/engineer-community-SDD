package com.aditi.timeoff;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class TimeOffControllerIntegrationTest {

    @Autowired MockMvc mvc;

    static final String SUBMIT = """
        {"employeeId":"EMP-002","startDate":"2026-08-10","endDate":"2026-08-14","reason":"Holiday"}
        """;

    private String submitAndGetId() throws Exception {
        String response = mvc.perform(post("/requests")
                .contentType(MediaType.APPLICATION_JSON).content(SUBMIT))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return response.replaceAll(".*\"requestId\":\"([^\"]+)\".*", "$1");
    }

    @Test
    void happyPath_submitReturns201() throws Exception {
        mvc.perform(post("/requests")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"employeeId":"EMP-003","startDate":"2026-09-01","endDate":"2026-09-05","reason":"Vacation"}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.workingDays").value(5));
    }

    @Test
    void happyPath_submitThenApprove() throws Exception {
        String id = submitAndGetId();
        mvc.perform(post("/requests/" + id + "/approve")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"managerId\":\"MGR-001\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"))
            .andExpect(jsonPath("$.remainingBalance").value(15));
    }

    @Test
    void happyPath_submitThenReject() throws Exception {
        String id = submitAndGetId();
        mvc.perform(post("/requests/" + id + "/reject")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"managerId\":\"MGR-001\",\"reason\":\"Busy sprint\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("REJECTED"));
    }

    @Test
    void cancelApproved_restoresBalance() throws Exception {
        String id = submitAndGetId();
        mvc.perform(post("/requests/" + id + "/approve")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"managerId\":\"MGR-001\"}"));
        mvc.perform(post("/requests/" + id + "/cancel")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"employeeId\":\"EMP-002\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.balanceRestored").value(5));
    }

    @Test
    void overlapReturns409() throws Exception {
        submitAndGetId();
        mvc.perform(post("/requests")
                .contentType(MediaType.APPLICATION_JSON).content(SUBMIT))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("CONFLICT_ERROR"));
    }

    @Test
    void approveNonExistentReturns404() throws Exception {
        mvc.perform(post("/requests/DOES-NOT-EXIST/approve")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"managerId\":\"MGR-001\"}"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.error").value("NOT_FOUND_ERROR"));
    }

    @Test
    void getBalanceReturns200() throws Exception {
        mvc.perform(get("/employees/EMP-001/balance"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.remainingBalance").isNumber());
    }

    @Test
    void getBalanceUnknownEmployeeReturns404() throws Exception {
        mvc.perform(get("/employees/GHOST/balance"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.error").value("NOT_FOUND_ERROR"));
    }
}
