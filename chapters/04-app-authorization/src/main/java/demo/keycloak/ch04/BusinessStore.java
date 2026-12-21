package demo.keycloak.ch04;

import java.util.List;

import demo.keycloak.ch04.Permissions.Scope;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class BusinessStore {
    private final AccountMapper accounts;
    private final RecordMapper records;

    BusinessStore(AccountMapper accounts, RecordMapper records) {
        this.accounts = accounts;
        this.records = records;
    }

    Account map(String subject, String username, String name) {
        accounts.provision(subject, username, name);
        return requireEnabled(subject);
    }

    Account requireEnabled(String subject) {
        return java.util.Optional.ofNullable(accounts.selectOne(Wrappers.<AccountEntity>lambdaQuery()
                        .eq(AccountEntity::getSubject, subject)
                        .eq(AccountEntity::getEnabled, true))).map(Account::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "应用账号未开通或已停用"));
    }

    List<Account> accounts() {
        return accounts.selectList(Wrappers.<AccountEntity>lambdaQuery().orderByAsc(AccountEntity::getId))
                .stream().map(Account::from).toList();
    }

    void setEnabled(String subject, boolean enabled) {
        int changed = accounts.update(Wrappers.<AccountEntity>lambdaUpdate()
                .eq(AccountEntity::getSubject, subject).set(AccountEntity::getEnabled, enabled));
        if (changed == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "应用账号不存在");
        }
    }

    List<BusinessRecord> records(String subject, Scope scope) {
        return records.visible(subject, scope.name());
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
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "业务单据不存在或不在授权数据范围内");
        }
        return false;
    }

    record Account(long id, String subject, String username, String realName, boolean enabled) {
        static Account from(AccountEntity row) {
            return new Account(row.getId(), row.getSubject(), row.getUsername(), row.getRealName(), row.getEnabled());
        }
    }

    record BusinessRecord(long id, long tenantId, long orgId, String title, String status) {}
}
