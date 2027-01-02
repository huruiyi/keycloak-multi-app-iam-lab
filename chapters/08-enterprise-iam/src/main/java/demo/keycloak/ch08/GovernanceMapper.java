package demo.keycloak.ch08;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Mapper
interface GovernanceMapper {
    record Binding(
            String subject, String username, String name, int role, String label, String source) {}

    record Ticket(
            long id, String subject, int role, String actor, String state, String firstActor) {}

    record Snapshot(
            long id, int policy, String name, String amount, String grants, String packages) {}

    record Plan(int tenant, String app, int days) {}

    List<Binding> inventory(int tenant, String app);

    List<String> conflicts();

    List<String> matrix(int tenant, String app);

    int revokeRole(int tenant, String subject, int role);

    boolean member(int tenant, String subject);

    boolean lead(int tenant, String subject);

    int openCase(
            int tenant,
            String subject,
            int role,
            String actor,
            String kind,
            String reason,
            int seconds);

    List<Map<String, Object>> tickets(int tenant, String app, String viewer);

    Optional<Ticket> ticket(int tenant, String app, long id);

    int decide(long id, String state, String actor);

    boolean due();

    int expire();

    int invalidate();

    List<Plan> plans();

    int schedule(int tenant, String app, int days);

    int campaign(int tenant, String app);

    int obsolete();

    List<Map<String, Object>> reviews(int tenant, String app);

    Optional<Ticket> review(int tenant, String app, long id);

    int closeReview(long id, String result, String actor, String reason);

    int register(int tenant, int role, String name, String code);

    int toggle(int tenant, String app, long id);

    List<Map<String, Object>> applications(int tenant, String app, String viewer);

    Optional<String> launch(int tenant, long id, String viewer);

    int snapshot(int policy, long revision, String actor);

    List<Map<String, Object>> history(int tenant, String app);

    Optional<Snapshot> version(int tenant, String app, long id);

    int erase(int role);

    List<Map<String, Object>> dashboard(int tenant);
}
