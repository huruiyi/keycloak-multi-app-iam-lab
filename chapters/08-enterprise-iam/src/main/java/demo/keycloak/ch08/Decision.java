package demo.keycloak.ch08;

import java.util.List;
import java.util.Map;

record Decision(
        String subject,
        String username,
        String name,
        String app,
        int tenant,
        int org,
        List<Choice> tenants,
        List<Choice> departments,
        List<Integer> subtree,
        List<String> roles,
        List<Menu> menus,
        Map<String, List<Rule>> rules,
        long revision) {
    record Choice(int id, String name) {}

    record Menu(String code, String name, String module, String moduleCode, String folder) {}

    record Rule(String scope, Integer customOrg, String amount, String source) {}

    // 对每个操作独立合并多角色授权。本人、所属部门和指定部门可能交叉。
    boolean allows(String menu, String action, String owner, int department) {
        return field(menu, action, owner, department) >= 0;
    }

    int field(String menu, String action, String owner, int department) {
        int level = -1;
        for (Rule r : rules.getOrDefault(menu + ":" + action, List.of())) {
            boolean match =
                    switch (r.scope) {
                        case "OWN" -> subject.equals(owner);
                        case "DEPT" -> org == department;
                        case "TREE" -> subtree.contains(department);
                        case "CUSTOM" -> r.customOrg != null && r.customOrg == department;
                        case "TENANT" -> true;
                        default -> false;
                    };
            if (match) {
                level =
                        Math.max(
                                level,
                                switch (r.amount) {
                                    case "EDIT" -> 2;
                                    case "VIEW" -> 1;
                                    default -> 0;
                                });
            }
        }
        return level;
    }

    void require(String menu, String action) {
        if (!rules.containsKey(menu + ":" + action)) {
            throw new BusinessException(BusinessException.Kind.DENIED, "没有此操作权限，请联系管理员。");
        }
    }
}
