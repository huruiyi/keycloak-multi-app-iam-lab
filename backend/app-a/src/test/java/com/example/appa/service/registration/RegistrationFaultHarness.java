package com.example.appa.service.registration;

import com.example.appa.service.registration.RegistrationCoordinator.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Function;

/** Runs without Spring, Maven, networks or real user data. Models transaction commit/rollback. */
public final class RegistrationFaultHarness {
    static final String USER = "test_user", EMAIL = "test@example.invalid";
    static final String PW = "synthetic-only-password", HASH = "synthetic-hash";

    static final class MemoryStore implements Store {
        Map<UUID, Attempt> rows = new LinkedHashMap<>();
        Map<String, String> local = new HashMap<>();
        boolean failBegin, loseBeginAck, failInsert, failCommit, loseCommitAck, crashBeforeLocal;
        @Override public synchronized void begin(Attempt a) {
            if (rows.containsKey(a.id())) throw new Conflict();
            if (failBegin) throw new IllegalStateException("db offline");
            for (Attempt other : rows.values()) {
                if (Set.of(State.RESERVED, State.CREATING, State.COMPENSATING, State.LOCAL_COMMITTED, State.REVIEW_REQUIRED)
                        .contains(other.state()) && (other.username().equalsIgnoreCase(a.username())
                        || other.email().equalsIgnoreCase(a.email()))) throw new Conflict();
            }
            if (local.containsValue(a.username())) throw new Conflict();
            rows.put(a.id(), a);
            if (loseBeginAck) throw new IllegalStateException("begin ACK lost");
        }
        @Override public synchronized Attempt find(UUID id) { return rows.get(id); }
        @Override public synchronized <T> T locked(UUID id, Function<Locked,T> action) {
            Attempt before = rows.get(id);
            Map<String,String> snapshot = new HashMap<>(local);
            try {
                T result = action.apply(new Locked() {
                    @Override public Attempt attempt() { return rows.get(id); }
                    @Override public boolean linked(String id) { return local.containsKey(id); }
                    @Override public boolean localMatches(String id) { return USER.equals(local.get(id)); }
                    @Override public boolean due() { return true; }
                    @Override public void insertLocal(String id, String hash) {
                        check(HASH.equals(hash), "no cleartext local");
                        if (crashBeforeLocal) throw new AssertionError("simulated process stop");
                        if (failInsert) throw new IllegalStateException("insert failure");
                        local.put(id, USER);
                    }
                    @Override public void observeReview(String finding, String remoteId) {
                        Attempt a=attempt();
                        if (a.remoteId()==null && remoteId!=null) move(a.state(),remoteId,a.retries(),a.error(),300);
                    }
                    @Override public Attempt move(State state,String remoteId,int retries,String error,long delay) {
                        Attempt a = attempt();
                        Attempt next = new Attempt(id,a.ownershipToken(),a.owner(),a.target(),a.username(),a.email(),state,remoteId,retries,error);
                        rows.put(id,next); return next;
                    }
                });
                if (before.state() == State.CREATING && rows.get(id).state() == State.LOCAL_COMMITTED) {
                    if (failCommit) throw new IllegalStateException("deferred constraint at commit");
                    if (loseCommitAck) { loseCommitAck = false; throw new Committed(); }
                }
                return result;
            } catch (Committed e) {
                throw e;
            } catch (RuntimeException | Error e) {
                rows.put(id, before); local = snapshot; throw e;
            }
        }
        @Override public synchronized List<UUID> due(String owner) {
            return rows.values().stream().filter(a -> owner.equals(a.owner())).map(Attempt::id).toList();
        }
        @Override public synchronized List<UUID> reviewDue(String owner) {
            return rows.values().stream().filter(a->owner.equals(a.owner()) && a.state()==State.REVIEW_REQUIRED).map(Attempt::id).toList();
        }
        synchronized Attempt last() { return new ArrayList<>(rows.values()).get(rows.size()-1); }
    }

