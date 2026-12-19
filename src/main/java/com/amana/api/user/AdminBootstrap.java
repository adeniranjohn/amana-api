package com.amana.api.user;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.amana.api.config.AmanaProperties;

/** Creates the first platform manager from amana.admin.* if that email has no account yet. */
@Component
@Order(1)
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AmanaProperties props;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrap(AmanaProperties props, UserRepository users, PasswordEncoder passwordEncoder) {
        this.props = props;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        AmanaProperties.Admin admin = props.admin();
        if (admin == null || !StringUtils.hasText(admin.email()) || !StringUtils.hasText(admin.password())) {
            return;
        }
        if (users.existsByEmailIgnoreCase(admin.email())) {
            return;
        }
        User user = new User();
        user.setEmail(admin.email().toLowerCase());
        user.setFullName(StringUtils.hasText(admin.fullName()) ? admin.fullName() : "Amana Manager");
        user.setPhone("-");
        user.setPasswordHash(passwordEncoder.encode(admin.password()));
        user.setRole(Role.MANAGER);
        users.save(user);
        log.info("Created platform manager account {}", user.getEmail());
    }
}
