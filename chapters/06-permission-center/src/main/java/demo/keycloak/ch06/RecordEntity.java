package demo.keycloak.ch06;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("business_record")
class RecordEntity {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;
    private Long orgId;
    private String ownerSubject;
    private String title;
    private String status;

    public Long getId() {
        return id;
    }

    public Long getTenantId() {
        return tenantId;
    }

    public Long getOrgId() {
        return orgId;
    }

    public String getOwnerSubject() {
        return ownerSubject;
    }

    public String getTitle() {
        return title;
    }

    public String getStatus() {
        return status;
    }
}
