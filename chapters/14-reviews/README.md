# 第 14 章 · 权限盘点与定期评审

核对有效角色与直接授权的差别，评审人可保留或收回直接身份绑定。

## 独立启动

在本目录执行 `docker compose up --build -d`，等待身份服务与三个应用就绪。章间不需要互相启动。当前章与 CH08 共用仓库内的 Spring Boot 源码和登录主题，使用自己的数据库卷、网络、Realm 导入文件与会话。

| 入口 | 实验身份 |
|---|---|
| [权限中心](http://localhost:31143/) · [治理工作台](http://localhost:31143/governance) | iam-admin、zhangsan、lisi |
| [ERP](http://localhost:31141/) · [OA](http://localhost:31142/) | zhangsan、lisi |
| [Keycloak](http://localhost:31140/ch14/admin/) | admin |

仅用于本地学习。预置密码与用户名相同，各身份分别使用独立浏览器上下文。登录后从页面顶部打开“权限治理”，企业选北辰科技。普通成员无法使用旧管理台的管理员功能，仍可通过顶部链接打开本人治理入口。

## 动手验证 · 盘点与评审

1. 给李四增加库存管理员，在评审页填写 30 天并立即盘点。再次发起时，同一项未完成复核不重复创建。
2. 选择对应记录，填写原因并收回。确认 ERP 菜单变化和历史结论。尝试评审自己的授权，操作应被拒绝。

每个企业和应用各存一个复评周期。周期到达后由后台任务创建下一轮，过期查验不会取消岗位等其他来源。单管理员环境下本人的授权需另一管理员评审。

## 代码与验收

- [核心实现](../08-enterprise-iam/src/main/java/demo/keycloak/ch08/GovernanceJobs.java) · [数据查询](../08-enterprise-iam/src/main/resources/mapper/GovernanceMapper.xml) · [前端](../../frontend/governance.ts)
- [Compose](compose.yml) · [Realm](realms/demo-realm.json) · [浏览器与接口用例](../../scripts/governance-test.mjs)
- 手工练习完成后执行 `docker compose down`，保留本章数据。释放端口后，在仓库根目录运行 `./scripts/verify-governance.ps1 -Chapters 14`，会构建本地 JAR 并创建全新的隔离测试环境，结束后清理该轮容器与专用卷。
