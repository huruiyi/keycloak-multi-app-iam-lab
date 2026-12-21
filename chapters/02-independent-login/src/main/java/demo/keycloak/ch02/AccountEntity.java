package demo.keycloak.ch02;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("sys_user")
class AccountEntity {
    @TableId(type = IdType.AUTO)
    private Long id;

    private String subject;
    private String username;
    private String realName;
    private Boolean enabled;
    private String passwordHash;

    public Long getId() {
        return id;
    }

    public String getSubject() {
        return subject;
    }

    public String getUsername() {
        return username;
    }

    public String getRealName() {
        return realName;
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public String getPasswordHash() {
        return passwordHash;
    }
}
