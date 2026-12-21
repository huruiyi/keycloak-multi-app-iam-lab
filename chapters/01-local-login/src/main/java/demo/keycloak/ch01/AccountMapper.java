package demo.keycloak.ch01;

import org.apache.ibatis.annotations.Mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

@Mapper
interface AccountMapper extends BaseMapper<AccountEntity> {
    int seed(String user, String hash);

    int seedRole(String user, String app);
}
