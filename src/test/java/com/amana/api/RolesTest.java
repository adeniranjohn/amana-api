package com.amana.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Collection;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import com.amana.api.notify.Email;
import com.amana.api.notify.Mailer;
import com.jayway.jsonpath.JsonPath;

/** Employers, operators and platform managers: who can do what, and who gets emailed. */
class RolesTest extends ApiTestSupport {

    @MockitoSpyBean
    Mailer mailer;

    @AfterEach
    void resetMailer() {
        reset(mailer);
    }

    private static Collection<String> including(String email) {
        return argThat(to -> to != null && to.contains(email));
    }

    private static Email emailWith(String text) {
        return argThat(e -> e != null && e.text().contains(text) && e.html().contains(org.springframework.web.util.HtmlUtils.htmlEscape(text)));
    }

    private int workerCount(String staff) throws Exception {
        String body = mvc.perform(auth(get("/api/admin/workers"), staff)).andReturn().getResponse().getContentAsString();
        Number total = JsonPath.read(body, "$.totalItems");
        return total.intValue();
    }

    @Test
    void workerInterestIsEmailedToStaffAndNotSaved() throws Exception {
        String manager = login(MANAGER_EMAIL, MANAGER_PASSWORD);
        String[] operator = addOperator(manager);
        int before = workerCount(manager);

        mvc.perform(json(post("/api/worker-applications"), null,
                        "{\"fullName\":\"Musa Ibrahim\",\"phone\":\"" + newPhone()
                                + "\",\"jobType\":\"GUARD\",\"area\":\"Yaba\",\"preferredLanguage\":\"HAUSA\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").exists());

        verify(mailer).send(including(operator[0]), startsWith("Worker interest: Musa Ibrahim"), emailWith("Call them back in Hausa"));
        verify(mailer).send(including(MANAGER_EMAIL), startsWith("Worker interest"), any());
        org.assertj.core.api.Assertions.assertThat(workerCount(manager)).isEqualTo(before);
    }

