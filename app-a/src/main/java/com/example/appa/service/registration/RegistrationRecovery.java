package com.example.appa.service.registration;

import com.example.appa.service.KeycloakService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Configuration
@EnableScheduling
class RegistrationConfiguration {
    @Bean
    RegistrationCoordinator registrationCoordinator(MybatisRegistrationStore store, KeycloakService keycloak,
            @Value("${registration.exclusive-remote-writes:false}") boolean exclusive) {
        return new RegistrationCoordinator(store, keycloak, "app-a", exclusive);
    }
}

@Component
public class RegistrationRecovery {
    private static final Logger log = LoggerFactory.getLogger(RegistrationRecovery.class);
    private final RegistrationCoordinator coordinator;

    public RegistrationRecovery(RegistrationCoordinator coordinator) {
        this.coordinator = coordinator;
    }

    @Scheduled(fixedDelayString = "${registration.recovery-delay-ms:30000}",
               initialDelayString = "${registration.recovery-initial-delay-ms:30000}")
    public void run() {
        try {
            for (UUID id : coordinator.due()) {
                try {
                    var a = coordinator.reconcileDue(id);
                    if (a.state() == RegistrationCoordinator.State.REVIEW_REQUIRED) {
                        log.error("Registration manual review required: attempt={}, reason={}", id, a.error());
                    }
                } catch (RuntimeException ex) {
                    log.warn("Registration recovery failed: attempt={}, errorType={}", id, ex.getClass().getSimpleName());
                }
            }
        } catch (RuntimeException ex) {
            log.error("Registration recovery scan failed: {}", ex.getClass().getSimpleName());
        }
    }
}
