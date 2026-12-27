package com.fixtura.backend.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

// Only runs when the application is started with the profile "demo". Without it, nothing is added.
@Component
@Profile("demo")
public class DemoDataRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataRunner.class);

    private final DemoDataService demoDataService;

    public DemoDataRunner(DemoDataService demoDataService) {
        this.demoDataService = demoDataService;
    }

    @Override
    public void run(String... args) {
        if (demoDataService.load()) {
            log.info("Demo data loaded. Log in as {}, {}, {} or {} with the password {}",
                    DemoDataService.ORGANIZER_EMAIL, DemoDataService.REFEREE_ONE_EMAIL,
                    DemoDataService.REFEREE_TWO_EMAIL, DemoDataService.MANAGER_EMAIL, DemoDataService.PASSWORD);
        } else {
            log.info("Demo data is already there. Nothing was changed.");
        }
    }
}
