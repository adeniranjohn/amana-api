package com.amana.api.config;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.util.StringUtils;

/**
 * Lets DATABASE_URL be given the way Heroku (and most hosts) give it, {@code postgres://user:pass@host:5432/db},
 * as well as the JDBC form {@code jdbc:postgresql://host:5432/db}. The URI form becomes
 * spring.datasource.url, username and password, with SSL required unless the host is this machine
 * (Heroku Postgres refuses connections without SSL).
 *
 * <p>A JDBC_DATABASE_URL, which some Heroku buildpacks also set, still wins when present.
 */
public class DatabaseUrlEnvironment implements EnvironmentPostProcessor, Ordered {

    static final String SOURCE = "databaseUrlFromEnvironment";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment env, SpringApplication application) {
        if (StringUtils.hasText(env.getProperty("JDBC_DATABASE_URL"))) {
            return;
        }
        Map<String, Object> props = fromUri(env.getProperty("DATABASE_URL"));
        if (!props.isEmpty()) {
            env.getPropertySources().addFirst(new MapPropertySource(SOURCE, props));
        }
    }

    /** spring.datasource.* for a postgres:// URL; empty for anything else (a jdbc: URL is used as it is). */
    static Map<String, Object> fromUri(String url) {
        Map<String, Object> props = new HashMap<>();
        if (url == null || !(url.startsWith("postgres://") || url.startsWith("postgresql://"))) {
            return props;
        }
        URI uri = URI.create(url.trim());
        String host = uri.getHost();
        int port = uri.getPort() == -1 ? 5432 : uri.getPort();
        StringBuilder jdbc = new StringBuilder("jdbc:postgresql://").append(host).append(':').append(port)
                .append(uri.getRawPath());
        String query = uri.getRawQuery();
        boolean local = "localhost".equals(host) || "127.0.0.1".equals(host);
        if (!local && (query == null || !query.contains("sslmode"))) {
            query = query == null ? "sslmode=require" : query + "&sslmode=require";
        }
        if (query != null) jdbc.append('?').append(query);
        props.put("spring.datasource.url", jdbc.toString());

        String userInfo = uri.getRawUserInfo();
        if (userInfo != null) {
            String[] parts = userInfo.split(":", 2);
            props.put("spring.datasource.username", decode(parts[0]));
            if (parts.length > 1) props.put("spring.datasource.password", decode(parts[1]));
        }
        return props;
    }

    private static String decode(String s) {
        return URLDecoder.decode(s, StandardCharsets.UTF_8);
    }

    /** After the config files and .env are loaded, so DATABASE_URL from any of them is seen. */
    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
