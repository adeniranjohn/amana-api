package com.amana.api.notify;

import java.util.ArrayList;
import java.util.List;

import org.springframework.util.StringUtils;
import org.springframework.web.util.HtmlUtils;

/**
 * An Amana email, built once and rendered twice: as branded HTML (logo, heading, details, one button) and
 * as plain text for mail apps that do not show HTML. Blocks appear in the order they are added; empty
 * values are skipped, so callers can add optional details without checks.
 *
 * <p>The HTML uses tables and inline styles only, because that is what Gmail, Outlook and phone mail
 * apps all render the same way. The logo is attached inline as {@code cid:amana-logo} by {@link Mailer}.
 */
public final class Email {

    static final String LOGO_CID = "amana-logo";

    private static final String FONT = "Manrope,'Segoe UI',Roboto,Helvetica,Arial,sans-serif";
    private static final String INK = "#17213f";
    private static final String MUTED = "#555a70";
    private static final String INDIGO = "#243b8f";
    private static final String MARIGOLD = "#f2a900";
    private static final String MARIGOLD_SOFT = "#fdf0cc";
    private static final String SURFACE = "#faf6ef";
    private static final String LINE = "#ebe4d6";

    private sealed interface Block permits Paragraph, Callout, Section, Fact, Quote, Secret {
    }

    private record Paragraph(String text) implements Block {
    }

    private record Callout(String title, String text) implements Block {
    }

    private record Section(String title) implements Block {
    }

    private record Fact(String label, String value, String href) implements Block {
    }

    private record Quote(String label, String text) implements Block {
    }

    private record Secret(String label, String value) implements Block {
    }

    private final String heading;
    private String preview = "";
    private final List<Block> blocks = new ArrayList<>();
    private String buttonLabel;
    private String buttonUrl;
    private String footer = "Amana, Lagos. Checked domestic workers, paid trial days.";

    private Email(String heading) {
        this.heading = heading;
    }

    public static Email titled(String heading) {
        return new Email(heading);
    }

    /** The line mail apps show next to the subject in the inbox. */
    public Email preview(String text) {
        this.preview = text == null ? "" : text;
        return this;
    }

    public Email paragraph(String text) {
        if (StringUtils.hasText(text)) blocks.add(new Paragraph(text));
        return this;
    }

    /** The one thing the reader should do, in a marigold box. */
    public Email callout(String title, String text) {
        blocks.add(new Callout(title, text));
        return this;
    }

    /** A small heading over the facts that follow it. */
    public Email section(String title) {
        blocks.add(new Section(title));
        return this;
    }

    public Email fact(String label, Object value) {
        return fact(label, value, null);
    }

    /** A labelled value; {@code href} (mailto:, tel:, https:) makes the value a link. */
    public Email fact(String label, Object value, String href) {
        if (value != null && StringUtils.hasText(value.toString())) {
            blocks.add(new Fact(label, value.toString().trim(), href));
        }
        return this;
    }

    /** Someone's own words, such as an employer's notes or a worker's message. */
    public Email quote(String label, String text) {
        if (StringUtils.hasText(text)) blocks.add(new Quote(label, text.trim()));
        return this;
    }

    /** A value to type in exactly, such as a temporary password, set in a large monospace box. */
    public Email secret(String label, String value) {
        blocks.add(new Secret(label, value));
        return this;
    }

    public Email button(String label, String url) {
        this.buttonLabel = label;
        this.buttonUrl = url;
        return this;
    }

    public Email footer(String text) {
        this.footer = text;
        return this;
    }

    public String heading() {
        return heading;
    }

    // ---------------------------------------------------------------- plain text

    public String text() {
        StringBuilder t = new StringBuilder(heading).append("\n\n");
        Block previous = null;
        for (Block b : blocks) {
            // facts stay together under their section title; every other block gets a blank line before it
            boolean sameGroup = b instanceof Fact && (previous instanceof Fact || previous instanceof Section);
            if (!sameGroup && previous != null) t.append('\n');
            switch (b) {
                case Paragraph p -> t.append(p.text()).append('\n');
                case Callout c -> t.append(c.title()).append(". ").append(c.text()).append('\n');
                case Section s -> t.append(s.title()).append('\n');
                case Fact f -> t.append(f.label()).append(": ").append(f.value()).append('\n');
                case Quote q -> t.append(q.label()).append(":\n").append(q.text()).append('\n');
                case Secret s -> t.append(s.label()).append(": ").append(s.value()).append('\n');
            }
            previous = b;
        }
        if (buttonUrl != null) t.append('\n').append(buttonLabel).append(": ").append(buttonUrl).append('\n');
        if (StringUtils.hasText(footer)) t.append("\n--\n").append(footer).append('\n');
        return t.toString();
    }

    // ---------------------------------------------------------------- HTML

