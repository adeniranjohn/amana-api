package com.amana.api.staff;

import java.security.SecureRandom;
import java.util.EnumSet;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.amana.api.common.Errors.BusinessRuleException;
import com.amana.api.common.Errors.ConflictException;
import com.amana.api.common.Errors.NotFoundException;
import com.amana.api.notify.Email;
import com.amana.api.notify.Mailer;
import com.amana.api.security.CurrentUser;
import com.amana.api.staff.StaffDtos.OperatorCreate;
import com.amana.api.staff.StaffDtos.OperatorCreated;
import com.amana.api.staff.StaffDtos.StaffView;
import com.amana.api.user.Role;
import com.amana.api.user.User;
import com.amana.api.user.UserRepository;

/** Platform managers add operators, and deactivate them when they leave. */
@Service
public class StaffService {

    private static final Logger log = LoggerFactory.getLogger(StaffService.class);
    /** No 0/O or 1/l/I, so a password read aloud or copied by hand comes out right. */
    private static final String PASSWORD_CHARS = "ABCDEFGHJKMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Mailer mailer;
    private final CurrentUser currentUser;

    public StaffService(UserRepository users, PasswordEncoder passwordEncoder, Mailer mailer, CurrentUser currentUser) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.mailer = mailer;
        this.currentUser = currentUser;
    }

    /** Managers first, then operators, by name. */
    @Transactional(readOnly = true)
    public List<StaffView> list() {
        return users.findByRoleInOrderByRoleAscFullNameAsc(EnumSet.of(Role.OPERATOR, Role.MANAGER)).stream()
                .map(StaffView::from).toList();
    }

    /**
     * Creates the operator with a temporary password and emails it to them. The account also works with
     * Google sign-in for the same address.
     */
    @Transactional
    public OperatorCreated addOperator(OperatorCreate req) {
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("This email already has an Amana account");
        }
        String password = temporaryPassword();
        User op = new User();
        op.setFullName(req.fullName().trim());
        op.setEmail(email);
        op.setPhone(StringUtils.hasText(req.phone()) ? req.phone().trim() : null);
        op.setPasswordHash(passwordEncoder.encode(password));
        op.setRole(Role.OPERATOR);
        users.save(op);

        String manager = users.findById(currentUser.id()).map(User::getFullName).orElse("A platform manager");
        boolean sent = false;
        try {
            mailer.send(List.of(email), "You have been added to Amana operations", Email
                    .titled("Welcome to Amana operations")
                    .preview(manager + " added you as an operator. Your temporary password is inside.")
                    .paragraph("Hello " + op.getFullName() + ",")
                    .paragraph(manager + " has added you to Amana as an operator. You will follow up employers' "
                            + "requests, register and check workers, arrange trial days and hires, and approve reviews.")
                    .fact("Sign in with", email)
                    .secret("Temporary password", password)
                    .callout("Change this password after you sign in",
                            "Go to Account, then Password. If this address is a Google account, you can use "
                                    + "\"Sign in with Google\" instead.")
                    .button("Sign in to Amana", mailer.link("/signin"))
                    .footer("You get this email because a platform manager added you to Amana. If you did not "
                            + "expect it, you can ignore it."));
            sent = mailer.sends();
        } catch (MailException ex) {
            log.error("Could not email the new operator {}", email, ex);
        }
        return new OperatorCreated(StaffView.from(op), password, sent);
    }

    @Transactional
    public StaffView setActive(Long id, boolean active) {
        User u = users.findById(id).filter(x -> x.getRole().isStaff())
                .orElseThrow(() -> new NotFoundException("Staff member", id));
        if (u.getRole() != Role.OPERATOR) {
            throw new BusinessRuleException("Only operators can be deactivated here");
        }
        u.setActive(active);
        return StaffView.from(u);
    }

    private static String temporaryPassword() {
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            sb.append(PASSWORD_CHARS.charAt(RANDOM.nextInt(PASSWORD_CHARS.length())));
        }
        return sb.toString();
    }
}
