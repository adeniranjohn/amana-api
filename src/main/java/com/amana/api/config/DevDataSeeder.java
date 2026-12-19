package com.amana.api.config;

import java.time.LocalDate;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.amana.api.worker.CheckStatus;
import com.amana.api.worker.CheckType;
import com.amana.api.worker.JobType;
import com.amana.api.worker.SpokenLanguage;
import com.amana.api.worker.VerificationCheck;
import com.amana.api.worker.Worker;
import com.amana.api.worker.WorkerRepository;
import com.amana.api.worker.WorkerStatus;

import static com.amana.api.worker.SpokenLanguage.*;

/** Sample listed workers for local development, so the frontend has something to show. */
@Component
@Profile("dev")
@Order(2)
public class DevDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final WorkerRepository workers;

    public DevDataSeeder(WorkerRepository workers) {
        this.workers = workers;
    }

    private record Sample(String name, String phone, JobType job, String area, int years, long rate,
                          List<SpokenLanguage> langs, boolean trained) {}

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (workers.count() > 0) {
            return;
        }
        List<Sample> samples = List.of(
                new Sample("Emeka Okafor", "+2348030000001", JobType.DRIVER, "Lekki", 8, 120_000, List.of(ENGLISH, IGBO, PIDGIN), true),
                new Sample("Aisha Bello", "+2348030000002", JobType.NANNY, "Ikeja", 5, 90_000, List.of(ENGLISH, HAUSA), true),
                new Sample("Funmilayo Adeyemi", "+2348030000003", JobType.COOK, "Yaba", 12, 110_000, List.of(ENGLISH, YORUBA), false),
                new Sample("Grace Etim", "+2348030000004", JobType.HOUSE_HELP, "Ajah", 3, 70_000, List.of(ENGLISH, PIDGIN), true),
                new Sample("Musa Ibrahim", "+2348030000005", JobType.GUARD, "Victoria Island", 10, 85_000, List.of(HAUSA, PIDGIN, ENGLISH), false),
                new Sample("Chioma Nwosu", "+2348030000006", JobType.CLEANER, "Surulere", 4, 65_000, List.of(ENGLISH, IGBO), true));

        LocalDate base = LocalDate.now().minusDays(30);
        for (Sample s : samples) {
            Worker w = new Worker();
            w.setFullName(s.name());
            w.setPhone(s.phone());
            w.setJobType(s.job());
            w.setArea(s.area());
            w.setYearsExperience(s.years());
            w.setMonthlyRate(s.rate());
            w.getLanguages().addAll(s.langs());
            w.setPreferredLanguage(s.langs().getFirst());
            w.setBio(s.years() + " years as a " + s.job().label().toLowerCase() + " in Lagos.");
            int day = 0;
            for (CheckType t : CheckType.values()) {
                VerificationCheck c = w.checkOrCreate(t);
                boolean pass = t != CheckType.TRAINING || s.trained();
                c.setStatus(pass ? CheckStatus.PASSED : CheckStatus.PENDING);
                c.setCompletedOn(pass ? base.plusDays(day += 3) : null);
                c.setCheckedBy("Seed data");
            }
            w.setStatus(WorkerStatus.LISTED);
            workers.save(w);
        }
        log.info("Seeded {} sample workers", samples.size());
    }
}
