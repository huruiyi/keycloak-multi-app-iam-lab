package com.example.appb.service.registration;

import com.example.appb.service.KeycloakService;
import com.example.appb.service.registration.RegistrationCoordinator.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.KeycloakBuilder;
import com.example.appb.mapper.RegistrationAttemptMapper;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.util.ReflectionTestUtils;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Explicit opt-in; hardcoded ephemeral Compose targets. No app context / application.yml
 * is loaded, no production datasource or realm URL may be passed to these tests.
 */
@EnabledIfEnvironmentVariable(named = "REGISTRATION_ISOLATED_TEST", matches = "1")
class RegistrationIsolatedTest {
    private static final String PG = "jdbc:postgresql://postgres:5432/registration_lab";
    private static final String KC = "http://keycloak:8080";
    private static final String REALM = "registration-lab";
    private static final String PW = RegistrationFaultHarness.PW;
    private static final String HASH = RegistrationFaultHarness.HASH;
    private final String schema = "regtest_" + UUID.randomUUID().toString().replace("-", "");
    private DriverManagerDataSource admin;
    private JdbcTemplate jdbc;
    private MybatisRegistrationStore store;
    private boolean schemaCreated;

    @BeforeAll static void waitForKeycloak() throws Exception {
        {
            var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
            URI uri = URI.create(KC + "/realms/" + REALM + "/.well-known/openid-configuration");
            for (int i=0;i<60;i++) {
                try {
                    if (client.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(2)).build(),
                            HttpResponse.BodyHandlers.discarding()).statusCode()==200) return;
                } catch (java.io.IOException unavailable) { /* startup only */ }
                Thread.sleep(2000);
            }
        }
        fail("isolated Keycloak realm did not start");
    }

    @BeforeEach void setup() throws Exception {
        admin = new DriverManagerDataSource(PG, "reglab", "reglab-only-password");
        JdbcTemplate root = new JdbcTemplate(admin);
        assertEquals("registration_lab",root.queryForObject("SELECT current_database()",String.class));
        root.execute("CREATE SCHEMA " + schema);
        schemaCreated = true;
        var ds = new DriverManagerDataSource(PG + "?currentSchema=" + schema,
                "reglab", "reglab-only-password");
        jdbc = new JdbcTemplate(ds);
        assertEquals(schema,jdbc.queryForObject("SELECT current_schema()",String.class));
        new ResourceDatabasePopulator(new FileSystemResource(
                "../../infrastructure/postgres/create-db2-users-table.sql")).execute(ds);
        store = makeStore(ds);
    }

    private static MybatisRegistrationStore makeStore(DriverManagerDataSource ds) throws Exception {
        var bean = new SqlSessionFactoryBean();
        bean.setDataSource(ds);
        bean.setMapperLocations(new ClassPathResource("mapper/RegistrationAttemptMapper.xml"));
        var mapper = new SqlSessionTemplate(java.util.Objects.requireNonNull(bean.getObject()))
                .getMapper(RegistrationAttemptMapper.class);
        return new MybatisRegistrationStore(mapper, new DataSourceTransactionManager(ds));
    }

    @AfterEach void cleanup() {
        // Only the unique schema created by this test, on the hardcoded isolated database.
        if (schemaCreated && admin != null && schema.matches("regtest_[a-f0-9]{32}")) {
            new JdbcTemplate(admin).execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
        }
    }

    private String state() { return jdbc.queryForObject("SELECT state FROM registration_attempt",String.class); }
    private long locals() { return jdbc.queryForObject("SELECT count(*) FROM users",Long.class); }
    private RegistrationCoordinator coordinator(Remote remote) { return new RegistrationCoordinator(store,remote,"app-b", true); }
    private String username() { return "reg_" + UUID.randomUUID().toString().replace("-","").substring(0,16); }
    private String email(String u) { return u + "@example.invalid"; }

    @Test void realPostgresStatementFailureCompensates() {
        jdbc.execute("ALTER TABLE users ADD CONSTRAINT test_fail_insert CHECK (username <> 'test_user')");
        var remote = new RegistrationFaultHarness.FakeRemote();
        assertThrows(RegistrationFailure.class,()->coordinator(remote).register("test_user","r@example.invalid",PW,HASH));
        assertEquals("COMPENSATED",state()); assertEquals(0,locals()); assertTrue(remote.users.isEmpty());
    }

    @Test void realPostgresDeferredCommitFailureCompensates() {
        jdbc.execute("CREATE TABLE allowed_name (username varchar(50) PRIMARY KEY)");
        jdbc.execute("""
                ALTER TABLE users ADD CONSTRAINT test_commit_fk FOREIGN KEY (username)
                REFERENCES allowed_name(username) DEFERRABLE INITIALLY DEFERRED
                """);
        var remote = new RegistrationFaultHarness.FakeRemote();
        assertThrows(RegistrationFailure.class,()->coordinator(remote).register("test_user","r@example.invalid",PW,HASH));
        assertEquals("COMPENSATED",state()); assertEquals(0,locals()); assertTrue(remote.users.isEmpty());
        assertEquals(1,remote.posts); assertEquals(1,remote.deletes);
    }

    @Test void realPostgresRegistrationReservation() throws Exception {
        var remote = new RegistrationFaultHarness.FakeRemote();
        var c = coordinator(remote);
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        var go = new java.util.concurrent.CountDownLatch(1);
        try {
            java.util.concurrent.Callable<Boolean> register = () -> {
                go.await();
                try { c.register("test_user","r@example.invalid",PW,HASH); return true; }
                catch (Conflict | RegistrationFailure expected) { return false; }
            };
            var a=pool.submit(register); var b=pool.submit(register); go.countDown();
            assertTrue(a.get(30,java.util.concurrent.TimeUnit.SECONDS)^b.get(30,java.util.concurrent.TimeUnit.SECONDS));
            assertEquals(1,locals()); assertEquals(1,remote.users.size()); assertEquals(0,remote.deletes);
        } finally { pool.shutdownNow(); }
    }

    private KeycloakService remote() { return remoteAt(KC); }

    private static KeycloakService remoteAt(String url) {
        var kc = new KeycloakService();
        ReflectionTestUtils.setField(kc,"serverUrl",url);
        ReflectionTestUtils.setField(kc,"realm",REALM);
        ReflectionTestUtils.setField(kc,"adminClientId","admin-cli");
        ReflectionTestUtils.setField(kc,"adminUsername","regadmin");
        ReflectionTestUtils.setField(kc,"adminPassword","regadmin-only-password");
        return kc;
    }

    @Test void realKeycloakAndPostgresSuccessAndLogin() {
        var kc = remote(); String u = username();
        String id = coordinator(kc).register(u,email(u),PW,HASH);
        assertEquals("COMPLETED",state()); assertEquals(1,locals()); assertTrue(kc.get(id).enabled());
        assertEquals(id,jdbc.queryForObject("SELECT keycloak_user_id FROM users",String.class));
        try (Keycloak login = KeycloakBuilder.builder().serverUrl(KC).realm(REALM)
                .clientId("reg-login").username(u).password(PW).grantType("password").build()) {
            assertNotNull(login.tokenManager().getAccessToken().getToken());
        }
        // Duplicate request cannot delete or modify the existing account.
        assertThrows(Conflict.class,()->coordinator(kc).register(u,email(u),PW,HASH));
        assertTrue(kc.get(id).enabled()); assertEquals(1,locals());
    }

    @Test void realKeycloakAndPostgresDeferredCommitFailure() {
        jdbc.execute("CREATE TABLE allowed_name (username varchar(50) PRIMARY KEY)");
        jdbc.execute("""
                ALTER TABLE users ADD CONSTRAINT test_commit_fk FOREIGN KEY (username)
                REFERENCES allowed_name(username) DEFERRABLE INITIALLY DEFERRED
                """);
        var kc=remote(); String u=username();
        assertThrows(RegistrationFailure.class,()->coordinator(kc).register(u,email(u),PW,HASH));
        assertEquals("COMPENSATED",state()); assertEquals(0,locals());
        assertTrue(kc.findExact(u).isEmpty());
    }

    // Calls the real admin API, then injects loss of the client-visible response.
    private static class FaultRemote implements Remote {
        final KeycloakService delegate;
        boolean loseCreateAck, failDelete, loseEnableAck;
        FaultRemote(KeycloakService delegate) { this.delegate=delegate; }
        public String target() { return delegate.target(); }
        public void checkReady() { delegate.checkReady(); }
        public String createDisabled(Attempt a,String password) {
            String id=delegate.createDisabled(a,password);
            if (loseCreateAck) throw new IllegalStateException("injected lost create response");
            return id;
        }
        public java.util.List<RemoteUser> findExact(String username) { return delegate.findExact(username); }
        public RemoteUser get(String id) { return delegate.get(id); }
        public void delete(String id) {
            if (failDelete) throw new IllegalStateException("injected delete unavailable");
            delegate.delete(id);
        }
        public void enable(String id) {
            delegate.enable(id);
            if (loseEnableAck) throw new IllegalStateException("injected lost enable response");
        }
        public void enableOwned(RemoteUser expected) {
            delegate.enableOwned(expected);
            if (loseEnableAck) throw new IllegalStateException("injected lost enable response");
        }
    }

    @Test void realKeycloakLostCreateResponseAndDeleteRecovery() {
        var kc=remote(); var fault=new FaultRemote(kc); fault.loseCreateAck=true; fault.failDelete=true;
        String u=username();
        assertThrows(RegistrationFailure.class,()->coordinator(fault).register(u,email(u),PW,HASH));
        assertEquals("COMPENSATING",state()); assertEquals(0,locals());
        String id=jdbc.queryForObject("SELECT keycloak_user_id FROM registration_attempt",String.class);
        assertFalse(kc.get(id).enabled());
        fault.failDelete=false;
        UUID attempt=jdbc.queryForObject("SELECT attempt_id FROM registration_attempt",UUID.class);
        coordinator(fault).reconcile(attempt);
        assertEquals("COMPENSATED",state()); assertNull(kc.get(id)); assertEquals(0,locals());
    }

    @Test void realKeycloakLostEnableResponseNeverDeletesCommittedUser() {
        var kc=remote(); var fault=new FaultRemote(kc); fault.loseEnableAck=true;
        String u=username();
        assertThrows(RegistrationFailure.class,()->coordinator(fault).register(u,email(u),PW,HASH));
        assertEquals("LOCAL_COMMITTED",state()); assertEquals(1,locals());
        String id=jdbc.queryForObject("SELECT keycloak_user_id FROM users",String.class);
        assertTrue(kc.get(id).enabled());
        UUID attempt=jdbc.queryForObject("SELECT attempt_id FROM registration_attempt",UUID.class);
        coordinator(fault).reconcile(attempt);
        assertEquals("COMPLETED",state()); assertTrue(kc.get(id).enabled()); assertEquals(1,locals());
    }

    @Test void realKeycloakExistingAccount409NeverDeleted() {
        var kc=remote(); String u=username();
        var a=new Attempt(UUID.randomUUID(),UUID.randomUUID(),"fixture",kc.target(),u,email(u),State.CREATING,null,0,null);
        String originalId=kc.createDisabled(a,PW); kc.enable(originalId);
        assertThrows(Conflict.class,()->coordinator(kc).register(u,email(u),PW,HASH));
        assertEquals("REJECTED",state()); assertEquals(0,locals());
        assertTrue(kc.get(originalId).enabled()); assertEquals(a.marker(),kc.get(originalId).marker());
    }

    private static final String OWNER="app-b";
    private static final String PROXY="http://fault-proxy:8080";
    private static final String CONTROL="http://fault-proxy:8099";
    private static long control(String action,String fault) {
        try {
            var req=HttpRequest.newBuilder(URI.create(CONTROL+"/"+action+"/"+fault)).timeout(Duration.ofSeconds(5));
            if ("arm".equals(action)) req.POST(HttpRequest.BodyPublishers.noBody());
            var response=HttpClient.newHttpClient().send(req.build(),HttpResponse.BodyHandlers.ofString());
            if ("arm".equals(action)) { assertEquals(204,response.statusCode()); return 0; }
            assertEquals(200,response.statusCode()); return Long.parseLong(response.body());
        } catch(Exception failure) { throw new IllegalStateException(failure); }
    }

    @Test void realCommitAckLossOnWireNeverDeletesCommittedUser() throws Exception {
        var ds=new DriverManagerDataSource("jdbc:postgresql://fault-proxy:5432/registration_lab?currentSchema="+schema+
                "&sslmode=disable&gssEncMode=disable","reglab","reglab-only-password");
        var proxied=makeStore(ds);
        var kc=remote(); long hits=control("hits","commit");
        var fault=new FaultRemote(kc) {
            @Override public String createDisabled(Attempt attempt,String password) {
                String id=super.createDisabled(attempt,password);
                control("arm","commit"); // only the following local COMMIT uses the proxy
                return id;
            }
        };
        String u=username();
        String id=new RegistrationCoordinator(proxied,fault,OWNER,true).register(u,email(u),PW,HASH);
        assertEquals(hits+1,control("hits","commit"));assertEquals("COMPLETED",state());
        assertEquals(1,locals());assertTrue(kc.get(id).enabled());
        assertEquals(id,jdbc.queryForObject("SELECT keycloak_user_id FROM users",String.class));
    }

    @Test void realDeleteAckLossOnWireCompensatesAfterConfirmed404() {
        jdbc.execute("ALTER TABLE users ADD CONSTRAINT fail_insert CHECK (false)");
        var kc=remoteAt(PROXY); long hits=control("hits","delete");control("arm","delete");
        String u=username(); var c=coordinator(kc);
        assertThrows(RegistrationFailure.class,()->c.register(u,email(u),PW,HASH));
        assertEquals(hits+1,control("hits","delete"));
        assertEquals(0,locals());
        UUID id=jdbc.queryForObject("SELECT attempt_id FROM registration_attempt",UUID.class);
        c.reconcile(id);
        assertEquals("COMPENSATED",state());assertTrue(kc.findExact(u).isEmpty());
    }

    @Test void realCreateAckLossOnWireNoReplay() {
        var kc=remoteAt(PROXY);long hits=control("hits","create");control("arm","create");
        String u=username();
        assertThrows(RegistrationFailure.class,()->coordinator(kc).register(u,email(u),PW,HASH));
        assertEquals(hits+1,control("hits","create"));
        assertEquals("COMPENSATED",state());assertEquals(0,locals());assertTrue(kc.findExact(u).isEmpty());
    }

    @Test void injectedHttpRejectionsRemainUnknownWithoutProof() {
        var kc=remoteAt(PROXY);
        for(int code:new int[]{400,401,403,429,500,503}) {
            String fault="http"+code,u=username();long hits=control("hits",fault);control("arm",fault);
            assertThrows(RegistrationFailure.class,()->coordinator(kc).register(u,email(u),PW,HASH));
            assertEquals(hits+1,control("hits",fault));assertTrue(kc.findExact(u).isEmpty());
            UUID id=jdbc.queryForObject("SELECT attempt_id FROM registration_attempt WHERE username=?",UUID.class,u);
            for(int i=0;i<5;i++)coordinator(kc).reconcile(id);
            assertEquals("REVIEW_REQUIRED",jdbc.queryForObject("SELECT state FROM registration_attempt WHERE attempt_id=?",String.class,id));
        }
        assertEquals(0,locals());
    }

    @Test void twoRecoveryWorkersDisjointClaimAndExpiredLease() throws Exception {
        for(int i=0;i<8;i++) {
            String u=username();
            store.begin(new Attempt(UUID.randomUUID(),UUID.randomUUID(),OWNER,"fake",u,email(u),State.RESERVED,null,0,null));
        }
        jdbc.execute("UPDATE registration_attempt SET next_attempt_at=clock_timestamp()-interval '1 second'");
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        var start=new java.util.concurrent.CountDownLatch(1);
        try {
            var a=pool.submit(()->{start.await();return store.due(OWNER);});
            var b=pool.submit(()->{start.await();return store.due(OWNER);});
            start.countDown();
            var x=a.get(15,java.util.concurrent.TimeUnit.SECONDS);var y=b.get(15,java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(4,x.size());assertEquals(4,y.size());assertTrue(java.util.Collections.disjoint(x,y));
            assertTrue(store.due(OWNER).isEmpty());
            jdbc.execute("UPDATE registration_attempt SET recovery_claim_until=clock_timestamp()-interval '1 second'");
            assertEquals(4,store.due(OWNER).size());
        } finally { pool.shutdownNow(); }
    }

    @Test void defaultSafeDeleteAndLateReviewObservationWithRealServices() {
        jdbc.execute("ALTER TABLE users ADD CONSTRAINT fail_insert CHECK (false)");
        var kc=remote();var c=new RegistrationCoordinator(store,kc,OWNER);
        String u=username();assertThrows(RegistrationFailure.class,()->c.register(u,email(u),PW,HASH));
        assertEquals("REVIEW_REQUIRED",state());assertEquals(0,locals());
        UUID attempt=jdbc.queryForObject("SELECT attempt_id FROM registration_attempt",UUID.class);
        String id=jdbc.queryForObject("SELECT keycloak_user_id FROM registration_attempt",String.class);
        assertFalse(kc.get(id).enabled());assertEquals("OWNED_DISABLED_UNLINKED",c.inspectReview(attempt));
        assertEquals(1L,jdbc.queryForObject("SELECT count(*) FROM registration_review_event",Long.class));
        // Test only: operator has deleted this newly-created disabled fixture after review.
        kc.delete(id);
        jdbc.execute("UPDATE registration_attempt SET state='COMPENSATING',last_error='MANUAL_CONFIRM_ONLY'");
        c.reconcile(attempt);assertEquals("COMPENSATED",state());
    }

    @Test void defaultActivationAckLossAdminDisableIsNotOverwritten() {
        var kc=remote();var fault=new FaultRemote(kc);fault.loseEnableAck=true;
        var c=new RegistrationCoordinator(store,fault,OWNER);String u=username();
        assertThrows(RegistrationFailure.class,()->c.register(u,email(u),PW,HASH));
        String id=jdbc.queryForObject("SELECT keycloak_user_id FROM users",String.class);
        assertTrue(kc.get(id).enabled());
        try(var admin=KeycloakBuilder.builder().serverUrl(KC).realm("master").clientId("admin-cli")
                .username("regadmin").password("regadmin-only-password").build()) {
            var resource=admin.realm(REALM).users().get(id);
            var user=resource.toRepresentation();user.setEnabled(false);resource.update(user);
        }
        fault.loseEnableAck=false;
        jdbc.execute("UPDATE registration_attempt SET next_attempt_at=clock_timestamp()-interval '1 second'");
        UUID attempt=jdbc.queryForObject("SELECT attempt_id FROM registration_attempt",UUID.class);
        c.reconcile(attempt);assertEquals("REVIEW_REQUIRED",state());
        assertFalse(kc.get(id).enabled());assertEquals(1,locals());
    }


    @Test void realInitialJournalCommitAckLossDoesNotDispatch() throws Exception {
        var ds=new DriverManagerDataSource("jdbc:postgresql://fault-proxy:5432/registration_lab?currentSchema="+schema+
                "&sslmode=disable&gssEncMode=disable","reglab","reglab-only-password");
        var proxied=makeStore(ds); var kc=remote(); String u=username();
        long hits=control("hits","commit"); control("arm","commit");
        var c=new RegistrationCoordinator(proxied,kc,OWNER,true);
        assertThrows(RegistrationFailure.class,()->c.register(u,email(u),PW,HASH));
        assertEquals(hits+1,control("hits","commit"));
        assertEquals("RESERVED",state()); assertTrue(kc.findExact(u).isEmpty()); assertEquals(0,locals());
        c.reconcile(jdbc.queryForObject("SELECT attempt_id FROM registration_attempt",UUID.class));
        assertEquals("COMPENSATED",state()); assertTrue(kc.findExact(u).isEmpty());
    }

    @Test void externalAdminEnableBeforeCompensationIsPreserved() {
        var kc=remote(); String u=username();
        jdbc.execute("ALTER TABLE users ADD CONSTRAINT fail_insert CHECK (false)");
        var fault=new FaultRemote(kc) {
            @Override public String createDisabled(Attempt a,String pw) {
                String id=super.createDisabled(a,pw);
                kc.enable(id); // concurrent external writer at the create/insert boundary
                return id;
            }
        };
        var c=new RegistrationCoordinator(store,fault,OWNER);
        assertThrows(RegistrationFailure.class,()->c.register(u,email(u),PW,HASH));
        assertEquals("REVIEW_REQUIRED",state()); assertEquals(0,locals());
        var user=kc.findExact(u).get(0);
        assertTrue(user.enabled()); assertNotNull(kc.get(user.id()));
    }

    @Test void realLateCreateAfterReviewRemainsReadOnly() {
        var kc=remote(); String u=username();
        var a=new Attempt(UUID.randomUUID(),UUID.randomUUID(),OWNER,kc.target(),u,email(u),State.RESERVED,null,0,null);
        store.begin(a);
        store.locked(a.id(),tx->tx.move(State.CREATING,null,0,null,0));
        var c=coordinator(kc);
        for(int i=0;i<6;i++) c.reconcile(a.id());
        assertEquals("REVIEW_REQUIRED",state());
        // Deliberately simulate arrival of the already-dispatched POST after review.
        String id=kc.createDisabled(a,PW);
        assertEquals("OWNED_DISABLED_UNLINKED",c.inspectReview(a.id()));
        assertEquals("REVIEW_REQUIRED",state()); assertFalse(kc.get(id).enabled());
        assertEquals(id,store.find(a.id()).remoteId()); assertEquals(0,locals());
        assertTrue(jdbc.queryForObject("SELECT count(*) FROM registration_review_event",Long.class)>0);
    }

    @Test void crossSchemaConflictThenRecoveryAndFreshRegistration() throws Exception {
        String second=schema+"_peer";
        var root=new JdbcTemplate(admin);root.execute("CREATE SCHEMA "+second);
        try {
            var ds=new DriverManagerDataSource(PG+"?currentSchema="+second,"reglab","reglab-only-password");
            new ResourceDatabasePopulator(new FileSystemResource("../../infrastructure/postgres/create-db2-users-table.sql")).execute(ds);
            var peer=makeStore(ds);var peerJdbc=new JdbcTemplate(ds);
            var kc=remote();String u=username();
            jdbc.execute("ALTER TABLE users ADD CONSTRAINT fail_insert CHECK (false)");
            var created=new java.util.concurrent.CountDownLatch(1);
            var release=new java.util.concurrent.CountDownLatch(1);
            var idRef=new java.util.concurrent.atomic.AtomicReference<String>();
            var fault=new FaultRemote(kc) {
                @Override public String createDisabled(Attempt a,String password) {
                    String id=super.createDisabled(a,password);idRef.set(id);created.countDown();
                    try {
                        if(!release.await(30,java.util.concurrent.TimeUnit.SECONDS))
                            throw new IllegalStateException("peer did not complete");
                    } catch(InterruptedException interrupted) {
                        Thread.currentThread().interrupt();throw new IllegalStateException(interrupted);
                    }
                    return id;
                }
            };
            var competing=new RegistrationCoordinator(peer,kc,"app-a",true);
            var executor=java.util.concurrent.Executors.newSingleThreadExecutor();
            String original;
            try {
                var failing=executor.submit(()->assertThrows(RegistrationFailure.class,
                        ()->coordinator(fault).register(u,email(u),PW,HASH)));
                assertTrue(created.await(30,java.util.concurrent.TimeUnit.SECONDS));
                original=idRef.get();var before=kc.get(original);
                assertFalse(before.enabled());
                assertThrows(Conflict.class,()->competing.register(u,email(u),PW+"-peer",HASH));
                assertEquals(before,kc.get(original));
                assertEquals(0L,peerJdbc.queryForObject("SELECT count(*) FROM users",Long.class));
                release.countDown();failing.get(90,java.util.concurrent.TimeUnit.SECONDS);
                assertEquals("COMPENSATED",state());assertNull(kc.get(original));
            } finally { release.countDown();executor.shutdownNow(); }
            String winner=competing.register(u,email(u),PW+"-peer",HASH);
            assertNotEquals(original,winner);assertTrue(kc.get(winner).enabled());
            assertEquals(winner,peerJdbc.queryForObject("SELECT keycloak_user_id FROM users",String.class));
            assertEquals(0,locals());
        } finally { root.execute("DROP SCHEMA "+second+" CASCADE"); }
    }

    @Test void externalCrossSchemaLinkNeverDeletedInDefaultMode() throws Exception {
        String second=schema+"_peer";
        var root=new JdbcTemplate(admin);root.execute("CREATE SCHEMA "+second);
        try {
            var ds=new DriverManagerDataSource(PG+"?currentSchema="+second,"reglab","reglab-only-password");
            new ResourceDatabasePopulator(new FileSystemResource("../../infrastructure/postgres/create-db2-users-table.sql")).execute(ds);
            var peerJdbc=new JdbcTemplate(ds);var kc=remote();String u=username();
            var a=new Attempt(UUID.randomUUID(),UUID.randomUUID(),OWNER,kc.target(),u,email(u),State.RESERVED,null,0,null);
            store.begin(a);store.locked(a.id(),tx->tx.move(State.CREATING,null,0,null,0));
            String id=kc.createDisabled(a,PW);
            peerJdbc.update("INSERT INTO users(username,email,password,keycloak_user_id) VALUES (?,?,?,?)",u,email(u),HASH,id);
            new RegistrationCoordinator(store,kc,OWNER).reconcile(a.id());
            assertEquals("REVIEW_REQUIRED",state());assertNotNull(kc.get(id));assertFalse(kc.get(id).enabled());
            assertEquals(id,peerJdbc.queryForObject("SELECT keycloak_user_id FROM users",String.class));
        } finally { root.execute("DROP SCHEMA "+second+" CASCADE"); }
    }

    @Test void realProcessExitAfterRemoteCreate() throws Exception { crash("after-create"); }
    @Test void realProcessExitAfterLocalCommit() throws Exception { crash("after-commit"); }
    private void crash(String checkpoint) throws Exception {
        String u=username();
        String cp=System.getProperty("surefire.test.class.path",System.getProperty("java.class.path"));
        Process child=new ProcessBuilder(System.getProperty("java.home")+"/bin/java","-cp",cp,
                CrashWorker.class.getName(),schema,checkpoint,u)
                .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.INHERIT).start();
        try {
            assertTrue(child.waitFor(90,java.util.concurrent.TimeUnit.SECONDS),"child did not stop");
            assertEquals(77,child.exitValue(),"child must reach intended halt checkpoint");
        } finally { if(child.isAlive())child.destroyForcibly(); }
        var kc=remote();
        UUID attempt=jdbc.queryForObject("SELECT attempt_id FROM registration_attempt",UUID.class);
        var c=coordinator(kc);
        if("after-create".equals(checkpoint)) {
            assertEquals("CREATING",state());assertEquals(0,locals());c.reconcile(attempt);
            assertEquals("COMPENSATED",state());assertTrue(kc.findExact(u).isEmpty());
        } else {
            assertEquals("LOCAL_COMMITTED",state());assertEquals(1,locals());c.reconcile(attempt);
            assertEquals("COMPLETED",state());assertTrue(kc.findExact(u).get(0).enabled());
        }
    }
    /** Process exists only in test classpath; refuses non-generated schemas and fixed lab DNS. */
    public static class CrashWorker {
        public static void main(String[] args) throws Exception {
            if (!"1".equals(System.getenv("REGISTRATION_ISOLATED_TEST")) || args.length!=3
                    || !args[0].matches("regtest_[a-f0-9]{32}")) throw new IllegalStateException("lab only");
            String schema=args[0],checkpoint=args[1],u=args[2];
            var ds=new DriverManagerDataSource(PG+"?currentSchema="+schema,"reglab","reglab-only-password");
            var real=makeStore(ds);var kc=remoteAt(KC);
            var fault=new FaultRemote(kc) {
                @Override public String createDisabled(Attempt a,String password) {
                    String id=super.createDisabled(a,password);
                    if("after-create".equals(checkpoint))Runtime.getRuntime().halt(77);
                    return id;
                }
            };
            Store boundary=new Store(){
                public void begin(Attempt a){real.begin(a);}
                public Attempt find(UUID id){return real.find(id);}
                public java.util.List<UUID> due(String owner){return real.due(owner);}
                public java.util.List<UUID> reviewDue(String owner){return real.reviewDue(owner);}
                public <T>T locked(UUID id,java.util.function.Function<Locked,T> action){
                    T result=real.locked(id,action);
                    if("after-commit".equals(checkpoint) && result instanceof Attempt a && a.state()==State.LOCAL_COMMITTED)
                        Runtime.getRuntime().halt(77);
                    return result;
                }
            };
            new RegistrationCoordinator(boundary,fault,OWNER,true).register(u,u+"@example.invalid",PW,HASH);
            throw new IllegalStateException("crash checkpoint not reached");
        }
    }
}
