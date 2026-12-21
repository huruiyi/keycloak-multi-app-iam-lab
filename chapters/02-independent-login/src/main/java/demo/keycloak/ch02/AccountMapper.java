package demo.keycloak.ch02;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
interface AccountMapper extends BaseMapper<AccountEntity> {
    int seed(String user, String hash);

    int seedRole(String user, String app);
}
