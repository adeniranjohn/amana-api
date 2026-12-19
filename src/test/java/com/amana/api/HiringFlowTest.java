package com.amana.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

/** Walks the "How it works" flow end to end through the HTTP API. */
class HiringFlowTest extends ApiTestSupport {

    @Test
    void employerFindsTrialsHiresAndGetsFreeReplacement() throws Exception {
        String admin = login("admin@test.local", "admin-password");
        long workerId = listedDriver(admin, "Lekki", 100_000);

        // Public search shows the worker, without contact details.
        mvc.perform(get("/api/workers").param("jobType", "DRIVER").param("area", "lekki"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.id == " + workerId + ")].contact").value(org.hamcrest.Matchers.contains((Object) null)))
                .andExpect(jsonPath("$.items[?(@.id == " + workerId + ")].displayName").value(org.hamcrest.Matchers.contains("Tunde B.")));

        String employer = registerEmployer();
        long requestId = createRequest(employer, "FIND_AND_CHECK", "Lekki");

        mvc.perform(auth(get("/api/hire-requests/" + requestId + "/matches"), employer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(workerId));

        // Hiring without a good trial day is refused.
        mvc.perform(json(post("/api/hire-requests/" + requestId + "/placements"), employer,
                        "{\"workerId\":" + workerId + ",\"startDate\":\"" + LocalDate.now() + "\"}"))
                .andExpect(status().isUnprocessableContent());

        // Paid trial day: ₦100,000 / 22 days = ₦4,546, rounded up to ₦4,600.
        long trialId = id(mvc.perform(json(post("/api/hire-requests/" + requestId + "/trials"), employer,
                        "{\"workerId\":" + workerId + ",\"date\":\"" + LocalDate.now() + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fee").value(4600)));

        mvc.perform(json(post("/api/trials/" + trialId + "/complete"), employer, "{\"outcome\":\"HIRE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        long placementId = id(mvc.perform(json(post("/api/hire-requests/" + requestId + "/placements"), employer,
                        "{\"workerId\":" + workerId + ",\"startDate\":\"" + LocalDate.now() + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hireFee").value(25_000))
                .andExpect(jsonPath("$.guaranteeEndsOn").value(LocalDate.now().plusDays(30).toString()))
                .andExpect(jsonPath("$.worker.contact.phone").value(org.hamcrest.Matchers.startsWith("+234"))));

        // The hiring employer sees the phone; the public no longer sees the worker at all.
        mvc.perform(auth(get("/api/workers/" + workerId), employer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contact.fullName").value("Tunde Bakare"));
        mvc.perform(get("/api/workers/" + workerId)).andExpect(status().isNotFound());

        // Another employer cannot see this request or placement.
        String other = registerEmployer();
        mvc.perform(auth(get("/api/hire-requests/" + requestId), other)).andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/placements/" + placementId), other)).andExpect(status().isNotFound());

        // Not happy within 30 days: free replacement, request reopens, worker goes back on the list.
        mvc.perform(json(post("/api/placements/" + placementId + "/end"), employer,
                        "{\"reason\":\"Not the right fit\",\"requestReplacement\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.replacementFree").value(true))
                .andExpect(jsonPath("$.reopenedRequestId").value(requestId))
                .andExpect(jsonPath("$.placement.status").value("ENDED"));

        mvc.perform(auth(get("/api/hire-requests/" + requestId), employer))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.freeReplacement").value(true));
        mvc.perform(get("/api/workers/" + workerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contact").doesNotExist());
    }

    @Test
    void workerIsListedOnlyAfterIdentityGuarantorAndAddress() throws Exception {
        String admin = login("admin@test.local", "admin-password");
        long workerId = registerWorker(admin, "Yaba");

        mvc.perform(auth(post("/api/admin/workers/" + workerId + "/list"), admin))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Identity checked")));

        mvc.perform(get("/api/workers/" + workerId)).andExpect(status().isNotFound());
    }

    @Test
    void payrollForWorkersAmanaEmploys() throws Exception {
        String admin = login("admin@test.local", "admin-password");
        long workerId = listedDriver(admin, "Ikoyi", 100_000);
        String employer = registerEmployer();
        long requestId = createRequest(employer, "EMPLOY_FOR_YOU", "Ikoyi");

        long trialId = id(mvc.perform(json(post("/api/hire-requests/" + requestId + "/trials"), employer,
                "{\"workerId\":" + workerId + ",\"date\":\"" + LocalDate.now() + "\"}")));
        mvc.perform(json(post("/api/trials/" + trialId + "/complete"), employer, "{\"outcome\":\"HIRE\"}"));
        long placementId = id(mvc.perform(json(post("/api/hire-requests/" + requestId + "/placements"), employer,
                        "{\"workerId\":" + workerId + ",\"startDate\":\"" + LocalDate.now() + "\"}"))
                .andExpect(jsonPath("$.hireFee").value(0))
                .andExpect(jsonPath("$.monthly.employerTotal").value(130_000)));

        String period = YearMonth.now().toString();
        mvc.perform(json(post("/api/admin/payroll/runs"), admin, "{\"period\":\"" + period + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries[?(@.placementId == " + placementId + ")].workerNetPay")
                        .value(org.hamcrest.Matchers.contains(92_000)));

        // Running the same month again does not pay twice.
        mvc.perform(json(post("/api/admin/payroll/runs"), admin, "{\"period\":\"" + period + "\"}"))
                .andExpect(jsonPath("$.created").value(0));

        mvc.perform(auth(get("/api/placements/" + placementId + "/payroll"), employer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].employerPension").value(10_000))
                .andExpect(jsonPath("$[0].status").value("DUE"));
    }

    @Test
    void adminEndpointsNeedAdmin() throws Exception {
        String employer = registerEmployer();
        mvc.perform(auth(get("/api/admin/workers"), employer)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/workers")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/hire-requests")).andExpect(status().isUnauthorized());
    }

    @Test
    void publicFormsAndQuote() throws Exception {
        mvc.perform(json(post("/api/business-inquiries"), null,
                        "{\"contactName\":\"Ngozi\",\"organisationType\":\"ESTATE\",\"phone\":\"08031234567\",\"workersNeeded\":6}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("NEW"));

        mvc.perform(get("/api/meta/quote").param("plan", "FIND").param("monthlySalary", "120000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.oneOffFee").value(12_000))
                .andExpect(jsonPath("$.freeReplacementDays").value(0));

        mvc.perform(json(post("/api/worker-applications"), null, "{\"fullName\":\"\",\"phone\":\"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.phone").exists());
    }
}
