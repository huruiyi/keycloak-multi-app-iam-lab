package demo.keycloak.ch08;

import static demo.keycloak.ch08.Management.check;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.*;

@Service
@Profile("center & governance")
class GovernanceService {
    private final GovernanceMapper db;
    private final ManagementMapper admin;
    private final AuthorizationCenter center;
    private final GovernanceGuard guard;
    private final PolicyEditor editor;
    private final JsonMapper json;

    GovernanceService(
            GovernanceMapper db,
            ManagementMapper admin,
            AuthorizationCenter center,
            GovernanceGuard guard,
            PolicyEditor editor,
            JsonMapper json) {
        this.db = db;
        this.admin = admin;
        this.center = center;
        this.guard = guard;
        this.editor = editor;
        this.json = json;
    }

    record Command(
            String op,
            String app,
            int tenant,
            long revision,
            String subject,
            Integer role,
            Long id,
            Integer seconds,
            String reason,
            String code,
            String name) {
        Command {
            if (role == null) role = 0;
            if (id == null) id = 0L;
            if (seconds == null) seconds = 0;
        }
    }

    private static void permit(boolean condition) {
        if (!condition)
            throw new BusinessException(BusinessException.Kind.DENIED, "没有办理权限或当前章节未开放此操作");
    }

    private void scope(String actor, int tenant, String app) {
        check("erp".equals(app) || "oa".equals(app));
        permit(db.member(tenant, actor));
    }

