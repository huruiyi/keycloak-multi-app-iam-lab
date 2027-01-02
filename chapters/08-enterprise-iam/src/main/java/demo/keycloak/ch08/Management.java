package demo.keycloak.ch08;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@org.springframework.stereotype.Service
@Profile("center")
class Management {
    private final ManagementMapper db;
    private final AuthorizationCenter center;
    private final PolicyEditor editor;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private GovernanceGuard guard;

    Management(ManagementMapper db, AuthorizationCenter center, PolicyEditor editor) {
        this.db = db;
        this.center = center;
        this.editor = editor;
    }

    private String admin(Authentication auth) {
        return db.admin(auth.getName())
                .orElseThrow(
                        () ->
                                new BusinessException(
                                        BusinessException.Kind.DENIED,
                                        "仅权限管理员可使用此工作台，请切换为 iam-admin。"));
    }

    @Transactional(
            readOnly = true,
            isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    Map<String, Object> model(Authentication auth, String app, int tenant) {
        admin(auth);
        var out = new LinkedHashMap<String, Object>();
        out.put("revision", db.revision());
        out.put("tenants", db.tenants());
        out.put("orgs", db.orgs(tenant));
        out.put("modules", db.modules(tenant, app));
        out.put("menus", db.menus(app));
        out.put("actions", db.actions());
        out.put("policies", db.policies(app, tenant));
        out.put("users", db.users(tenant));
        out.put("bindings", db.bindings(tenant, app));
        out.put("posts", db.posts(tenant, app));
        return out;
    }

    @Transactional(
            readOnly = true,
            isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    Map<String, Object> policy(Authentication auth, int id) {
        admin(auth);
        return Map.of(
                "revision",
                db.revision(),
                "grants",
                db.grants(id),
                "packages",
                db.packages(id),
                "inherited",
                db.inherited(id),
                "affected",
                db.affected(id));
    }

    List<Map<String, Object>> usage(Authentication auth, int tenant, int menu, String action) {
        admin(auth);
        return db.usage(tenant, menu, action);
    }

    Decision effective(Authentication auth, String subject, String app, int tenant) {
        admin(auth);
        return center.decide(subject, app, tenant);
    }

    List<Map<String, Object>> events(
            Authentication auth, String app, int tenant, String q, int page) {
        admin(auth);
        return db.events(app, tenant, "%" + q + "%", Math.max(page, 0) * 20);
    }

    record Grant(int menu, String action, String scope, Integer customOrg) {}

    record Menu(
            int id,
            int module,
            String name,
            String folder,
            String code,
            int sortOrder,
            boolean enabled) {}

    record Change(
            String op,
            String app,
            int tenant,
            long revision,
            Integer id,
            String name,
            String code,
            String amount,
            List<Grant> grants,
            List<Integer> ids,
            List<Menu> menus,
            String subject,
            String post,
            Boolean enabled) {}

    record Result(int id, String detail) {}

    @Transactional
    Result change(Authentication auth, Change c) {
        String actor = admin(auth);
        check(
                c.op != null
                        && ("erp".equals(c.app) || "oa".equals(c.app))
                        && c.tenant > 0
                        && c.tenant <= 3);
        long current = db.lockRevision();
        if (c.revision != current) {
            throw new BusinessException(BusinessException.Kind.CONFLICT, "其他页面已更新配置，请刷新后核对变更。");
        }
        boolean global = false;
        String action;
        Result result;
        switch (c.op) {
            case "save", "copy", "newRole", "newPackage" -> {
                action =
                        switch (c.op) {
                            case "save" -> "修改授权";
                            case "copy" -> "复制角色";
                            case "newPackage" -> "新建权限包";
                            default -> "新建角色";
                        };
                check(c.op.startsWith("new") || c.id != null);
                if (guard != null && c.op.equals("save")) guard.capture(c.id, current, actor);
                result = editor.edit(c);
                global = db.isGlobal(result.id);
            }
            case "assign", "post" -> {
                action = c.op.equals("post") ? "岗位授权" : "用户授权";
                result = assign(c);
            }
            case "saveModule" -> {
                check(valid(c.name) && c.id != null);
                global = true;
                if (c.id == 0) {
                    check(c.code != null && c.code.matches("[a-z][a-z0-9_-]{0,39}"));
                    action = "新增模块";
                    int id = db.createModule(c.app, c.code, c.name.strip());
                    db.addModule(c.tenant, id);
                    result = new Result(id, c.name + " · " + c.code);
                } else {
                    action = "修改模块";
                    String old = module(c.id, c.app);
                    db.renameModule(c.name.strip(), c.id);
                    result = new Result(c.id, old + " → " + c.name);
                }
            }
            case "module" -> {
                check(c.id != null && c.enabled != null);
                action = c.enabled ? "开通模块" : "关闭模块";
                String name = module(c.id, c.app);
                if (c.enabled) {
                    db.activate(c.tenant, c.id);
                } else {
                    db.deactivate(c.tenant, c.id);
                }
                result = new Result(c.id, name);
            }
            case "menus" -> {
                action = "维护菜单";
                global = true;
                result = saveMenus(c);
            }
            default -> throw new BusinessException(BusinessException.Kind.INVALID, "未知操作");
        }
        if (guard != null) guard.verify();
        db.incrementRevision();
        db.audit(current + 1, actor, global ? null : c.tenant, c.app, action, result.detail);
        return result;
    }

    private Result assign(Change c) {
        boolean post = c.op.equals("post");
        String key = post ? c.post : c.subject;
        String target = db.target(post, key, c.tenant).orElseThrow(Management::invalid);
        check(c.ids != null);
        var choices = db.options(c.tenant, c.app);
        var selected = choices.stream().filter(r -> c.ids.contains(r.id)).toList();
        check(selected.size() == c.ids.size());
        var old = post ? db.postRoles(c.tenant, key, c.app) : db.userRoles(c.tenant, key, c.app);
        if (post) {
            db.postClear(c.tenant, key, c.app);
            for (Option role : selected) {
                db.postGrant(c.tenant, key, role.id);
            }
        } else {
            db.userClear(c.tenant, key, c.app);
            for (Option role : selected) {
                db.userGrant(c.tenant, key, role.id);
            }
        }
        return new Result(
                0,
                target
                        + " · "
                        + names(choices.stream().filter(r -> old.contains(r.id)).toList())
                        + " → "
                        + names(selected));
    }

    record Option(int id, String name) {}

    private String names(List<Option> opts) {
        return opts.isEmpty()
                ? "无"
                : opts.stream().map(Option::name).collect(Collectors.joining("、"));
    }

    private String module(int id, String app) {
        return db.moduleName(id, app).orElseThrow(Management::invalid);
    }

    private Result saveMenus(Change c) {
        check(c.menus != null && !c.menus.isEmpty() && c.menus.size() <= 2000);
        List<String> changes = new ArrayList<>();
        for (Menu m : c.menus) {
            String label = module(m.module, c.app);
            check(
                    valid(m.name)
                            && valid(m.folder)
                            && m.code != null
                            && m.code.matches("[a-z][a-z0-9_-]{0,39}:[a-z][a-z0-9_-]{0,39}"));
            if (m.id == 0) {
                db.insertMenu(
                        m.module, m.name.strip(), m.folder.strip(), m.code, m.sortOrder, m.enabled);
            } else {
                // 编码用于接口映射及业务数据关联，移动或改名时不变。
                check(
                        db.updateMenu(
                                        m.module,
                                        m.name.strip(),
                                        m.folder.strip(),
                                        m.sortOrder,
                                        m.enabled,
                                        m.id,
                                        m.code,
                                        c.app)
                                == 1);
            }
            changes.add(label + "/" + m.folder + "/" + m.name + " · " + (m.enabled ? "启用" : "停用"));
        }
        return new Result(0, String.join("，", changes));
    }

    static boolean valid(String s) {
        return s != null && !s.isBlank() && s.length() <= 48;
    }

    static void check(boolean condition) {
        if (!condition) {
            throw invalid();
        }
    }

    static BusinessException invalid() {
        return new BusinessException(BusinessException.Kind.INVALID, "配置项无效，请核对租户、应用和授权范围。");
    }
}
