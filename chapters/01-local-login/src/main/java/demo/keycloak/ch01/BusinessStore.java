package demo.keycloak.ch01;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import demo.keycloak.ch01.Permissions.Scope;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
class BusinessStore {
    private final AccountMapper accounts;
    private final RecordMapper records;

    BusinessStore(AccountMapper accounts, RecordMapper records) {
        this.accounts = accounts;
        this.records = records;
    }

    Account requireEnabled(String subject) {
        return java.util.Optional.ofNullable(
                        accounts.selectOne(
                                Wrappers.<AccountEntity>lambdaQuery()
                                        .eq(AccountEntity::getSubject, subject)
                                        .eq(AccountEntity::getEnabled, true)))
                .map(Account::from)
                .orElseThrow(
                        () -> new BusinessException(BusinessException.Kind.DENIED, "应用账号未开通或已停用"));
    }

    List<BusinessRecord> records(String subject, Scope scope) {
        return records.visible(subject, scope.name());
    }

    long createDemo(String subject, String title) {
        return records.createDemo(subject, title);
    }

    @org.springframework.transaction.annotation.Transactional
    boolean approve(long id, String subject, Scope scope) {
        int changed = records.approve(id, subject, scope.name());
        if (changed > 0) {
            return true;
        }
        // 只在相同授权范围内判断重复审核，其他单据仍按不存在处理。
        boolean approved = records.approved(id, subject, scope.name());
        if (!approved) {
            throw new BusinessException(BusinessException.Kind.MISSING, "业务单据不存在或不在授权数据范围内");
        }
        return false;
    }

    record Account(long id, String subject, String username, String realName, boolean enabled) {
        static Account from(AccountEntity row) {
            return new Account(
                    row.getId(),
                    row.getSubject(),
                    row.getUsername(),
                    row.getRealName(),
                    row.getEnabled());
        }
    }

    record BusinessRecord(long id, long tenantId, long orgId, String title, String status) {}
}
