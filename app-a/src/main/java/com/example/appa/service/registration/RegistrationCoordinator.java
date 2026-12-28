package com.example.appa.service.registration;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.Semaphore;

/**
 * Registration saga. All writes in a locked callback commit together; the
 * callback must return only after COMMIT. Never replay the create request.
 */
public final class RegistrationCoordinator {
    public enum State {
        RESERVED, CREATING, COMPENSATING, LOCAL_COMMITTED, COMPLETED, COMPENSATED, REJECTED, REVIEW_REQUIRED
    }

    public record Attempt(UUID id, UUID ownershipToken, String owner, String target, String username, String email,
                          State state, String remoteId, int retries, String error) {
        public String marker() { return owner + ":" + ownershipToken; }
    }

    public record RemoteUser(String id, String username, String email, String marker, Boolean enabled) {}

    public interface Remote {
        String target();
        default void checkReady() {}
        String createDisabled(Attempt attempt, String password);
        List<RemoteUser> findExact(String username);
        RemoteUser get(String id); // null only for a confirmed 404
        void delete(String id);
        void enable(String id);
        default void enableOwned(RemoteUser expected) { enable(expected.id()); }
    }

    public interface Store {
        void begin(Attempt attempt); // committed before ANY remote write
        Attempt find(UUID id); // side-effect-free durable lookup, null only if absent
        <T> T locked(UUID id, Function<Locked, T> action);
        List<UUID> due(String owner);
        List<UUID> reviewDue(String owner);
    }

    public interface Locked {
        Attempt attempt();
        boolean linked(String remoteId);
        boolean localMatches(String remoteId);
        boolean due();
        void insertLocal(String remoteId, String passwordHash);
        Attempt move(State state, String remoteId, int retries, String error, long delaySeconds);
        void observeReview(String finding, String verifiedRemoteId);
    }

    /** Only throw when the adapter can prove that no create request was dispatched. */
    public static final class NotDispatched extends RuntimeException {
        public NotDispatched() { super("CREATE_NOT_DISPATCHED"); }
    }

    public static final class Conflict extends RuntimeException {
        public Conflict() { super("用户名或邮箱已存在，请使用其他用户名和邮箱"); }
    }

    public static final class RegistrationFailure extends RuntimeException {
        public RegistrationFailure(String message) { super(message); }
    }

    private static final int MAX_RETRIES = 6;
    private final Store store;
    private final Remote remote;
    private final String owner;
    private final boolean exclusiveRemoteWrites;
    private final Semaphore registrations;

    public RegistrationCoordinator(Store store, Remote remote, String owner) {
        this(store, remote, owner, false);
    }

    /** Enable destructive/repeated writes only when external write isolation is enforced. */
    public RegistrationCoordinator(Store store, Remote remote, String owner, boolean exclusiveRemoteWrites) {
        this(store, remote, owner, exclusiveRemoteWrites, 4);
    }

    public RegistrationCoordinator(Store store, Remote remote, String owner, boolean exclusiveRemoteWrites, int maxConcurrent) {
        if (maxConcurrent < 1) throw new IllegalArgumentException("registration concurrency must be positive");
        this.registrations = new Semaphore(maxConcurrent);
        this.store = Objects.requireNonNull(store);
        this.remote = Objects.requireNonNull(remote);
        this.owner = Objects.requireNonNull(owner);
        this.exclusiveRemoteWrites = exclusiveRemoteWrites;
    }

    public String register(String username, String email, String password, String passwordHash) {
        return register(UUID.randomUUID(), username, email, password, passwordHash);
    }

    /** Request ID must be scoped to the caller by the web layer. Never replay POST. */
    public String register(UUID id, String username, String email, String password, String passwordHash) {
        if (!registrations.tryAcquire()) throw new RegistrationFailure("注册服务繁忙，请稍后再试");
        try { return registerInternal(id, username, email, password, passwordHash); }
        finally { registrations.release(); }
    }

