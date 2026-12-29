package demo.keycloak.ch03;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
class BusinessStore {
    private final AccountMapper accounts;

    BusinessStore(AccountMapper accounts) {
        this.accounts = accounts;
    }

    Account map(String subject, String username, String name) {
        accounts.provision(subject, username, name);
        return requireEnabled(subject);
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

    List<Account> accounts() {
        return accounts
                .selectList(Wrappers.<AccountEntity>lambdaQuery().orderByAsc(AccountEntity::getId))
                .stream()
                .map(Account::from)
                .toList();
    }

    void setEnabled(String subject, boolean enabled) {
        int changed =
                accounts.update(
                        Wrappers.<AccountEntity>lambdaUpdate()
                                .eq(AccountEntity::getSubject, subject)
                                .set(AccountEntity::getEnabled, enabled));
        if (changed == 0) {
            throw new BusinessException(BusinessException.Kind.MISSING, "应用账号不存在");
        }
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
}
