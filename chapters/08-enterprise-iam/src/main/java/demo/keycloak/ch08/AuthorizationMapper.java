package demo.keycloak.ch08;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Optional;

@Mapper
interface AuthorizationMapper {
    record RuleRow(
            String code,
            String name,
            String module,
            String moduleCode,
            String folder,
            String action,
            String scope,
            Integer customOrg,
            String amount,
            String source) {}

    List<AuthorizationMapper.RuleRow> rules(int t, String s, String app);

    Optional<AuthorizationCenter.Member> member(String sub, int tenant);

    List<Decision.Choice> tenants(String s);

    List<Decision.Choice> departments(int t);

    List<Integer> subtree(int org, int tenant);

    List<String> roles(String s, int t, String app);
}
