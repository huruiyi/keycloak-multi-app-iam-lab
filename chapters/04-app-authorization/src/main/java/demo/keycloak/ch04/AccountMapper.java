package demo.keycloak.ch04;

import org.apache.ibatis.annotations.Mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

@Mapper
interface AccountMapper extends BaseMapper<AccountEntity> {
    int provision(String subject, String username, String name);
}
