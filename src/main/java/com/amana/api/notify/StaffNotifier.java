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
        StringBuilder body = new StringBuilder()
                .append("A new request needs a follow-up.\n\n")
                .append("Contact by: ").append(byPhone ? "phone call" : "email").append('\n')
                .append("Employer: ").append(e.getFullName());
        if (StringUtils.hasText(e.getBusinessName())) body.append(" (").append(e.getBusinessName()).append(')');
        body.append("\nEmail: ").append(e.getEmail())
                .append("\nPhone: ").append(e.getPhone() == null ? "not given" : e.getPhone())
                .append("\n\nJob: ").append(r.getJobType().label())
                .append("\nArea: ").append(r.getArea())
                .append("\nDays: ").append(r.getSchedule())
                .append("\nPlan: ").append(r.getPlan().title());
        if (StringUtils.hasText(r.getDetails())) body.append("\nDetails: ").append(r.getDetails());
        if (StringUtils.hasText(r.getVoiceNoteUrl())) body.append("\nVoice note: ").append(r.getVoiceNoteUrl());
        body.append("\n\n").append(byPhone
                        ? "Call the employer, then record the follow-up on the request:\n"
                        : "Reply to the employer by email, then record the follow-up on the request:\n")
                .append(mailer.link("/admin/requests"));

        String subject = "New request #" + r.getId() + ": " + r.getJobType().label() + " in " + r.getArea()
                + (byPhone ? " (call)" : " (email)");
        try {
            mailer.send(staffEmails(), subject, body.toString());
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
        StringBuilder body = new StringBuilder()
                .append("Someone wants to work with Amana. Nothing has been saved yet.\n\n")
                .append("Name: ").append(req.fullName().trim())
                .append("\nPhone: ").append(phone)
                .append("\nJob: ").append(req.jobType().label())
                .append("\nArea: ").append(req.area().trim());
        if (StringUtils.hasText(req.email())) body.append("\nEmail: ").append(req.email().trim());
        if (req.preferredLanguage() != null) body.append("\nLanguage: ").append(req.preferredLanguage().label());
        if (req.yearsExperience() != null) body.append("\nYears of experience: ").append(req.yearsExperience());
        if (StringUtils.hasText(req.message())) body.append("\nMessage: ").append(req.message().trim());
        if (StringUtils.hasText(req.voiceNoteUrl())) body.append("\nVoice note: ").append(req.voiceNoteUrl());
        body.append("\n\nContact them in their language. When they are ready for checks, register them in operations:\n")
                .append(mailer.link("/admin/workers/new"));

        String subject = "Worker interest: " + req.fullName().trim() + ", " + req.jobType().label() + " in "
                + req.area().trim();
        try {
            mailer.send(to, subject, body.toString());
        } catch (MailException ex) {
            log.error("Could not email staff about worker interest from {}", phone, ex);
            throw new ServiceUnavailableException(
                    "We could not send your details just now. Please try again in a few minutes.");
        }
    }
}