    @Test
    void workerIsToldWhenTheirInterestCouldNotBeSent() throws Exception {
        doThrow(new MailSendException("mail server down"))
                .when(mailer).send(any(), startsWith("Worker interest"), any());

        mvc.perform(json(post("/api/worker-applications"), null,
                        "{\"fullName\":\"Ada Eze\",\"phone\":\"" + newPhone() + "\",\"jobType\":\"NANNY\",\"area\":\"Ikeja\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("try again")));
    }

    @Test
    void newRequestEmailsEveryOperatorAndManager() throws Exception {
        String manager = login(MANAGER_EMAIL, MANAGER_PASSWORD);
        String[] operator = addOperator(manager);
        String employer = registerEmployer();

        long requestId = id(mvc.perform(json(post("/api/hire-requests"), employer,
                        "{\"jobType\":\"COOK\",\"area\":\"Surulere\",\"schedule\":\"Weekdays\",\"plan\":\"FIND\","
                                + "\"contactPreference\":\"PHONE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contactPreference").value("PHONE")));

        // Sent in the background once the request is saved.
        verify(mailer, timeout(5000)).send(including(operator[0]), eq("New request #" + requestId + ": Cook in Surulere (call)"),
                emailWith("Call the employer"));
        verify(mailer, timeout(5000)).send(including(MANAGER_EMAIL), startsWith("New request #" + requestId), any());

        // Email is the default.
        mvc.perform(json(post("/api/hire-requests"), employer,
                        "{\"jobType\":\"COOK\",\"area\":\"Surulere\",\"schedule\":\"Weekdays\",\"plan\":\"FIND\"}"))
                .andExpect(jsonPath("$.contactPreference").value("EMAIL"));
    }

    @Test
    void operatorFollowsUpAndTheEmployerSeesWhoButNotTheNote() throws Exception {
        String manager = login(MANAGER_EMAIL, MANAGER_PASSWORD);
        String[] op = addOperator(manager);
        String operator = login(op[0], op[1]);
        String employer = registerEmployer();
        long requestId = createRequest(employer, "FIND", "Ajah");

        mvc.perform(auth(get("/api/admin/hire-requests").param("awaitingFollowUp", "true"), operator))
                .andExpect(jsonPath("$.items[?(@.id == " + requestId + ")]").isNotEmpty());

        mvc.perform(json(post("/api/admin/hire-requests/" + requestId + "/follow-up"), operator,
                        "{\"note\":\"Emailed three drivers near Ajah\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.followedUpBy").value("Bola Ade"))
                .andExpect(jsonPath("$.followUpNote").value("Emailed three drivers near Ajah"));

        mvc.perform(auth(get("/api/admin/hire-requests").param("awaitingFollowUp", "true"), operator))
                .andExpect(jsonPath("$.items[?(@.id == " + requestId + ")]").isEmpty());

        mvc.perform(auth(get("/api/hire-requests/" + requestId), employer))
                .andExpect(jsonPath("$.followedUpBy").value("Bola Ade"))
                .andExpect(jsonPath("$.followUpNote").doesNotExist());

        // Employers cannot record follow-ups.
        mvc.perform(json(post("/api/admin/hire-requests/" + requestId + "/follow-up"), employer, "{\"note\":\"x\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void operatorsRunWorkersAndHiringButNotPayrollOrStaff() throws Exception {
        String manager = login(MANAGER_EMAIL, MANAGER_PASSWORD);
        String[] op = addOperator(manager);
        String operator = login(op[0], op[1]);

        // Allowed: register, check and list workers; reviews queue; requests.
        long workerId = listedDriver(operator, "Oshodi", 95_000);
        mvc.perform(auth(get("/api/admin/reviews"), operator)).andExpect(status().isOk());
        mvc.perform(auth(get("/api/admin/hire-requests"), operator)).andExpect(status().isOk());
        mvc.perform(auth(get("/api/workers/" + workerId), operator))
                .andExpect(jsonPath("$.contact.phone").exists());

        // Managers only.
        mvc.perform(auth(get("/api/admin/payroll").param("period", "2026-12"), operator)).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/admin/business-inquiries"), operator)).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/admin/staff"), operator)).andExpect(status().isForbidden());
        mvc.perform(json(post("/api/admin/staff/operators"), operator, "{\"fullName\":\"X\",\"email\":\"x@test.local\"}"))
                .andExpect(status().isForbidden());

        // Only employers post requests.
        mvc.perform(json(post("/api/hire-requests"), operator,
                        "{\"jobType\":\"DRIVER\",\"area\":\"Oshodi\",\"schedule\":\"Mon to Fri\",\"plan\":\"FIND\"}"))
                .andExpect(status().isForbidden());

        // Managers see everything.
        mvc.perform(auth(get("/api/admin/payroll").param("period", "2026-12"), manager)).andExpect(status().isOk());
        mvc.perform(auth(get("/api/admin/staff"), manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].role").value("MANAGER"));
    }

    @Test
    void deactivatedOperatorIsLockedOutAtOnce() throws Exception {
        String manager = login(MANAGER_EMAIL, MANAGER_PASSWORD);
        String[] op = addOperator(manager);
        String operator = login(op[0], op[1]);
        mvc.perform(auth(get("/api/admin/workers"), operator)).andExpect(status().isOk());

        String body = mvc.perform(auth(get("/api/admin/staff"), manager)).andReturn().getResponse().getContentAsString();
        Number opId = ((net.minidev.json.JSONArray) JsonPath.read(body, "$[?(@.email == '" + op[0] + "')].id"))
                .stream().map(Number.class::cast).findFirst().orElseThrow();

        mvc.perform(auth(post("/api/admin/staff/" + opId + "/deactivate"), manager))
                .andExpect(jsonPath("$.active").value(false));

        // The token they already hold stops working, and they cannot sign in again.
        mvc.perform(auth(get("/api/admin/workers"), operator)).andExpect(status().isUnauthorized());
        mvc.perform(json(post("/api/auth/login"), null, "{\"email\":\"" + op[0] + "\",\"password\":\"" + op[1] + "\"}"))
                .andExpect(status().isUnauthorized());

        mvc.perform(auth(post("/api/admin/staff/" + opId + "/activate"), manager))
                .andExpect(jsonPath("$.active").value(true));
        login(op[0], op[1]);
    }

    @Test
    void operatorReplacesTheTemporaryPassword() throws Exception {
        String manager = login(MANAGER_EMAIL, MANAGER_PASSWORD);
        String[] op = addOperator(manager);
        verify(mailer).send(including(op[0]), eq("You have been added to Amana operations"), emailWith(op[1]));
        String operator = login(op[0], op[1]);

        mvc.perform(json(post("/api/auth/password"), operator,
                        "{\"currentPassword\":\"wrong-one\",\"newPassword\":\"a-new-password\"}"))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(json(post("/api/auth/password"), operator,
                        "{\"currentPassword\":\"" + op[1] + "\",\"newPassword\":\"a-new-password\"}"))
                .andExpect(status().isNoContent());
        login(op[0], "a-new-password");
    }
}