    private String registerInternal(UUID id, String username, String email, String password, String passwordHash) {
        Objects.requireNonNull(id);
        Attempt existing;
        try { existing = store.find(id); } catch (RuntimeException e) { throw pending(id); }
        if (existing != null) return repeat(existing, username, email);
        try { remote.checkReady(); } catch (RuntimeException e) {
            throw new RegistrationFailure("注册暂不可用，请联系管理员检查注册配置");
        }
        Attempt intent = new Attempt(id, UUID.randomUUID(), owner, remote.target(), username, email,
                State.RESERVED, null, 0, null);
        // Do not call Keycloak if journal commit failed (including unknown outcome).
        try {
            store.begin(intent);
        } catch (Conflict conflict) {
            try { existing = store.find(id); } catch (RuntimeException e) { throw pending(id); }
            if (existing != null) return repeat(existing, username, email);
            throw conflict;
        } catch (RuntimeException unknown) {
            // This caller never proceeds to dispatch. RESERVED recovery may release
            // the intent; if this transaction didn't commit there is nothing to do.
            throw pending(id);
        }
        try {
            store.locked(id, tx -> {
                Attempt a = tx.attempt();
                if (a.state() != State.RESERVED || !sameTarget(a)
                        || !intent.ownershipToken().equals(a.ownershipToken())) throw pending(id);
                return tx.move(State.CREATING, null, 0, null, 300);
            });
        } catch (RuntimeException unknown) {
            // No POST was sent by this caller. Do not start it after a lost dispatch COMMIT.
            try {
                store.locked(id, tx -> {
                    Attempt a = tx.attempt();
                    if (intent.ownershipToken().equals(a.ownershipToken())
                            && (a.state() == State.RESERVED || a.state() == State.CREATING))
                        return tx.move(State.COMPENSATED, null, 0, "NO_POST_DISPATCHED", 0);
                    return a;
                });
            } catch (RuntimeException unavailable) { /* durable recovery */ }
            throw pending(id);
        }
        try {
            store.locked(id, tx -> {
                Attempt a = tx.attempt();
                if (a.state() != State.CREATING || a.retries() != 0 || !sameTarget(a)
                        || !intent.ownershipToken().equals(a.ownershipToken())) {
                    throw new IllegalStateException("Registration no longer eligible for create");
                }
                String remoteId;
                try {
                    remoteId = remote.createDisabled(a, password);
                } catch (NotDispatched safe) {
                    return tx.move(State.COMPENSATED, null, 0, "NO_POST_DISPATCHED", 0);
                } catch (Conflict conflict) {
                    // A definitive 409 never grants ownership. Do not look up/delete its winner.
                    return tx.move(State.REJECTED, null, 0, "REMOTE_CONFLICT", 0);
                }
                RemoteUser user = remote.get(remoteId);
                if (!owned(a, user) || !Boolean.FALSE.equals(user.enabled())
                        || !remoteId.equals(user.id()) || remoteId.length() > 36) {
                    return tx.move(State.REVIEW_REQUIRED, remoteId, 0, "CREATE_OWNERSHIP_UNPROVEN", 0);
                }
                tx.insertLocal(remoteId, passwordHash);
                // Atomic with users INSERT, including errors thrown by COMMIT itself.
                return tx.move(State.LOCAL_COMMITTED, remoteId, 0, null, 0);
            });
        } catch (RuntimeException failure) {
            // May be an ambiguous COMMIT, not necessarily a rollback.
            // Re-read the durable journal with a fresh transaction/row lock below.
        }

        Attempt result;
        try {
            result = reconcile(id);
        } catch (RuntimeException unavailable) {
            throw pending(id);
        }
        return result(result);
    }

    private String repeat(Attempt existing, String username, String email) {
        if (!sameTarget(existing) || !existing.username().equals(username) || !existing.email().equals(email))
            throw new Conflict();
        return result(existing);
    }

    public String status(UUID id) {
        Attempt a = store.find(id);
        return a == null || !owner.equals(a.owner()) ? "NOT_FOUND" : a.state().name();
    }

    private String result(Attempt result) {
        return switch (result.state()) {
            case COMPLETED -> result.remoteId();
            case REJECTED -> throw new Conflict();
            case COMPENSATED -> throw new RegistrationFailure("注册失败，已安全撤销本次创建，请重试");
            default -> throw pending(result.id());
        };
    }

    private RegistrationFailure pending(UUID id) {
        return new RegistrationFailure("注册尚未确认，请勿重复提交；请联系管理员查询处理编号 " + id);
    }

    public List<UUID> due() { return store.due(owner); }
    public List<UUID> reviewDue() { return store.reviewDue(owner); }

