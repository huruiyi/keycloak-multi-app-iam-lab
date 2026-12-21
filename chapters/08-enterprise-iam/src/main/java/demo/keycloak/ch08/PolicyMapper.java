package demo.keycloak.ch08;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Optional;

@Mapper
interface PolicyMapper {
    Optional<PolicyEditor.Policy> policy(int id, String app, int tenant);

    int copyGrants(int id, int source);

    int copyPackages(int id, int source);

    int rename(String name, String amount, int id);

    List<Integer> packages(int id);

    int clearPackages(int id);

    int linkPackage(int role, int id, String app);

    Integer create(String app, Integer tenant, String name, String amount);

    int prepareGrants();

    int loadGrants(String grants);

    List<String> diff(int role, String app, Integer tenant);

    int revoke(int role);

    int apply(int role);
}
