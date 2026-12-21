package demo.keycloak.ch06;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
interface RecordMapper extends BaseMapper<RecordEntity> {
    List<BusinessStore.BusinessRecord> visible(
            long tenant, long organization, List<Long> memberOrgs, String subject, String scope);

    int approve(
            long id,
            long tenant,
            long organization,
            List<Long> memberOrgs,
            String subject,
            String scope);

    boolean approved(
            long id,
            long tenant,
            long organization,
            List<Long> memberOrgs,
            String subject,
            String scope);
}