    /** Low-frequency read-only remote reconciliation. Never creates, enables or deletes. */
    public String inspectReview(UUID id) {
        return store.locked(id, tx -> {
            Attempt a = tx.attempt();
            if (a.state()!=State.REVIEW_REQUIRED) return "NOT_IN_REVIEW";
            if (!sameTarget(a)) { tx.observeReview("TARGET_MISMATCH",null);return "TARGET_MISMATCH"; }
            String finding;
            String verifiedId=null;
            try {
                var matches=remote.findExact(a.username()).stream().filter(u->owned(a,u)).toList();
                if (matches.size()!=1) finding=matches.isEmpty()?"NO_OWNED_MATCH":"MULTIPLE_OWNED_MATCHES";
                else {
                    RemoteUser u=matches.get(0);
                    if (a.remoteId()!=null && !a.remoteId().equals(u.id())) finding="REMOTE_ID_MISMATCH";
                    else {
                        verifiedId=u.id();
                        finding=tx.linked(u.id())?"OWNED_LOCAL_LINK":Boolean.FALSE.equals(u.enabled())
                                ?"OWNED_DISABLED_UNLINKED":"OWNED_NOT_DISABLED_UNLINKED";
                    }
                }
            } catch(RuntimeException ex) { finding="LOOKUP_FAILED"; }
            tx.observeReview(finding,verifiedId);
            return finding;
        });
    }

    public Attempt reconcile(UUID id) {
        return reconcile(id, false);
    }

    public Attempt reconcileDue(UUID id) {
        return reconcile(id, true);
    }

    private Attempt reconcile(UUID id, boolean dueOnly) {
        // Persist the discovered ID before the first DELETE. A lost DELETE response
        // can then be retried by ID and confirmed via 404, even after a restart.
        AtomicBoolean activationPrepared = new AtomicBoolean();
        Attempt first = store.locked(id, tx -> !dueOnly || tx.due()
                ? reconcileLocked(tx, activationPrepared) : tx.attempt());
        if (activationPrepared.get()) {
            // The dispatch marker has committed before the first remote enable. Only
            // the caller that prepared it may perform the first write.
            return store.locked(id, tx -> tx.attempt().state() == State.LOCAL_COMMITTED
                    && "ENABLE_DISPATCHED".equals(tx.attempt().error())
                    && sameTarget(tx.attempt()) ? activate(tx, true, new AtomicBoolean()) : tx.attempt());
        }
        if (first.state() == State.COMPENSATING && first.retries() == 0) {
            return store.locked(id, tx -> !dueOnly || tx.due()
                    ? reconcileLocked(tx, new AtomicBoolean()) : tx.attempt());
        }
        return first;
    }

    private Attempt reconcileLocked(Locked tx, AtomicBoolean activationPrepared) {
        Attempt a = tx.attempt();
        if (a.state() == State.RESERVED && sameTarget(a))
            return tx.move(State.COMPENSATED, null, 0, "NO_POST_DISPATCHED", 0);
        if (a.state() != State.RESERVED && a.state() != State.CREATING && a.state() != State.COMPENSATING
                && a.state() != State.LOCAL_COMMITTED) return a;
        if (!sameTarget(a)) return review(tx, "TARGET_MISMATCH");

        return switch (a.state()) {
            case CREATING -> discover(tx);
            case COMPENSATING -> compensate(tx);
            case LOCAL_COMMITTED -> activate(tx, false, activationPrepared);
            default -> a;
        };
    }

    private Attempt discover(Locked tx) {
        Attempt a = tx.attempt();
        List<RemoteUser> matches;
        try {
            matches = remote.findExact(a.username());
        } catch (RuntimeException failure) {
            return retry(tx, "CREATE_LOOKUP_FAILED");
        }
        List<RemoteUser> owned = matches.stream().filter(u -> owned(a, u)).toList();
        if (owned.size() != 1) {
            // No match is NOT proof that a timed-out POST will never complete.
            // Keep the durable reservation, then require manual reconciliation.
            return retry(tx, owned.isEmpty() ? "CREATE_OUTCOME_UNKNOWN" : "AMBIGUOUS_OWNERSHIP");
        }
        RemoteUser u = owned.get(0);
        if (!Boolean.FALSE.equals(u.enabled()) || tx.linked(u.id())) {
            return review(tx, "CREATE_ACCOUNT_NOT_SAFE_TO_DELETE");
        }
        return tx.move(State.COMPENSATING, u.id(), 0, null, 0);
    }

