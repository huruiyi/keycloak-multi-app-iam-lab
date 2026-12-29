package com.example.appb.service.registration;

import com.example.appb.mapper.RegistrationAttemptMapper;
import com.example.appb.service.registration.RegistrationCoordinator.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

@Repository
public class MybatisRegistrationStore implements Store {
    private final RegistrationAttemptMapper mapper;
    private final TransactionTemplate tx;

    public MybatisRegistrationStore(RegistrationAttemptMapper mapper, PlatformTransactionManager manager) {
        this.mapper = mapper;
        this.tx = new TransactionTemplate(manager);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        tx.setTimeout(90);
    }

    @Override public void begin(Attempt a) {
        try {
            tx.executeWithoutResult(status -> {
                if (mapper.countExisting(a.username(), a.email()) > 0) throw new Conflict();
                if (mapper.insertAttempt(a.id().toString(), a.ownershipToken().toString(), a.owner(),
                        a.target(), a.username(), a.email()) != 1) {
                    throw new IllegalStateException("Unexpected journal insert count");
                }
            });
        } catch (DuplicateKeyException e) {
            throw new Conflict();
        }
    }

    @Override public <T> T locked(UUID id, Function<Locked, T> action) {
        return tx.execute(status -> {
            Map<String,Object> row = mapper.lockAttempt(id.toString());
            if (row == null) throw new IllegalStateException("Registration attempt missing");
            Attempt a = fromRow(id, row);
            return action.apply(new Locked() {
                private Attempt current = a;
                @Override public Attempt attempt() { return current; }
                @Override public boolean linked(String remoteId) { return mapper.countLinked(remoteId) > 0; }
                @Override public boolean localMatches(String remoteId) {
                    return mapper.countMatching(remoteId, a.username(), a.email()) == 1;
                }
                @Override public boolean due() { return mapper.isDue(id.toString()); }
                @Override public void insertLocal(String remoteId, String passwordHash) {
                    if (mapper.insertLocal(a.username(), a.email(), passwordHash, remoteId) != 1) {
                        throw new IllegalStateException("Unexpected local insert count");
                    }
                }
                @Override public void observeReview(String finding, String verifiedRemoteId) {
                    if (mapper.recordReviewEvent(id.toString(), finding) < 0) throw new IllegalStateException("review event");
                    if (mapper.observeReview(id.toString(),finding,verifiedRemoteId)!=1)
                        throw new IllegalStateException("review observation update count");
                }
                @Override public Attempt move(State state, String remoteId, int retries, String error, long delay) {
                    if (mapper.move(id.toString(), state.name(), remoteId, retries, error, delay) != 1) {
                        throw new IllegalStateException("Unexpected journal update count");
                    }
                    current = new Attempt(id, a.ownershipToken(), a.owner(), a.target(), a.username(), a.email(),
                            state, remoteId, retries, error);
                    return current;
                }
            });
        });
    }

    private static Attempt fromRow(UUID id, Map<String,Object> row) {
        return new Attempt(id, UUID.fromString((String) row.get("ownership_token")),
                    (String) row.get("app_owner"), (String) row.get("keycloak_target"),
                    (String) row.get("username"), (String) row.get("email"),
                    State.valueOf((String) row.get("state")), (String) row.get("keycloak_user_id"),
                    ((Number) row.get("retry_count")).intValue(), (String) row.get("last_error"));
    }

    @Override public Attempt find(UUID id) {
        Map<String,Object> row=mapper.findAttempt(id.toString());
        return row == null ? null : fromRow(id,row);
    }

    @Override public List<UUID> reviewDue(String owner) {
        return tx.execute(status -> mapper.reviewDueIds(owner).stream().map(UUID::fromString).toList());
    }

    @Override public List<UUID> due(String owner) {
        return tx.execute(status -> mapper.dueIds(owner).stream().map(UUID::fromString).toList());
    }
}
