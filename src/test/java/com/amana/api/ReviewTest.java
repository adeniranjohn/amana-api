package com.amana.api;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

/** Employers rate workers they hired; ratings go public only after Amana approves them. */
class ReviewTest extends ApiTestSupport {

    @Test
    void ratingIsPublicOnlyAfterApproval() throws Exception {
        String admin = login(MANAGER_EMAIL, MANAGER_PASSWORD);
        long workerId = listedDriver(admin, "Gbagada", 100_000);
        String employer = registerEmployer();
        long placementId = hire(employer, workerId, "Gbagada");

        long reviewId = id(mvc.perform(json(put("/api/placements/" + placementId + "/review"), employer,
                        "{\"rating\":4,\"comment\":\"Careful driver, always on time.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING")));

        // Pending: not in the public rating or the public list.
        endAndRelist(employer, placementId);
        mvc.perform(get("/api/workers/" + workerId))
                .andExpect(jsonPath("$.rating").doesNotExist())
                .andExpect(jsonPath("$.reviewCount").value(0));
        mvc.perform(get("/api/workers/" + workerId + "/reviews")).andExpect(jsonPath("$.totalItems").value(0));

        // It shows up in the admin queue, and approval makes it public.
        mvc.perform(auth(get("/api/admin/reviews"), admin))
                .andExpect(jsonPath("$.items[?(@.id == " + reviewId + ")].rating").value(contains(4)));
        mvc.perform(auth(post("/api/admin/reviews/" + reviewId + "/approve"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.moderatedBy").value("Amana Admin"));

        mvc.perform(get("/api/workers/" + workerId))
                .andExpect(jsonPath("$.rating").value(4.0))
                .andExpect(jsonPath("$.reviewCount").value(1));
        mvc.perform(get("/api/workers/" + workerId + "/reviews"))
                .andExpect(jsonPath("$.items[0].rating").value(4))
                .andExpect(jsonPath("$.items[0].reviewerName").value("Ada O."))
                .andExpect(jsonPath("$.items[0].comment").value("Careful driver, always on time."));
        mvc.perform(get("/api/workers").param("minRating", "4").param("area", "Gbagada"))
                .andExpect(jsonPath("$.items[*].id").value(contains((int) workerId)));
        mvc.perform(get("/api/workers").param("minRating", "4.5").param("area", "Gbagada"))
                .andExpect(jsonPath("$.totalItems").value(0));

        // Editing an approved review takes it down until it is approved again.
        mvc.perform(json(put("/api/placements/" + placementId + "/review"), employer, "{\"rating\":2}"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.id").value(reviewId));
        mvc.perform(get("/api/workers/" + workerId)).andExpect(jsonPath("$.reviewCount").value(0));

        // Rejecting needs a reason, which the employer then sees.
        mvc.perform(json(post("/api/admin/reviews/" + reviewId + "/reject"), admin, "{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/admin/reviews/" + reviewId + "/reject"), admin,
                        "{\"reason\":\"Please say what went wrong\"}"))
                .andExpect(jsonPath("$.status").value("REJECTED"));
        mvc.perform(auth(get("/api/placements/" + placementId + "/review"), employer))
                .andExpect(jsonPath("$.rejectionReason").value("Please say what went wrong"));
    }

    @Test
    void onlyTheHiringEmployerCanRate() throws Exception {
        String admin = login(MANAGER_EMAIL, MANAGER_PASSWORD);
        long workerId = listedDriver(admin, "Festac", 90_000);
        String employer = registerEmployer();
        long placementId = hire(employer, workerId, "Festac");

        String stranger = registerEmployer();
        mvc.perform(json(put("/api/placements/" + placementId + "/review"), stranger, "{\"rating\":1}"))
                .andExpect(status().isNotFound());
        mvc.perform(json(put("/api/placements/" + placementId + "/review"), admin, "{\"rating\":5}"))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(json(put("/api/placements/" + placementId + "/review"), employer, "{\"rating\":6}"))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/admin/reviews/1/approve"), employer, "{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void cannotRateBeforeTheStartDate() throws Exception {
        String admin = login(MANAGER_EMAIL, MANAGER_PASSWORD);
        long workerId = listedDriver(admin, "Magodo", 90_000);
        String employer = registerEmployer();
        long placementId = hire(employer, workerId, "Magodo", LocalDate.now().plusDays(7));

        mvc.perform(json(put("/api/placements/" + placementId + "/review"), employer, "{\"rating\":5}"))
                .andExpect(status().isUnprocessableContent());
    }

    private long hire(String employer, long workerId, String area) throws Exception {
        return hire(employer, workerId, area, LocalDate.now());
    }

    private long hire(String employer, long workerId, String area, LocalDate start) throws Exception {
        long requestId = createRequest(employer, "FIND", area);
        long trialId = id(mvc.perform(json(post("/api/hire-requests/" + requestId + "/trials"), employer,
                "{\"workerId\":" + workerId + ",\"date\":\"" + LocalDate.now() + "\"}")));
        mvc.perform(json(post("/api/trials/" + trialId + "/complete"), employer, "{\"outcome\":\"HIRE\"}"));
        return id(mvc.perform(json(post("/api/hire-requests/" + requestId + "/placements"), employer,
                        "{\"workerId\":" + workerId + ",\"startDate\":\"" + start + "\"}"))
                .andExpect(status().isCreated()));
    }

    /** Ends the placement so the worker's public profile is visible again. */
    private void endAndRelist(String employer, long placementId) throws Exception {
        mvc.perform(json(post("/api/placements/" + placementId + "/end"), employer,
                        "{\"reason\":\"Moved house\",\"requestReplacement\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.placement.status").value("ENDED"));
    }
}
