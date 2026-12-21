package com.amana.api.notify;

import java.util.EnumSet;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.util.StringUtils;

import com.amana.api.common.Errors.ServiceUnavailableException;
import com.amana.api.hiring.ContactPreference;
import com.amana.api.hiring.HireRequest;
import com.amana.api.hiring.HireRequestRepository;
import com.amana.api.hiring.HireRequestSubmitted;
import com.amana.api.user.Role;
import com.amana.api.user.User;
import com.amana.api.user.UserRepository;
import com.amana.api.worker.WorkerDtos.WorkerInterestRequest;

/** Emails every active operator and platform manager. */
@Service
public class StaffNotifier {

    private static final Logger log = LoggerFactory.getLogger(StaffNotifier.class);

    private final Mailer mailer;
    private final UserRepository users;
    private final HireRequestRepository requests;

    public StaffNotifier(Mailer mailer, UserRepository users, HireRequestRepository requests) {
        this.mailer = mailer;
        this.users = users;
        this.requests = requests;
    }

    private static final String STAFF_FOOTER =
            "You get this email because you are on the Amana operations team. Every operator and platform manager gets it.";

    /** A tel: link for a phone number as people type it, e.g. "0803 000 0123". */
    static String tel(String phone) {
        return StringUtils.hasText(phone) ? "tel:" + phone.replaceAll("[^0-9+]", "") : null;
    }

    public List<String> staffEmails() {
        return users.findByRoleInAndActiveTrue(EnumSet.of(Role.OPERATOR, Role.MANAGER)).stream()
                .map(User::getEmail).toList();
    }

    /**
     * A new employer request, sent once it is saved. Runs in the background: a slow or failing
     * mail server never holds up or undoes the employer's request. Operators also see it in operations.
     */
    @Async
    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onHireRequest(HireRequestSubmitted event) {
        HireRequest r = requests.findById(event.requestId()).orElse(null);
        if (r == null) {
            return;
        }
        User e = r.getEmployer();
        boolean byPhone = r.getContactPreference() == ContactPreference.PHONE;
        String job = r.getJobType().label();
        Email email = Email.titled(job + " in " + r.getArea())
                .preview(e.getFullName() + " wants a " + job.toLowerCase() + " in " + r.getArea() + ". "
                        + (byPhone ? "They asked for a phone call." : "They asked for an email."))
                .paragraph("Request #" + r.getId() + " from " + e.getFullName() + " needs a follow-up.")
                .callout(byPhone ? "Call the employer" : "Email the employer",
                        (byPhone
                                ? "They asked for a phone call."
                                : "They asked for an email. Reply to them at " + e.getEmail() + ".")
                                + " Afterwards, record the follow-up on the request so nobody contacts them twice.")
                .section("Employer")
                .fact("Name", e.getFullName())
                .fact("Business", e.getBusinessName())
                .fact("Email", e.getEmail(), "mailto:" + e.getEmail())
                .fact("Phone", e.getPhone() == null ? "Not given" : e.getPhone(), tel(e.getPhone()))
                .section("The job")
                .fact("Job", job)
                .fact("Area", r.getArea())
                .fact("Days", r.getSchedule())
                .fact("Plan", r.getPlan().title())
                .fact("Voice note", StringUtils.hasText(r.getVoiceNoteUrl()) ? "Listen" : null, r.getVoiceNoteUrl())
                .quote("Employer's notes", r.getDetails())
                .button("Open request #" + r.getId(), mailer.link("/admin/requests/" + r.getId()))
                .footer(STAFF_FOOTER);

        String subject = "New request #" + r.getId() + ": " + job + " in " + r.getArea()
                + (byPhone ? " (call)" : " (email)");
        try {
            mailer.send(staffEmails(), subject, email);
        } catch (MailException ex) {
            log.error("Could not email staff about request {}. It is still in operations.", r.getId(), ex);
        }
    }

    /**
     * A worker's interest. Nothing is saved, so the email is the only record: it is sent before the
     * worker gets an answer, and a failure is reported to them so they can try again.
     */
    public void workerInterest(WorkerInterestRequest req, String phone) {
        List<String> to = staffEmails();
        if (to.isEmpty()) {
            throw new ServiceUnavailableException("We cannot take new workers right now. Please try again later.");
        }
        String name = req.fullName().trim();
        String job = req.jobType().label();
        String language = req.preferredLanguage() == null ? null : req.preferredLanguage().label();
        String workerEmail = StringUtils.hasText(req.email()) ? req.email().trim() : null;
        Integer years = req.yearsExperience();
        Email email = Email.titled(name + " wants to work as a " + job.toLowerCase())
                .preview(name + " in " + req.area().trim() + " sent their details. Call them back"
                        + (language == null ? "." : " in " + language + "."))
                .paragraph("They sent their details from the Amana website. Nothing has been saved, so this email is "
                        + "the only record until someone registers them.")
                .callout(language == null ? "Call them back" : "Call them back in " + language,
                        "Talk about the checks and training. When they are ready for checks, register them in operations.")
                .fact("Name", name)
                .fact("Phone", phone, tel(phone))
                .fact("Email", workerEmail, workerEmail == null ? null : "mailto:" + workerEmail)
                .fact("Job", job)
                .fact("Area", req.area().trim())
                .fact("Language", language)
                .fact("Experience", years == null ? null : years == 1 ? "1 year" : years + " years")
                .fact("Voice note", StringUtils.hasText(req.voiceNoteUrl()) ? "Listen" : null, req.voiceNoteUrl())
                .quote("Their message", req.message())
                .button("Register " + name, mailer.link("/admin/workers/new"))
                .footer(STAFF_FOOTER);

        String subject = "Worker interest: " + name + ", " + job + " in " + req.area().trim();
        try {
            mailer.send(to, subject, email);
        } catch (MailException ex) {
            log.error("Could not email staff about worker interest from {}", phone, ex);
            throw new ServiceUnavailableException(
                    "We could not send your details just now. Please try again in a few minutes.");
        }
    }
}
