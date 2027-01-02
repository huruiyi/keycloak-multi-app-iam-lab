package demo.keycloak.ch08;

import jakarta.servlet.http.HttpSession;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@org.springframework.stereotype.Service
@Profile("!center")
class Documents {
    private final DocumentMapper db;
    private final CenterClient center;

    private final JsonMapper json;

    Documents(DocumentMapper db, CenterClient center, JsonMapper json) {
        this.db = db;
        this.center = center;
        this.json = json;
    }

    private BusinessLayout layout(String code, String action) {
        var layout = BusinessLayout.load(db, json, code);
        if (!layout.supports(action)) {
            throw new BusinessException(BusinessException.Kind.DENIED, "此列表不支持该操作。");
        }
        return layout;
    }

    Decision me(Authentication auth, HttpSession session) {
        return center.authorize(auth, (Long) session.getAttribute("tenant"));
    }

    Decision switchTenant(Authentication auth, HttpSession session, long tenant) {
        if (tenant <= 0) {
            throw denied();
        }
        var d = center.authorize(auth, tenant);
        session.setAttribute("tenant", tenant);
        return d;
    }

    private Decision authorize(
            Authentication auth, HttpSession session, int tenant, String code, String action) {
        var d = me(auth, session);
        if (d.tenant() != tenant) {
            throw new BusinessException(BusinessException.Kind.CONFLICT, "租户已切换，请刷新页面。");
        }
        d.require(code, "read");
        d.require(code, action);
        return d;
    }

    record Input(String title, BigDecimal amount, Map<String, String> details) {}

    record Doc(
            long id,
            int org,
            String subject,
            String author,
            String title,
            BigDecimal amount,
            String status,
            String reviewer,
            int version,
            String details) {}

    record Row(
            long id,
            int org,
            String author,
            String title,
            BigDecimal amount,
            String status,
            String reviewer,
            int version,
            Map<String, String> details,
            boolean editAmount,
            List<String> actions) {}

    @org.springframework.beans.factory.annotation.Value("${demo.stage:8}")
    private int stage;

    static DocumentMapper.Scope scope(Decision d, String permission) {
        var orgs = new java.util.TreeSet<Integer>();
        boolean all = false, own = false;
        for (var rule : d.rules().getOrDefault(permission, List.of())) {
            switch (rule.scope()) {
                case "TENANT" -> all = true;
                case "OWN" -> own = true;
                case "TREE" -> orgs.addAll(d.subtree());
                case "DEPT" -> orgs.add(d.org());
                case "CUSTOM" -> {
                    if (rule.customOrg() != null) orgs.add(rule.customOrg());
                }
            }
        }
        return new DocumentMapper.Scope(all, own, List.copyOf(orgs));
    }

    private DocumentMapper.Query query(
            Decision d, String code, boolean export, int page, String q, String status) {
        Management.check(
                page >= 0 && page <= 1000000 && q.length() <= 120 && status.length() <= 20);
        return new DocumentMapper.Query(
                d.tenant(),
                d.subject(),
                code,
                scope(d, code + ":read"),
                export ? scope(d, code + ":export") : null,
                q.strip(),
                status,
                page * 12);
    }

    private List<Row> list(
            Decision d, String code, BusinessLayout layout, DocumentMapper.Query query) {
        boolean export = query.download() != null;
        var docs = stage >= 10 ? db.visible(query) : db.documents(d.tenant(), code);
        List<Row> result = new ArrayList<>();
        for (Doc doc : docs) {
            int amount = d.field(code, "read", doc.subject, doc.org);
            if (export) {
                amount = Math.min(amount, d.field(code, "export", doc.subject, doc.org));
            }
            if (amount < 0) {
                continue;
            }
            var allowed =
                    List.of("update", "delete", "approve", "reject").stream()
                            .filter(
                                    action ->
                                            available(layout, doc, action)
                                                    && d.allows(code, action, doc.subject, doc.org))
                            .toList();
            result.add(
                    new Row(
                            doc.id,
                            doc.org,
                            doc.author,
                            doc.title,
                            amount > 0 && layout.amountLabel() != null ? doc.amount : null,
                            layout.workflow() ? doc.status : null,
                            layout.workflow() ? doc.reviewer : null,
                            doc.version,
                            json.readValue(
                                    doc.details, new TypeReference<Map<String, String>>() {}),
                            amount > 0
                                    && layout.amountLabel() != null
                                    && d.field(code, "update", doc.subject, doc.org) == 2,
                            export ? List.of() : allowed));
        }
        return result;
    }

