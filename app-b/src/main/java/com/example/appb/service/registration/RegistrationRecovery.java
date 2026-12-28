package com.example.appb.service.registration;

import com.example.appb.service.KeycloakService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import jakarta.annotation.PreDestroy;

@Configuration
@EnableScheduling
class RegistrationConfiguration {
    @Bean
    RegistrationCoordinator registrationCoordinator(MybatisRegistrationStore store, KeycloakService keycloak,
            @Value("${registration.exclusive-remote-writes:false}") boolean exclusive,
            @Value("${registration.max-concurrent:4}") int maxConcurrent) {
        return new RegistrationCoordinator(store, keycloak, "app-b", exclusive, maxConcurrent);
    }

}

@Component
public class RegistrationRecovery {
    private static final Logger log = LoggerFactory.getLogger(RegistrationRecovery.class);
    private final RegistrationCoordinator coordinator;
    private final ExecutorService workers = Executors.newFixedThreadPool(2);

    public RegistrationRecovery(RegistrationCoordinator coordinator) {
        this.coordinator = coordinator;
    }

    @Scheduled(fixedDelayString = "${registration.recovery-delay-ms:30000}",
               initialDelayString = "${registration.recovery-initial-delay-ms:30000}")
    public void run() {
        try {
            // The SQL scan atomically leases a bounded batch using SKIP LOCKED.
            // Per-attempt row locks and due rechecks remain the correctness fence.
            var jobs = coordinator.due().stream()
                    .map(id -> CompletableFuture.runAsync(() -> recover(id), workers)).toArray(CompletableFuture[]::new);
            CompletableFuture.allOf(jobs).join();
        } catch (RuntimeException ex) {
            log.error("Registration recovery scan failed: {}", ex.getClass().getSimpleName());
        }
    }

    private void recover(UUID id) {
        try {
            var a = coordinator.reconcileDue(id);
            if (a.state() == RegistrationCoordinator.State.REVIEW_REQUIRED)
                log.error("Registration manual review required: attempt={}, reason={}", id, a.error());
        } catch (RuntimeException ex) {
            log.warn("Registration recovery failed: attempt={}, errorType={}", id, ex.getClass().getSimpleName());
        }
    }

    @PreDestroy public void stop() { workers.shutdownNow(); }
}