    private Attempt compensate(Locked tx) {
        Attempt a = tx.attempt();
        if (a.remoteId() == null || tx.linked(a.remoteId())) return review(tx, "LOCAL_LINK_EXISTS_OR_ID_MISSING");
        RemoteUser u;
        try {
            remote.checkReady();
            u = remote.get(a.remoteId());
        } catch (RuntimeException failure) {
            return retry(tx, a.error() != null && a.error().startsWith("MANUAL_CONFIRM_ONLY")
                    ? "MANUAL_CONFIRM_ONLY_LOOKUP_FAILED" : "DELETE_LOOKUP_FAILED");
        }
        if (u == null) return tx.move(State.COMPENSATED, a.remoteId(), 0, null, 0);
        if (!a.remoteId().equals(u.id()) || !owned(a, u) || !Boolean.FALSE.equals(u.enabled())) {
            return review(tx, "DELETE_OWNERSHIP_UNPROVEN");
        }
        if (!exclusiveRemoteWrites || (a.error() != null && a.error().startsWith("MANUAL_CONFIRM_ONLY")))
            return review(tx, "DELETE_REQUIRES_EXCLUSIVE_WRITES_OR_CONFIRMATION");
        try {
            remote.delete(u.id());
        } catch (RuntimeException failure) {
            return retry(tx, "DELETE_FAILED");
        }
        return tx.move(State.COMPENSATED, a.remoteId(), 0, null, 0);
    }

    private Attempt activate(Locked tx, boolean firstDispatch, AtomicBoolean prepared) {
        Attempt a = tx.attempt();
        // Never delete after local COMMIT, not even if enable fails.
        if (a.remoteId() == null || !tx.localMatches(a.remoteId())) return review(tx, "COMMITTED_LOCAL_LINK_MISSING");
        RemoteUser u;
        try {
            u = remote.get(a.remoteId());
        } catch (RuntimeException failure) {
            return retry(tx, a.error() != null && a.error().startsWith("ENABLE_DISPATCHED_MANUAL_CONFIRM_ONLY")
                    ? "ENABLE_DISPATCHED_MANUAL_CONFIRM_ONLY_LOOKUP_FAILED"
                    : a.error() != null && a.error().startsWith("ENABLE_DISPATCHED")
                    ? "ENABLE_DISPATCHED_LOOKUP_FAILED" : "ENABLE_LOOKUP_FAILED");
        }
        if (u == null || !a.remoteId().equals(u.id()) || !owned(a, u) || u.enabled() == null) {
            return review(tx, "ENABLE_OWNERSHIP_UNPROVEN");
        }
        if (!u.enabled()) {
            boolean dispatched = a.error() != null && a.error().startsWith("ENABLE_DISPATCHED");
            if (!firstDispatch) {
                if (a.error() != null && a.error().startsWith("ENABLE_DISPATCHED_MANUAL_CONFIRM_ONLY"))
                    return review(tx, "MANUAL_ENABLE_NOT_CONFIRMED");
                if (dispatched && !exclusiveRemoteWrites) {
                    // A successful but unacknowledged enable may have been followed by
                    // an external administrative disable. Never undo it by default.
                    if (!tx.due()) return a;
                    return review(tx, "ENABLE_OUTCOME_UNPROVEN");
                }
                prepared.set(true);
                return tx.move(State.LOCAL_COMMITTED, a.remoteId(), a.retries(),
                        "ENABLE_DISPATCHED", 120);
            }
            try {
                remote.checkReady();
                remote.enableOwned(u);
                RemoteUser confirmed = remote.get(u.id());
                if (!owned(a, confirmed) || !u.id().equals(confirmed.id())
                        || !Boolean.TRUE.equals(confirmed.enabled())) {
                    return retry(tx, "ENABLE_DISPATCHED_NOT_CONFIRMED");
                }
            } catch (RuntimeException failure) {
                return retry(tx, "ENABLE_DISPATCHED_FAILED");
            }
        }
        return tx.move(State.COMPLETED, a.remoteId(), 0, null, 0);
    }

    private Attempt review(Locked tx, String reason) {
        Attempt a = tx.attempt();
        return tx.move(State.REVIEW_REQUIRED, a.remoteId(), a.retries(),
                a.state() + ":" + reason, 0);
    }

    private Attempt retry(Locked tx, String reason) {
        Attempt a = tx.attempt();
        int retries = a.retries() + 1;
        if (retries >= MAX_RETRIES) {
            return tx.move(State.REVIEW_REQUIRED, a.remoteId(), retries, a.state() + ":" + reason, 0);
        }
        long delay = 30L << (retries - 1);
        long jitter = Math.floorMod(a.id().hashCode(), 11);
        return tx.move(a.state(), a.remoteId(), retries, reason, delay + jitter);
    }

    private boolean sameTarget(Attempt a) {
        return owner.equals(a.owner()) && remote.target().equals(a.target());
    }

    private static boolean owned(Attempt a, RemoteUser u) {
        return u != null && u.id() != null && !u.id().isBlank()
                && a.marker().equals(u.marker())
                && a.username().equalsIgnoreCase(u.username())
                && a.email().equalsIgnoreCase(u.email());
    }
}
