package demo.keycloak.ch07;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import org.springframework.stereotype.Service;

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