    public String html() {
        StringBuilder body = new StringBuilder();
        int i = 0;
        while (i < blocks.size()) {
            Block b = blocks.get(i);
            if (b instanceof Fact) {
                List<Fact> run = new ArrayList<>();
                while (i < blocks.size() && blocks.get(i) instanceof Fact f) {
                    run.add(f);
                    i++;
                }
                body.append(facts(run));
                continue;
            }
            body.append(switch (b) {
                case Paragraph p -> "<p style=\"margin:0 0 16px;font-size:15px;line-height:24px;color:" + INK + ";\">"
                        + multiline(p.text()) + "</p>";
                case Callout c -> "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" "
                        + "style=\"margin:0 0 24px;border-collapse:separate;\"><tr>"
                        + "<td style=\"background:" + MARIGOLD_SOFT + ";border-left:4px solid " + MARIGOLD
                        + ";border-radius:6px;padding:14px 16px;\">"
                        + "<p style=\"margin:0 0 4px;font-size:15px;line-height:22px;font-weight:700;color:" + INK + ";\">"
                        + esc(c.title()) + "</p>"
                        + "<p style=\"margin:0;font-size:14px;line-height:21px;color:" + INK + ";\">" + multiline(c.text())
                        + "</p></td></tr></table>";
                case Section s -> "<p style=\"margin:8px 0 6px;font-size:13px;line-height:18px;font-weight:700;color:"
                        + MUTED + ";\">" + esc(s.title()) + "</p>";
                case Quote q -> "<p style=\"margin:0 0 6px;font-size:13px;line-height:18px;font-weight:700;color:"
                        + MUTED + ";\">" + esc(q.label()) + "</p>"
                        + "<p style=\"margin:0 0 20px;padding:12px 16px;background:" + SURFACE + ";border-radius:6px;"
                        + "font-size:15px;line-height:23px;color:" + INK + ";\">" + multiline(q.text()) + "</p>";
                case Secret s -> "<p style=\"margin:0 0 6px;font-size:13px;line-height:18px;font-weight:700;color:"
                        + MUTED + ";\">" + esc(s.label()) + "</p>"
                        + "<p style=\"margin:0 0 20px;padding:12px 16px;background:" + SURFACE + ";border:1px solid "
                        + LINE + ";border-radius:6px;font-family:Consolas,'Courier New',monospace;font-size:20px;"
                        + "line-height:28px;letter-spacing:2px;color:" + INK + ";\">" + esc(s.value()) + "</p>";
                case Fact f -> throw new IllegalStateException(f.toString()); // handled above
            });
            i++;
        }
        if (buttonUrl != null) {
            body.append("<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" style=\"margin:12px 0 4px;\"><tr>")
                    .append("<td style=\"background:").append(INDIGO).append(";border-radius:8px;\">")
                    .append("<a href=\"").append(esc(buttonUrl)).append("\" style=\"display:inline-block;padding:13px 24px;")
                    .append("font-family:").append(FONT).append(";font-size:15px;line-height:20px;font-weight:700;")
                    .append("color:#ffffff;text-decoration:none;border-radius:8px;\">").append(esc(buttonLabel))
                    .append("</a></td></tr></table>");
        }

        return """
                <!DOCTYPE html>
                <html lang="en"><head><meta charset="utf-8">
                <meta name="viewport" content="width=device-width,initial-scale=1">
                <meta name="color-scheme" content="light only"><title>%s</title></head>
                <body style="margin:0;padding:0;background:%s;">
                <div style="display:none;max-height:0;overflow:hidden;opacity:0;color:%s;">%s</div>
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:%s;">
                <tr><td align="center" style="padding:32px 16px;">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:560px;font-family:%s;">
                <tr><td style="padding:0 4px 20px;">
                <img src="cid:%s" width="128" height="32" alt="Amana" style="display:block;border:0;width:128px;height:32px;">
                </td></tr>
                <tr><td style="background:#ffffff;border:1px solid %s;border-radius:12px;padding:32px 32px 28px;">
                <h1 style="margin:0 0 16px;font-size:22px;line-height:30px;font-weight:800;color:%s;">%s</h1>
                %s
                </td></tr>
                <tr><td style="padding:20px 4px 0;font-size:12px;line-height:18px;color:%s;">%s</td></tr>
                </table>
                </td></tr></table>
                </body></html>
                """.formatted(esc(heading), SURFACE, SURFACE, esc(preview), SURFACE, FONT, LOGO_CID, LINE, INK,
                esc(heading), body, MUTED, footer == null ? "" : multiline(footer));
    }

    private static String facts(List<Fact> facts) {
        StringBuilder t = new StringBuilder("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" "
                + "style=\"margin:0 0 20px;border-top:1px solid " + LINE + ";\">");
        for (Fact f : facts) {
            String value = esc(f.value());
            if (StringUtils.hasText(f.href())) {
                value = "<a href=\"" + esc(f.href()) + "\" style=\"color:" + INDIGO + ";text-decoration:underline;\">"
                        + value + "</a>";
            }
            t.append("<tr><td width=\"132\" valign=\"top\" style=\"padding:9px 12px 9px 0;border-bottom:1px solid ")
                    .append(LINE).append(";font-size:14px;line-height:21px;color:").append(MUTED).append(";\">")
                    .append(esc(f.label())).append("</td>")
                    .append("<td valign=\"top\" style=\"padding:9px 0;border-bottom:1px solid ").append(LINE)
                    .append(";font-size:14px;line-height:21px;font-weight:600;color:").append(INK).append(";\">")
                    .append(value).append("</td></tr>");
        }
        return t.append("</table>").toString();
    }

    private static String esc(String s) {
        return s == null ? "" : HtmlUtils.htmlEscape(s, "UTF-8");
    }

    private static String multiline(String s) {
        return esc(s).replace("\r\n", "\n").replace("\n", "<br>");
    }
}