    static final class Committed extends RuntimeException {}
    static class FakeRemote implements Remote {
        Map<String,RemoteUser> users = new HashMap<>();
        int posts, deletes, enables;
        boolean timeoutBefore, timeoutAfter, failDelete, loseDeleteAck, failEnable, loseEnableAck, stripMarker, failLookup;
        String target = "test|realm";
        Attempt delayed;
        @Override public String target() { return target; }
        @Override public synchronized String createDisabled(Attempt a, String password) {
            posts++;
            check(PW.equals(password), "correct password passed to remote");
            if (users.values().stream().anyMatch(u -> u.username().equalsIgnoreCase(a.username())
                    || u.email().equalsIgnoreCase(a.email()))) throw new Conflict();
            if (timeoutBefore) { delayed=a; throw new IllegalStateException("timeout"); }
            String id = create(a);
            if (timeoutAfter) throw new IllegalStateException("timeout after create");
            return id;
        }
        synchronized String create(Attempt a) {
            String id = UUID.randomUUID().toString();
            users.put(id,new RemoteUser(id,a.username(),a.email(),stripMarker?null:a.marker(),false));
            return id;
        }
        @Override public synchronized List<RemoteUser> findExact(String name) {
            if (failLookup) throw new IllegalStateException("lookup unavailable");
            return users.values().stream().filter(u -> name.equalsIgnoreCase(u.username())).toList();
        }
        @Override public synchronized RemoteUser get(String id) { return users.get(id); }
        @Override public synchronized void delete(String id) {
            deletes++;
            if (failDelete) throw new IllegalStateException("delete unavailable");
            users.remove(id);
            if (loseDeleteAck) throw new IllegalStateException("delete ack lost");
        }
        @Override public synchronized void enable(String id) {
            enables++;
            if (failEnable) throw new IllegalStateException("enable unavailable");
            RemoteUser u=users.get(id);
            users.put(id,new RemoteUser(id,u.username(),u.email(),u.marker(),true));
            if (loseEnableAck) throw new IllegalStateException("enable ack lost");
        }
    }

    static class Rig {
        final MemoryStore s = new MemoryStore();
        final FakeRemote k = new FakeRemote();
        final RegistrationCoordinator c = new RegistrationCoordinator(s,k,"app-a", true);
        String register() { return c.register(USER,EMAIL,PW,HASH); }
        void fails() {
            try { register(); throw new AssertionError("expected failure"); }
            catch (RegistrationFailure | Conflict expected) {}
        }
        void state(State expected) { check(s.last().state()==expected,"expected "+expected+" got "+s.last()); }
        void recover() { c.reconcile(s.last().id()); }
        void clean() { state(State.COMPENSATED); check(s.local.isEmpty() && k.users.isEmpty(),"both absent"); }
    }

    static void check(boolean yes, String message) { if (!yes) throw new AssertionError(message); }
    static void run(String name,Runnable scenario) { scenario.run(); System.out.println("PASS "+name); }

