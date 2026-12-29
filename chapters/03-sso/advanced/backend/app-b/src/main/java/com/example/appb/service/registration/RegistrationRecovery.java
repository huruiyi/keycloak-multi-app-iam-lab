package com.example.appb.service.registration;

import com.example.appb.service.KeycloakService;
import com.example.appb.mapper.RegistrationAttemptMapper;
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
    private final RegistrationAttemptMapper mapper;
    private final ExecutorService workers = Executors.newFixedThreadPool(2);

    public RegistrationRecovery(RegistrationCoordinator coordinator, RegistrationAttemptMapper mapper) {
        this.coordinator = coordinator;
        this.mapper = mapper;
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

    @Scheduled(fixedDelayString = "${registration.review-delay-ms:300000}",
               initialDelayString = "${registration.review-initial-delay-ms:300000}")
    public void inspectReview() {
        try {
            for (UUID id : coordinator.reviewDue()) {
                try {
                    String finding=coordinator.inspectReview(id);
                    log.warn("Registration review observation: attempt={}, finding={}", id, finding);
                } catch(RuntimeException ex) {
                    log.warn("Registration review observation failed: attempt={}, errorType={}", id, ex.getClass().getSimpleName());
                }
            }
            // Structured, credential-free gauges available to any log/SQL collector.
            for (var entry : mapper.stateCounts("app-b")) {
                String state=String.valueOf(entry.get("state"));
                long total=((Number)entry.get("total")).longValue();
                long age=((Number)entry.get("oldest_seconds")).longValue();
                if ("REVIEW_REQUIRED".equals(state) || age>=600)
                    log.warn("registration_backlog state={} total={} oldest_seconds={}", state,total,age);
                else log.info("registration_backlog state={} total={} oldest_seconds={}",state,total,age);
            }
        } catch(RuntimeException ex) { log.error("Registration review scan failed: {}",ex.getClass().getSimpleName()); }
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
