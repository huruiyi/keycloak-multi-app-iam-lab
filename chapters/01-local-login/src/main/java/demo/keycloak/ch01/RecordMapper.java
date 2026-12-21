package demo.keycloak.ch01;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
interface RecordMapper extends BaseMapper<RecordEntity> {
    List<BusinessStore.BusinessRecord> visible(String subject, String scope);

    int approve(long id, String subject, String scope);

    boolean approved(long id, String subject, String scope);

    long createDemo(String subject, String title);
}
