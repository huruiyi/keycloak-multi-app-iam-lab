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
                "../infrastructure/postgres/create-db2-users-table.sql")).execute(ds);
        var bean = new SqlSessionFactoryBean();
        bean.setDataSource(ds);
        bean.setMapperLocations(new ClassPathResource("mapper/RegistrationAttemptMapper.xml"));
        var mapper = new SqlSessionTemplate(java.util.Objects.requireNonNull(bean.getObject()))
                .getMapper(RegistrationAttemptMapper.class);
        store = new MybatisRegistrationStore(mapper, new DataSourceTransactionManager(ds));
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

    private KeycloakService remote() {
        var kc = new KeycloakService();
        ReflectionTestUtils.setField(kc,"serverUrl",KC);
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
}