    @Transactional(
            readOnly = true,
            isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    Map<String, Object> records(
            Authentication auth,
            HttpSession session,
            String code,
            int tenant,
            int page,
            String q,
            String status) {
        Decision d = authorize(auth, session, tenant, code, "read");
        var template = layout(code, "read");
        Map<String, Integer> operations = new LinkedHashMap<>();
        int read = d.field(code, "read", d.subject(), d.org());
        for (var action : List.of("create", "import")) {
            int field = d.field(code, action, d.subject(), d.org());
            if (template.supports(action) && field >= 0 && read >= 0) {
                operations.put(action, read == 0 || template.amountLabel() == null ? 0 : field);
            }
        }
        if (d.rules().containsKey(code + ":export")) {
            operations.put("export", 0);
        }
        var query = query(d, code, false, page, q, status);
        var rows = list(d, code, template, query);
        return Map.of(
                "rows",
                rows,
                "total",
                stage >= 10 ? db.countVisible(query) : rows.size(),
                "operations",
                operations,
                "revision",
                d.revision(),
                "template",
                template);
    }

    List<Row> export(Authentication auth, HttpSession session, String code, int tenant) {
        var d = authorize(auth, session, tenant, code, "export");
        return list(d, code, layout(code, "export"), query(d, code, true, 0, "", ""));
    }

    private static boolean available(BusinessLayout layout, Doc doc, String action) {
        if (!layout.supports(action)) {
            return false;
        }
        if (!layout.workflow()) {
            return true;
        }
        return "OPEN".equals(doc.status)
                || ("REJECTED".equals(doc.status) && Set.of("update", "delete").contains(action));
    }

    private String validate(BusinessLayout layout, Input data) {
        if (data == null
                || data.title == null
                || data.title.isBlank()
                || data.title.length() > 120
                || (data.amount != null
                        && (layout.amountLabel() == null
                                || data.amount.signum() < 0
                                || data.amount.scale() > 2
                                || data.amount.precision() > 15))) {
            throw new BusinessException(BusinessException.Kind.INVALID, "请核对名称及金额字段。");
        }
        return json.writeValueAsString(layout.validate(data.details));
    }

    void create(Authentication auth, HttpSession session, String code, int tenant, Input data) {
        insert(
                authorize(auth, session, tenant, code, "create"),
                layout(code, "create"),
                code,
                "create",
                data);
    }

    @Transactional
    void batch(
            Authentication auth, HttpSession session, String code, int tenant, List<Input> rows) {
        var d = authorize(auth, session, tenant, code, "import");
        if (rows.isEmpty() || rows.size() > 200) {
            throw new BusinessException(BusinessException.Kind.INVALID, "每次导入 1 到 200 条。");
        }
        var template = layout(code, "import");
        for (var row : rows) {
            insert(d, template, code, "import", row);
        }
    }

    private void insert(Decision d, BusinessLayout layout, String code, String action, Input data) {
        String details = validate(layout, data);
        int field = d.field(code, action, d.subject(), d.org());
        int read = d.field(code, "read", d.subject(), d.org());
        if (field < 0 || read < 0 || (data.amount != null && (field < 2 || read == 0))) {
            throw denied();
        }
        db.insert(
                d.tenant(),
                d.org(),
                code,
                d.subject(),
                d.name(),
                data.title.strip(),
                data.amount == null ? BigDecimal.ZERO : data.amount,
                details);
    }

    void edit(
            Authentication auth,
            HttpSession session,
            String code,
            long id,
            int tenant,
            int version,
            Input input) {
        modify(
                authorize(auth, session, tenant, code, "update"),
                code,
                id,
                version,
                "update",
                input);
    }

    void delete(
            Authentication auth,
            HttpSession session,
            String code,
            long id,
            int tenant,
            int version) {
        modify(authorize(auth, session, tenant, code, "delete"), code, id, version, "delete", null);
    }

    void approve(
            Authentication auth,
            HttpSession session,
            String code,
            long id,
            String action,
            int tenant,
            int version) {
        modify(authorize(auth, session, tenant, code, action), code, id, version, action, null);
    }

    private void modify(Decision d, String code, long id, int version, String action, Input data) {
        var layout = layout(code, action);
        var doc = db.document(d.tenant(), code, id).orElseThrow(Documents::denied);
        int field = d.field(code, action, doc.subject, doc.org);
        int read = d.field(code, "read", doc.subject, doc.org);
        if (read < 0
                || field < 0
                || (data != null && data.amount != null && (field < 2 || read == 0))) {
            throw denied();
        }
        if (!available(layout, doc, action) || doc.version != version) {
            throw stale();
        }
        int changed =
                switch (action) {
                    case "delete" ->
                            db.remove(
                                    d.tenant(),
                                    code,
                                    id,
                                    version,
                                    doc.status,
                                    doc.org,
                                    doc.subject);
                    case "update" ->
                            db.edit(
                                    d.tenant(),
                                    code,
                                    id,
                                    version,
                                    doc.status,
                                    doc.org,
                                    doc.subject,
                                    validate(layout, data),
                                    data.title.strip(),
                                    data.amount == null ? doc.amount : data.amount,
                                    layout.workflow());
                    case "approve", "reject" ->
                            db.review(
                                    d.tenant(),
                                    code,
                                    id,
                                    version,
                                    doc.status,
                                    doc.org,
                                    doc.subject,
                                    action.equals("approve") ? "APPROVED" : "REJECTED",
                                    d.name());
                    default -> throw denied();
                };
        if (changed != 1) {
            throw stale();
        }
    }

    private static BusinessException stale() {
        return new BusinessException(BusinessException.Kind.CONFLICT, "记录已变化，请刷新页面后核对。");
    }

    private static BusinessException denied() {
        return new BusinessException(BusinessException.Kind.DENIED, "当前账号没有该数据或字段的操作权限。");
    }
}