    @Transactional(
            readOnly = true,
            isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    Map<String, Object> overview(String actor, int tenant, String app) {
        scope(actor, tenant, app);
        boolean root = admin.admin(actor).isPresent();
        String viewer = root ? "" : actor;
        var out = new LinkedHashMap<String, Object>();
        out.put("revision", admin.revision());
        out.put("stage", guard.stage);
        out.put("subject", actor);
        out.put("manager", root);
        out.put("lead", db.lead(tenant, actor));
        out.put("roles", admin.options(tenant, app));
        out.put("direct", admin.userRoles(tenant, actor, app));
        if (root || guard.stage >= 12) out.put("users", admin.users(tenant));
        if (root) {
            out.put("inventory", db.inventory(tenant, app));
            if (guard.stage >= 11) {
                out.put("matrix", db.matrix(tenant, app));
                out.put("conflicts", db.conflicts());
            }
            if (guard.stage >= 14) out.put("reviews", db.reviews(tenant, app));
            if (guard.stage >= 16) out.put("versions", db.history(tenant, app));
            if (guard.stage >= 18) {
                out.put("dashboard", db.dashboard(tenant));
                out.put("events", admin.events(app, tenant, "%", 0));
            }
        }
        if (guard.stage >= 12) out.put("tickets", db.tickets(tenant, app, viewer));
        if (guard.stage >= 15) out.put("applications", db.applications(tenant, app, viewer));
        return out;
    }

    long revision() {
        return admin.revision();
    }

    String launch(String actor, int tenant, long id) {
        permit(guard.stage >= 15 && db.member(tenant, actor));
        return db.launch(tenant, id, actor)
                .orElseThrow(
                        () -> new BusinessException(BusinessException.Kind.DENIED, "应用已停用或缺少准入角色"));
    }

    private void role(Command c) {
        check(admin.options(c.tenant, c.app).stream().anyMatch(r -> r.id() == c.role));
    }

    private void target(Command c) {
        role(c);
        check(c.subject != null && db.member(c.tenant, c.subject));
    }

    private void changeRole(Command c, boolean add) {
        target(c);
        if (add) check(admin.userGrant(c.tenant, c.subject, c.role) == 1);
        else check(db.revokeRole(c.tenant, c.subject, c.role) == 1);
    }

    // No Redis read/write or revision advance. Compare actual resolved grants inside a
    // rollback-only transaction.
    private Map<String, Object> preview(Command c) {
        TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        target(c);
        var before = center.fresh(c.subject, c.app, c.tenant);
        changeRole(c, c.op.equals("previewAdd"));
        var after = center.fresh(c.subject, c.app, c.tenant);
        var keys = new TreeSet<>(before.rules().keySet());
        keys.addAll(after.rules().keySet());
        var changes = new ArrayList<Map<String, Object>>();
        for (String key : keys) {
            var old = before.rules().getOrDefault(key, List.of());
            var next = after.rules().getOrDefault(key, List.of());
            if (!old.equals(next))
                changes.add(Map.of("permission", key, "before", old, "after", next));
        }
        return Map.of(
                "subject",
                before.username(),
                "before",
                before.roles(),
                "after",
                after.roles(),
                "changes",
                changes,
                "conflicts",
                guard.stage >= 11 ? db.conflicts() : List.of());
    }

    private static String reason(Command c) {
        check(c.reason != null && !c.reason.isBlank() && c.reason.length() <= 240);
        return c.reason.strip();
    }

    private void grant(String actor, Command c, boolean root) {
        permit(guard.stage >= 12);
        target(c);
        check(c.seconds >= 1 && c.seconds <= 2592000);
        switch (c.op) {
            case "TEMP" -> permit(root && !actor.equals(c.subject));
            case "PROXY" ->
                    permit(
                            !actor.equals(c.subject)
                                    && admin.userRoles(c.tenant, actor, c.app).contains(c.role));
            case "REQUEST" ->
                    permit(
                            guard.stage >= 13
                                    && actor.equals(c.subject)
                                    && !root
                                    && !db.lead(c.tenant, actor));
            default -> throw Management.invalid();
        }
        db.expire();
        check(!admin.userRoles(c.tenant, c.subject, c.app).contains(c.role));
        check(db.openCase(c.tenant, c.subject, c.role, actor, c.op, reason(c), c.seconds) == 1);
    }

    private void process(String actor, Command c, boolean root) {
        var ticket = db.ticket(c.tenant, c.app, c.id).orElseThrow(Management::invalid);
        String state;
        if (c.op.equals("revoke")) {
            permit(
                    guard.stage >= 12
                            && (root || actor.equals(ticket.actor()))
                            && ticket.state().equals("ACTIVE"));
            state = "REVOKED";
        } else {
            boolean first = ticket.state().equals("FIRST");
            permit(guard.stage >= 13 && (first || ticket.state().equals("FINAL")));
            if (c.op.equals("withdraw")) {
                permit(actor.equals(ticket.subject()));
                state = "WITHDRAWN";
            } else {
                permit(!actor.equals(ticket.subject()) && !actor.equals(ticket.firstActor()));
                permit(first ? db.lead(c.tenant, actor) && !root : root);
                state = c.op.equals("reject") ? "REJECTED" : first ? "FINAL" : "ACTIVE";
            }
        }
        check(db.decide(ticket.id(), state, actor) == 1);
    }

    private void review(String actor, Command c) {
        var item = db.review(c.tenant, c.app, c.id).orElseThrow(Management::invalid);
        permit(!item.subject().equals(actor));
        check(db.closeReview(item.id(), c.op, actor, reason(c)) == 1);
        if (c.op.equals("remove")) check(db.revokeRole(c.tenant, item.subject(), item.role()) == 1);
    }

    private void restore(Command c, String actor) {
        var v = db.version(c.tenant, c.app, c.id).orElseThrow(Management::invalid);
        guard.capture(v.policy(), c.revision, actor);
        db.erase(v.policy());
        List<Management.Grant> grants = json.readValue(v.grants(), new TypeReference<>() {});
        List<Integer> packages = json.readValue(v.packages(), new TypeReference<>() {});
        editor.edit(
                new Management.Change(
                        "save",
                        c.app,
                        c.tenant,
                        c.revision,
                        v.policy(),
                        v.name(),
                        null,
                        v.amount(),
                        grants,
                        packages,
                        null,
                        null,
                        null,
                        null));
    }

    @Transactional
    Map<String, Object> execute(String actor, Command c) {
        scope(actor, c.tenant, c.app);
        check(c.op != null);
        boolean root = admin.admin(actor).isPresent();
        if (admin.lockRevision() != c.revision)
            throw new BusinessException(BusinessException.Kind.CONFLICT, "权限版本已更新，请刷新后重试");
        switch (c.op) {
            case "previewAdd", "previewRemove" -> {
                permit(root);
                return preview(c);
            }
            case "assign", "unassign" -> {
                permit(root);
                changeRole(c, c.op.equals("assign"));
            }
            case "TEMP", "PROXY", "REQUEST" -> grant(actor, c, root);
            case "approve", "reject", "withdraw", "revoke" -> process(actor, c, root);
            case "campaign" -> {
                permit(root && guard.stage >= 14);
                check(c.seconds >= 1 && c.seconds <= 365);
                db.schedule(c.tenant, c.app, c.seconds);
                db.campaign(c.tenant, c.app);
            }
            case "keep", "remove" -> {
                permit(root && guard.stage >= 14);
                review(actor, c);
            }
            case "register" -> {
                permit(root && guard.stage >= 15);
                role(c);
                check(
                        c.code != null
                                && c.code.matches("[a-z][a-z0-9-]{1,30}")
                                && Management.valid(c.name));
                db.register(c.tenant, c.role, c.name.strip(), c.code);
            }
            case "toggle" -> {
                permit(root && guard.stage >= 15);
                check(db.toggle(c.tenant, c.app, c.id) == 1);
            }
            case "snapshot" -> {
                permit(root && guard.stage >= 16);
                role(c);
                guard.capture(c.role, c.revision, admin.admin(actor).orElseThrow());
            }
            case "restore" -> {
                permit(root && guard.stage >= 16);
                restore(c, admin.admin(actor).orElseThrow());
            }
            default -> throw Management.invalid();
        }
        guard.verify();
        admin.incrementRevision();
        admin.audit(
                c.revision + 1,
                actor,
                c.tenant,
                c.app,
                c.op,
                "记录 #" + c.id + " · 角色 #" + c.role + " · " + Objects.toString(c.subject, ""));
        return Map.of("revision", c.revision + 1);
    }

    @Transactional
    public void tick() {
        if (guard.stage < 12 || !db.due()) return;
        long revision = admin.lockRevision();
        int expired = db.expire();
        var plans = db.plans();
        for (var plan : plans) {
            db.campaign(plan.tenant(), plan.app());
            db.schedule(plan.tenant(), plan.app(), plan.days());
        }
        if (expired > 0 || !plans.isEmpty()) {
            admin.incrementRevision();
            admin.audit(
                    revision + 1,
                    "system",
                    null,
                    "center",
                    "定期治理",
                    "到期 " + expired + " · 评审 " + plans.size());
        }
    }
}
