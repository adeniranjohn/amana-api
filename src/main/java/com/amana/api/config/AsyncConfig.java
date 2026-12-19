package com.amana.api.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** Lets emails to staff go out in the background (see StaffNotifier). */
@Configuration
@EnableAsync
public class AsyncConfig {
}
