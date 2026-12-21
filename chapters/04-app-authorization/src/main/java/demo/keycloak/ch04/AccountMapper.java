package demo.keycloak.ch04;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
interface AccountMapper extends BaseMapper<AccountEntity> {
    int provision(String subject, String username, String name);
}
