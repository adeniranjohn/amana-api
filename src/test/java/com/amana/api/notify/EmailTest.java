package com.amana.api.notify;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

class EmailTest {

    private static Email sample() {
        return Email.titled("Cook in Surulere")
                .preview("Ada wants a cook.")
                .paragraph("Request #12 from Ada <Obi> needs a follow-up.")
                .callout("Call the employer", "They asked for a phone call.")
                .section("Employer")
                .fact("Name", "Ada Obi")
                .fact("Business", null)
                .fact("Phone", "0803 000 0123", StaffNotifier.tel("0803 000 0123"))
                .quote("Employer's notes", "Line one\nLine two")
                .button("Open request #12", "http://localhost:5173/admin/requests/12");
    }

    @Test
    void htmlEscapesValuesAndShowsTheLogoAndButton() {
        String html = sample().html();
        assertThat(html).contains("cid:amana-logo")
                .contains("Ada &lt;Obi&gt;")
                .doesNotContain("Ada <Obi>")
                .contains("href=\"tel:08030000123\"")
                .contains("Line one<br>Line two")
                .contains("href=\"http://localhost:5173/admin/requests/12\"")
                .doesNotContain("Business");
    }

    @Test
    void plainTextKeepsEveryDetail() {
        assertThat(sample().text()).isEqualTo("""
                Cook in Surulere

                Request #12 from Ada <Obi> needs a follow-up.

                Call the employer. They asked for a phone call.

                Employer
                Name: Ada Obi
                Phone: 0803 000 0123

                Employer's notes:
                Line one
                Line two

                Open request #12: http://localhost:5173/admin/requests/12

                --
                Amana, Lagos. Checked domestic workers, paid trial days.
                """);
    }

    /** Writes the HTML to target/email-preview.html, with the logo file next to it, for a look in a browser. */
    @Test
    void writesAPreview() throws Exception {
        Path out = Path.of("target", "email-preview");
        Files.createDirectories(out);
        Files.copy(Path.of("src/main/resources/email/logo.png"), out.resolve("logo.png"),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        Files.writeString(out.resolve("sample.html"), sample().html().replace("cid:amana-logo", "logo.png"));
        Email welcome = Email.titled("Welcome to Amana operations")
                .paragraph("Hello Bola Ade,")
                .paragraph("Amana Admin has added you to Amana as an operator.")
                .fact("Sign in with", "bola@example.com")
                .secret("Temporary password", "k7PqR2mXw9Tz")
                .callout("Change this password after you sign in", "Go to Account, then Password.")
                .button("Sign in to Amana", "http://localhost:5173/signin");
        Files.writeString(out.resolve("welcome.html"), welcome.html().replace("cid:amana-logo", "logo.png"));
    }
}
