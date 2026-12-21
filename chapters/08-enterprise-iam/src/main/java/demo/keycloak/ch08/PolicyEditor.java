package demo.keycloak.ch08;

import static demo.keycloak.ch08.Management.Change;
import static demo.keycloak.ch08.Management.Result;
import static demo.keycloak.ch08.Management.check;
import static demo.keycloak.ch08.Management.valid;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import tools.jackson.databind.json.JsonMapper;

@Service
@Profile("center")
class PolicyEditor {
    private final PolicyMapper db;
    private final JsonMapper mapper;

    PolicyEditor(PolicyMapper db, JsonMapper mapper) {
        this.db = db;
        this.mapper = mapper;
    }

    record Policy(int id, String name, Integer tenant, String amount) {}

    Result edit(Change c) {
        if (c.op().startsWith("new")) {
            check(valid(c.name()));
            int id = create(c, c.op().equals("newPackage") ? null : c.tenant(), "HIDDEN");
            return new Result(id, c.name());
        }
        Policy p = db.policy(c.id(), c.app(), c.tenant()).orElseThrow(Management::invalid);
        if (c.op().equals("copy")) {
            check(p.tenant != null && valid(c.name()));
            int id = create(c, p.tenant, p.amount);
            db.copyGrants(id, p.id);
            db.copyPackages(id, p.id);
            return new Result(id, p.name + " → " + c.name());
        }
        check(
                c.grants() != null
                        && c.grants().size() <= 50000
                        && c.ids() != null
                        && valid(c.name()));
        check(p.tenant != null || (c.ids().isEmpty() && "HIDDEN".equals(c.amount())));
        var log = new StringBuilder(p.name);
        if (!p.name.equals(c.name())) {
            log.append(" → ").append(c.name());
        }
        if (!p.amount.equals(c.amount())) {
            log.append(" · 金额 ").append(p.amount).append(" → ").append(c.amount());
        }
        db.rename(c.name().strip(), c.amount(), c.id());
        var prev = db.packages(p.id);
        if (!prev.equals(c.ids().stream().sorted().toList())) {
            log.append(" · 权限包 ").append(prev).append(" → ").append(c.ids());
            db.clearPackages(p.id);
            for (int id : c.ids()) {
                check(db.linkPackage(p.id, id, c.app()) == 1);
            }
        }
        if (!c.grants().isEmpty()) {
            apply(c, p, log);
        }
        return new Result(p.id, log.toString());
    }

    private int create(Change c, Integer tenant, String amount) {
        return db.create(c.app(), tenant, c.name().strip(), amount);
    }

    // 整批校验后只更新差异项，空范围表示撤销。调用方持有版本行锁。
    private void apply(Change c, Policy p, StringBuilder log) {
        db.prepareGrants();
        db.loadGrants(mapper.writeValueAsString(c.grants()));
        var diff = db.diff(p.id, c.app(), p.tenant);
        check(diff.size() == c.grants().size());
        db.revoke(p.id);
        db.apply(p.id);
        log.append(" · ").append(diff.size()).append(" 项\n").append(String.join("\n", diff));
    }
}
