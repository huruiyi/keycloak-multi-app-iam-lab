package demo.keycloak.ch08;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Mapper
interface ManagementMapper {
    List<Map<String, Object>> tenants();

    List<Map<String, Object>> orgs(int tenant);

    List<Map<String, Object>> modules(int tenant, String app);

    List<Map<String, Object>> menus(String app);

    List<Map<String, Object>> actions();

    List<Map<String, Object>> policies(String app, int tenant);

    List<Map<String, Object>> users(int tenant);

    List<Map<String, Object>> bindings(int tenant, String app);

    List<Map<String, Object>> posts(int tenant, String app);

    List<Map<String, Object>> grants(int id);

    List<Map<String, Object>> packages(int id);

    List<Map<String, Object>> inherited(int id);

    List<Map<String, Object>> affected(int id);

    List<Map<String, Object>> usage(int tenant, int menu, String action);

    List<Map<String, Object>> events(String app, int tenant, String search, int offset);

    List<Integer> postRoles(int tenant, String key, String app);

    int postClear(int tenant, String key, String app);

    int postGrant(int tenant, String key, int role);

    List<Integer> userRoles(int tenant, String key, String app);

    int userClear(int tenant, String key, String app);

    int userGrant(int tenant, String key, int role);

    int activate(int tenant, int module);

    int deactivate(int tenant, int module);

    Optional<String> admin(String sub);

    Long revision();

    Long lockRevision();

    Boolean isGlobal(int id);

    Integer createModule(String app, String code, String name);

    int addModule(int tenant, int module);

    int renameModule(String name, int id);

    int incrementRevision();

    int audit(
            long revision, String actor, Integer tenant, String app, String action, String detail);

    Optional<String> target(boolean post, String key, int t);

    List<Management.Option> options(int tenant, String app);

    Optional<String> moduleName(int id, String app);

    int insertMenu(int module, String name, String folder, String code, int sort, boolean enabled);

    int updateMenu(
            int module,
            String name,
            String folder,
            int sort,
            boolean enabled,
            int id,
            String code,
            String app);
}
