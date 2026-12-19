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

/** Shared setup and HTTP helpers for API tests. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class ApiTestSupport {

    protected static final AtomicInteger SEQ = new AtomicInteger();

    @Autowired
    protected MockMvc mvc;

    /** The first platform manager, created at startup from application-test.yml. */
    protected static final String MANAGER_EMAIL = "admin@test.local";
    protected static final String MANAGER_PASSWORD = "admin-password";

    protected long listedDriver(String admin, String area, long rate) throws Exception {
        long workerId = registerWorker(admin, area);
        mvc.perform(json(put("/api/admin/workers/" + workerId), admin,
                        "{\"monthlyRate\":" + rate + ",\"languages\":[\"ENGLISH\",\"YORUBA\"],\"yearsExperience\":30}"))
                .andExpect(status().isOk());
        for (String check : new String[] {"IDENTITY", "GUARANTOR", "ADDRESS"}) {
            mvc.perform(json(put("/api/admin/workers/" + workerId + "/checks/" + check), admin, "{\"status\":\"PASSED\"}"))
                    .andExpect(status().isOk());
        }
        mvc.perform(auth(post("/api/admin/workers/" + workerId + "/list"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LISTED"));
        return workerId;
    }

    /** An operator or manager registers a driver they have spoken to. */
    protected long registerWorker(String staff, String area) throws Exception {
        return id(mvc.perform(json(post("/api/admin/workers"), staff,
                        "{\"fullName\":\"Tunde Bakare\",\"phone\":\"" + newPhone() + "\",\"jobType\":\"DRIVER\",\"area\":\""
                                + area + "\",\"preferredLanguage\":\"YORUBA\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("APPLIED")));
    }

    protected static String newPhone() {
        return String.format("080%08d", SEQ.incrementAndGet());
    }

    /** A manager adds an operator; returns the operator's email and temporary password. */
    protected String[] addOperator(String manager) throws Exception {
        String email = "operator" + SEQ.incrementAndGet() + "@test.local";
        String body = mvc.perform(json(post("/api/admin/staff/operators"), manager,
                        "{\"fullName\":\"Bola Ade\",\"email\":\"" + email + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.operator.role").value("OPERATOR"))
                .andReturn().getResponse().getContentAsString();
        return new String[] {email, JsonPath.read(body, "$.temporaryPassword")};
    }

    protected long createRequest(String employer, String plan, String area) throws Exception {
        return id(mvc.perform(json(post("/api/hire-requests"), employer,
                        "{\"jobType\":\"DRIVER\",\"area\":\"" + area + "\",\"schedule\":\"Mon to Fri\",\"plan\":\"" + plan + "\"}"))
                .andExpect(status().isCreated()));
    }

    protected String registerEmployer() throws Exception {
        String email = "employer" + SEQ.incrementAndGet() + "@test.local";
        String body = mvc.perform(json(post("/api/auth/register"), null,
                        "{\"fullName\":\"Ada Obi\",\"email\":\"" + email + "\",\"phone\":\"08030000000\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    protected String login(String email, String password) throws Exception {
        String body = mvc.perform(json(post("/api/auth/login"), null,
                        "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    protected static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder req, String token) {
        return token == null ? req : req.header("Authorization", "Bearer " + token);
    }

    protected static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder req, String token, String body) {
        return auth(req, token).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    protected static long id(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        assertThat(id).isNotNull();
        return id.longValue();
    }
}
