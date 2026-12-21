package demo.keycloak.ch06;

import demo.keycloak.ch06.Permissions.Scope;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Profile("!center")
class BusinessStore {
    private final RecordMapper records;

    BusinessStore(RecordMapper records) {
        this.records = records;
    }

    List<BusinessRecord> records(
            long tenant, long organization, List<Long> memberOrgs, String subject, Scope scope) {
        return records.visible(
                tenant,
                organization,
                memberOrgs.isEmpty() ? List.of(-1L) : memberOrgs,
                subject,
                scope.name());
    }

    @org.springframework.transaction.annotation.Transactional
    boolean approve(
            long id,
            long tenant,
            long organization,
            List<Long> memberOrgs,
            String subject,
            Scope scope) {
        int changed =
                records.approve(
                        id,
                        tenant,
                        organization,
                        memberOrgs.isEmpty() ? List.of(-1L) : memberOrgs,
                        subject,
                        scope.name());
        if (changed > 0) {
            return true;
        }
        // 只在相同授权范围内判断重复审核，其他单据仍按不存在处理。
        boolean approved =
                records.approved(
                        id,
                        tenant,
                        organization,
                        memberOrgs.isEmpty() ? List.of(-1L) : memberOrgs,
                        subject,
                        scope.name());
        if (!approved) {
            throw new BusinessException(BusinessException.Kind.MISSING, "业务单据不存在或不在授权数据范围内");
        }
        return false;
    }

    record BusinessRecord(long id, long tenantId, long orgId, String title, String status) {}
}
