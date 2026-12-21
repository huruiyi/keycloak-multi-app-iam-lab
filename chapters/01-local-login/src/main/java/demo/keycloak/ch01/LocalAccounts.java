package demo.keycloak.ch01;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class LocalAccounts {
    private final AccountMapper users;

    LocalAccounts(AccountMapper users) {
        this.users = users;
    }

    UserDetails load(String username) {
        var account =
                users.selectOne(
                        Wrappers.<AccountEntity>lambdaQuery()
                                .eq(AccountEntity::getUsername, username));
        if (account == null) {
            throw new UsernameNotFoundException(username);
        }
        return User.withUsername(account.getUsername())
                .password(account.getPasswordHash())
                .disabled(!account.getEnabled())
                .authorities("LOCAL_USER")
                .build();
    }

    @Transactional
    public void seed(String user, String hash, String app) {
        users.seed(user, hash);
        users.seedRole(user, app);
    }
}
