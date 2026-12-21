package demo.keycloak.ch08;

import org.apache.ibatis.annotations.Mapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Mapper
interface DocumentMapper {
    record Layout(
            String titleLabel, String amountLabel, String example, String kind, String fields) {}

    Optional<DocumentMapper.Layout> layout(String code);

    int remove(
            int tenant, String code, long id, int version, String previous, int org, String owner);

    int edit(
            int tenant,
            String code,
            long id,
            int version,
            String previous,
            int org,
            String owner,
            String details,
            String title,
            BigDecimal money,
            boolean workflow);

    int review(
            int tenant,
            String code,
            long id,
            int version,
            String previous,
            int org,
            String owner,
            String status,
            String actor);

    List<Documents.Doc> documents(int tenant, String code);

    int insert(
            int tenant,
            int org,
            String code,
            String subject,
            String author,
            String title,
            BigDecimal amount,
            String details);

    Optional<Documents.Doc> document(int tenant, String code, long id);
}
