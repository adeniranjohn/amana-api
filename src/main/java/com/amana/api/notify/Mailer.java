package com.amana.api.notify;

import java.util.Collection;
import java.util.Properties;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.amana.api.config.AmanaProperties;

/**
 * Sends Amana emails over SMTP (amana.mail.*): HTML with the logo inline, plus a plain-text copy. Without a host, each email is written to the log
 * instead, so development works with no mail server.
 */
@Service
public class Mailer {

    private static final Logger log = LoggerFactory.getLogger(Mailer.class);

    /** The horizontal logo at 4x (512 by 128), shown at 128 by 32. */
    private static final ClassPathResource LOGO = new ClassPathResource("email/logo.png");

    private final AmanaProperties.Mail settings;
    private final JavaMailSenderImpl sender;

    public Mailer(AmanaProperties props) {
        this.settings = props.mail();
        this.sender = isConfigured(settings) ? smtp(settings) : null;
        if (sender == null) {
            log.warn("MAIL_HOST is not set: emails will be logged, not sent");
        }
    }

    public boolean sends() {
        return sender != null;
    }

    /**
     * Sends one email to all recipients.
     *
     * @throws MailException if the mail server refuses it or cannot be reached
     */
    public void send(Collection<String> to, String subject, Email email) {
        if (to.isEmpty()) {
            log.warn("Email '{}' has no recipients", subject);
            return;
        }
        if (sender == null) {
            log.info("Email (not sent, MAIL_HOST is empty)\nTo: {}\nSubject: {}\n\n{}", String.join(", ", to), subject,
                    email.text());
            return;
        }
        sender.send(mime -> {
            MimeMessageHelper m = new MimeMessageHelper(mime, MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED, "UTF-8");
            m.setFrom(settings.from());
            m.setTo(to.toArray(String[]::new));
            m.setSubject(subject);
            m.setText(email.text(), email.html());
            m.addInline(Email.LOGO_CID, LOGO, "image/png");
        });
    }

    /** A link into the frontend, e.g. {@code link("/admin/requests")}. */
    public String link(String path) {
        String base = settings == null || !StringUtils.hasText(settings.appUrl()) ? "" : settings.appUrl();
        return base.replaceAll("/+$", "") + path;
    }

    private static boolean isConfigured(AmanaProperties.Mail m) {
        return m != null && StringUtils.hasText(m.host());
    }

    private static JavaMailSenderImpl smtp(AmanaProperties.Mail m) {
        JavaMailSenderImpl s = new JavaMailSenderImpl();
        s.setHost(m.host());
        s.setPort(m.port());
        if (StringUtils.hasText(m.username())) {
            s.setUsername(m.username());
            s.setPassword(m.password());
        }
        Properties p = s.getJavaMailProperties();
        p.put("mail.smtp.auth", String.valueOf(StringUtils.hasText(m.username())));
        p.put("mail.smtp.starttls.enable", String.valueOf(m.starttls()));
        p.put("mail.smtp.connectiontimeout", "10000");
        p.put("mail.smtp.timeout", "10000");
        p.put("mail.smtp.writetimeout", "10000");
        return s;
    }
}
