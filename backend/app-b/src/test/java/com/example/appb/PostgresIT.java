package com.example.appb;

import com.example.appb.dto.RegistrationRequest;
import com.example.appb.mapper.RegistrationAttemptMapper;
import com.example.appb.service.impl.UserServiceImpl;
import com.example.appb.service.registration.MybatisRegistrationStore;
import com.example.appb.service.registration.RegistrationCoordinator;
import com.example.appb.service.registration.RegistrationCoordinator.Attempt;
import com.example.appb.service.registration.RegistrationCoordinator.Remote;
import com.example.appb.service.registration.RegistrationCoordinator.RemoteUser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "REGISTRATION_ISOLATED_TEST", matches = "1")
class PostgresIT {
    @Test void registerAndReadBack() throws Exception {
        // The earlier test wrapped independent registration in an outer rollback.
        // New saga commits independently, so use a newly-created schema instead.
        String url = "jdbc:postgresql://postgres:5432/registration_lab";
        var rootDs = new DriverManagerDataSource(url, "reglab", "reglab-only-password");
        var root = new JdbcTemplate(rootDs);
        assertEquals("registration_lab", root.queryForObject("SELECT current_database()", String.class));
        String schema = "regtest_" + UUID.randomUUID().toString().replace("-", "");
        root.execute("CREATE SCHEMA " + schema);
        try {
            var ds = new DriverManagerDataSource(url + "?currentSchema=" + schema, "reglab", "reglab-only-password");
            var jdbc = new JdbcTemplate(ds);
            assertEquals(schema,jdbc.queryForObject("SELECT current_schema()",String.class));
            new ResourceDatabasePopulator(new FileSystemResource(
                    "../../infrastructure/postgres/create-db2-users-table.sql")).execute(ds);
            var factory = new SqlSessionFactoryBean();
            factory.setDataSource(ds);
            factory.setMapperLocations(new ClassPathResource("mapper/RegistrationAttemptMapper.xml"));
            var mapper = new SqlSessionTemplate(Objects.requireNonNull(factory.getObject()))
                    .getMapper(RegistrationAttemptMapper.class);
            var store = new MybatisRegistrationStore(mapper, new DataSourceTransactionManager(ds));
            var userRef = new AtomicReference<RemoteUser>();
            Remote remote = new Remote() {
                public String target() { return "isolated-fake"; }
                public String createDisabled(Attempt attempt,String password) {
                    assertNull(userRef.get());
                    String id = UUID.randomUUID().toString();
                    userRef.set(new RemoteUser(id,attempt.username(),attempt.email(),attempt.marker(),false));
                    return id;
                }
                public List<RemoteUser> findExact(String name) {
                    return userRef.get() == null ? List.of() : List.of(userRef.get());
                }
                public RemoteUser get(String id) { return userRef.get(); }
                public void delete(String id) { fail("Successful committed user must not be deleted"); }
                public void enable(String id) {
                    var old = userRef.get();
                    userRef.set(new RemoteUser(id,old.username(),old.email(),old.marker(),true));
                }
            };
            var encoder = new BCryptPasswordEncoder();
            var service = new UserServiceImpl(new RegistrationCoordinator(store,remote,"app-b", true),encoder);
            var request = new RegistrationRequest("Tester","test@example.org","private","private");
            service.register(request);
            assertEquals(userRef.get().id(),jdbc.queryForObject("SELECT keycloak_user_id FROM users", String.class));
            assertEquals("tester",jdbc.queryForObject("SELECT username FROM users",String.class));
            assertTrue(encoder.matches("private",jdbc.queryForObject("SELECT password FROM users",String.class)));
            assertEquals("COMPLETED",jdbc.queryForObject("SELECT state FROM registration_attempt",String.class));
            assertThrows(DuplicateKeyException.class, () -> service.register(request));
            assertTrue(userRef.get().enabled());
        } finally {
            // Only the random schema created by this test, never an existing schema.
            root.execute("DROP SCHEMA " + schema + " CASCADE");
        }
    }
}
