package demo.keycloak.ch08;

import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Profile("center & governance")
@EnableScheduling
class GovernanceJobs {
    private final GovernanceService service;

    GovernanceJobs(GovernanceService service) {
        this.service = service;
    }

    @Scheduled(fixedDelay = 3000)
    void checkDeadlines() {
        service.tick();
    }
}