    public static void main(String[] args) {
        run("normal-create-commit-enable", () -> {
            Rig r=new Rig(); String id=r.register(); r.state(State.COMPLETED);
            check(r.s.local.containsKey(id) && r.k.get(id).enabled() && r.k.posts==1,"both committed");
        });
        run("intent-write-failed-no-remote", () -> {
            Rig r=new Rig(); r.s.failBegin=true; r.fails(); check(r.k.posts==0,"no POST");
        });
        run("insert-failure", () -> { Rig r=new Rig(); r.s.failInsert=true; r.fails(); r.clean(); });
        run("commit-failure", () -> { Rig r=new Rig(); r.s.failCommit=true; r.fails(); r.clean(); });
        run("commit-ack-lost", () -> {
            Rig r=new Rig(); r.s.loseCommitAck=true; String id=r.register(); r.state(State.COMPLETED);
            check(r.k.get(id).enabled() && r.k.deletes==0,"commit not compensated");
        });
        run("create-timeout-after-remote-commit", () -> {
            Rig r=new Rig(); r.k.timeoutAfter=true; r.fails(); r.clean();
        });
        run("create-timeout-late-arrival", () -> {
            Rig r=new Rig(); r.k.timeoutBefore=true; r.fails(); r.state(State.CREATING);
            check(r.k.deletes==0,"absence not final"); r.k.create(r.k.delayed); r.recover(); r.clean();
        });
        run("create-timeout-unresolved-manual-review", () -> {
            Rig r=new Rig(); r.k.timeoutBefore=true; r.fails(); for(int i=0;i<5;i++)r.recover();
            r.state(State.REVIEW_REQUIRED); check(r.k.posts==1 && r.k.deletes==0,"no replay or blind delete");
        });
        run("conflict-existing-user-preserved", () -> {
            Rig r=new Rig(); r.k.users.put("old",new RemoteUser("old",USER,EMAIL,null,true)); r.fails();
            r.state(State.REJECTED); check(r.k.users.containsKey("old") && r.k.deletes==0,"existing untouched");
        });
        run("conflicting-email-existing-user-preserved", () -> {
            Rig r=new Rig(); r.k.users.put("old",new RemoteUser("old","different",EMAIL,null,true)); r.fails();
            r.state(State.REJECTED); check(r.k.users.containsKey("old") && r.k.deletes==0,"email winner preserved");
        });
        run("timeout-unowned-match-never-deleted", () -> {
            Rig r=new Rig(); r.k.timeoutBefore=true; r.fails();
            r.k.users.put("old",new RemoteUser("old",USER,EMAIL,"another-operation",false));
            for(int i=0;i<5;i++)r.recover(); r.state(State.REVIEW_REQUIRED);
            check(r.k.users.containsKey("old") && r.k.deletes==0,"username alone not proof");
        });
        run("unproven-marker-review-no-delete", () -> {
            Rig r=new Rig(); r.k.stripMarker=true; r.fails(); r.state(State.REVIEW_REQUIRED);
            check(r.k.deletes==0 && r.s.local.isEmpty(),"fail closed");
        });
        run("delete-retry", () -> {
            Rig r=new Rig(); r.s.failInsert=true; r.k.failDelete=true; r.fails(); r.state(State.COMPENSATING);
            check(!r.k.users.values().iterator().next().enabled(),"still disabled");
            r.k.failDelete=false; r.recover(); r.clean();
        });
        run("delete-ack-lost-idempotent", () -> {
            Rig r=new Rig(); r.s.failInsert=true; r.k.loseDeleteAck=true; r.fails();
            r.state(State.COMPENSATING); r.recover(); r.clean(); check(r.k.deletes==1,"no other deletion");
        });
        run("delete-fail-exhausted", () -> {
            Rig r=new Rig(); r.s.failInsert=true; r.k.failDelete=true; r.fails();
            for(int i=0;i<5;i++)r.recover(); r.state(State.REVIEW_REQUIRED);
            check(r.k.users.size()==1 && r.k.deletes==6,"bounded retries");
        });
        run("marker-changed-during-compensation", () -> {
            Rig r=new Rig(); r.s.failInsert=true; r.k.failDelete=true; r.fails();
            String id=r.s.last().remoteId(); r.k.users.put(id,new RemoteUser(id,USER,EMAIL,"other",false));
            r.k.failDelete=false; r.recover(); r.state(State.REVIEW_REQUIRED);
            check(r.k.users.containsKey(id) && r.k.deletes==1,"ownership rechecked");
        });
        run("local-link-appeared-no-delete", () -> {
            Rig r=new Rig(); r.s.failInsert=true; r.k.failDelete=true; r.fails();
            String id=r.s.last().remoteId(); r.s.local.put(id,USER); r.recover(); r.state(State.REVIEW_REQUIRED);
            check(r.k.users.containsKey(id) && r.k.deletes==1,"linked identity preserved");
        });
        run("enable-retry-no-compensation", () -> {
            Rig r=new Rig(); r.k.failEnable=true; r.fails(); r.state(State.LOCAL_COMMITTED);
            check(r.s.local.size()==1 && r.k.deletes==0,"local preserved");
            r.k.failEnable=false; r.recover(); r.state(State.COMPLETED);
        });
        run("enable-ack-lost", () -> {
            Rig r=new Rig(); r.k.loseEnableAck=true; r.fails(); r.state(State.LOCAL_COMMITTED);
            r.recover(); r.state(State.COMPLETED); check(r.k.enables==1 && r.k.deletes==0,"confirmed by read");
        });
        run("restart-before-local-insert", () -> {
            Rig r=new Rig(); r.s.crashBeforeLocal=true;
            try { r.register(); throw new IllegalStateException("expected crash"); }
            catch (AssertionError crash) { check("simulated process stop".equals(crash.getMessage()),"actual injected stop"); }
            r.state(State.CREATING);
            new RegistrationCoordinator(r.s,r.k,"app-a", true).reconcile(r.s.last().id());
            r.clean();
        });
        run("target-changed-no-remote-delete", () -> {
            Rig r=new Rig(); r.s.failInsert=true; r.k.failDelete=true; r.fails();
            r.k.target="other|realm"; r.recover(); r.state(State.REVIEW_REQUIRED);
            check(r.k.deletes==1,"no call to changed target");
        });
        run("initial-commit-ack-lost-no-post-release-reservation", () -> {
            Rig r=new Rig(); r.s.loseBeginAck=true; r.fails();
            r.state(State.RESERVED); check(r.k.posts==0,"no POST");
            r.recover(); r.state(State.COMPENSATED);
            r.s.loseBeginAck=false; r.register(); r.state(State.COMPLETED);
        });
        run("proven-before-post-failure-releases-reservation", () -> {
            var s=new MemoryStore(); var k=new FakeRemote(){
                @Override public String createDisabled(Attempt a,String password){ throw new NotDispatched(); }
            };
            try { new RegistrationCoordinator(s,k,"app-a").register(USER,EMAIL,PW,HASH); throw new AssertionError("expected failure"); }
            catch (RegistrationFailure expected) {}
            check(s.last().state()==State.COMPENSATED && k.posts==0,"no pending identity");
        });
        run("request-id-replay-returns-original-result", () -> {
            Rig r=new Rig(); UUID id=UUID.randomUUID();
            String one=r.c.register(id,USER,EMAIL,PW,HASH);
            String two=r.c.register(id,USER,EMAIL,PW,HASH);
            check(one.equals(two) && r.k.posts==1 && r.s.rows.size()==1,"idempotent");
            try { r.c.register(id,USER,"different@example.invalid",PW,HASH); throw new AssertionError("expected conflict"); }
            catch (Conflict expected) {}
        });
        run("late-after-review-read-only-discovery", () -> {
            Rig r=new Rig(); r.k.timeoutBefore=true; r.fails();
            for(int i=0;i<5;i++)r.recover();
            r.state(State.REVIEW_REQUIRED);
            String remoteId=r.k.create(r.k.delayed);
            String finding=r.c.inspectReview(r.s.last().id());
            check("OWNED_DISABLED_UNLINKED".equals(finding) && remoteId.equals(r.s.last().remoteId()),"late identity identified");
            r.state(State.REVIEW_REQUIRED);
            check(r.k.posts==1 && r.k.deletes==0 && r.k.enables==0,"read only");
        });
        run("registration-bulkhead-before-journal", () -> {
            var s=new MemoryStore(); CountDownLatch entered=new CountDownLatch(1), release=new CountDownLatch(1);
            var k=new FakeRemote() {
                @Override public void checkReady() {
                    if (entered.getCount()==0) return;
                    entered.countDown();
                    try { if (!release.await(5,TimeUnit.SECONDS)) throw new AssertionError("timed out"); }
                    catch (InterruptedException ex) { throw new AssertionError(ex); }
                }
            };
            var c=new RegistrationCoordinator(s,k,"app-a",true,1);
            var pool=Executors.newSingleThreadExecutor();
            try {
                var first=pool.submit(()->c.register(USER,EMAIL,PW,HASH));
                check(entered.await(5,TimeUnit.SECONDS),"first admitted");
                try {c.register("second","second@example.invalid",PW,HASH);throw new AssertionError("expected busy");}
                catch (RegistrationFailure expected) {check(s.rows.isEmpty(),"rejected before journal");}
                release.countDown(); check(first.get(5,TimeUnit.SECONDS)!=null,"first completes");
            } catch(Exception ex) { throw new AssertionError(ex); }
            finally {release.countDown();pool.shutdownNow();}
        });
        run("default-no-destructive-compensation", () -> {
            Rig r=new Rig(); r.s.failInsert=true;
            var safe=new RegistrationCoordinator(r.s,r.k,"app-a");
            try { safe.register(USER,EMAIL,PW,HASH); throw new AssertionError("expected failure"); }
            catch (RegistrationFailure expected) {}
            r.state(State.REVIEW_REQUIRED);
            check(r.k.deletes==0 && r.k.users.size()==1,"external write contract is not asserted");
        });
        run("default-no-reenable-after-admin-disable", () -> {
            Rig r=new Rig(); r.k.loseEnableAck=true;
            var safe=new RegistrationCoordinator(r.s,r.k,"app-a");
            try { safe.register(USER,EMAIL,PW,HASH); throw new AssertionError("expected failure"); }
            catch (RegistrationFailure expected) {}
            String id=r.s.last().remoteId(); var u=r.k.get(id);
            r.k.users.put(id,new RemoteUser(id,USER,EMAIL,u.marker(),false));
            r.k.loseEnableAck=false; safe.reconcile(r.s.last().id());
            r.state(State.REVIEW_REQUIRED); check(r.k.enables==1 && !r.k.get(id).enabled(),"admin disable preserved");
        });
        run("readiness-failure-no-reservation", () -> {
            var s=new MemoryStore();
            var k=new FakeRemote(){ @Override public void checkReady(){ throw new IllegalStateException("policy"); }};
            try { new RegistrationCoordinator(s,k,"app-a").register(USER,EMAIL,PW,HASH); throw new AssertionError("expected failure"); }
            catch (RegistrationFailure expected) {}
            check(s.rows.isEmpty() && k.posts==0,"fail closed before journal");
        });
        run("concurrent-same-database", () -> concurrent(false));
        run("concurrent-app-a-b-shared-realm-separate-db", () -> concurrent(true));
    }

    static void concurrent(boolean separate) {
        Rig a=new Rig(); MemoryStore b=separate?new MemoryStore():a.s;
        RegistrationCoordinator other=new RegistrationCoordinator(b,a.k,"app-b", true);
        ExecutorService pool=Executors.newFixedThreadPool(2);
        CountDownLatch start=new CountDownLatch(1);
        try {
            Callable<Boolean> left=()->{start.await();try{a.register();return true;}catch(Conflict|RegistrationFailure e){return false;}};
            Callable<Boolean> right=()->{start.await();try{other.register(USER,EMAIL,PW,HASH);return true;}catch(Conflict|RegistrationFailure e){return false;}};
            Future<Boolean> x=pool.submit(left),y=pool.submit(right); start.countDown();
            check(x.get(5,TimeUnit.SECONDS)^y.get(5,TimeUnit.SECONDS),"one winner");
            check(a.k.users.size()==1 && a.k.deletes==0 && a.k.users.values().iterator().next().enabled(),"winner preserved");
        } catch(Exception e){throw new AssertionError(e);} finally{pool.shutdownNow();}
    }
}
