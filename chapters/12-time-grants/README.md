# 第 12 章 · 临时权限、代理授权与自动回收

验证到期授权、委托人主动收回，以及委托人失去来源角色后的失效。

## 独立启动

在本目录执行 `docker compose up --build -d`，等待身份服务与三个应用就绪。章间不需要互相启动。当前章与 CH08 共用仓库内的 Spring Boot 源码和登录主题，使用自己的数据库卷、网络、Realm 导入文件与会话。

| 入口 | 实验身份 |
|---|---|
| [权限中心](http://localhost:31123/) · [治理工作台](http://localhost:31123/governance) | iam-admin、zhangsan、lisi |
| [ERP](http://localhost:31121/) · [OA](http://localhost:31122/) | zhangsan、lisi |
| [Keycloak](http://localhost:31120/ch12/admin/) | admin |

仅用于本地学习。预置密码与用户名相同，各身份分别使用独立浏览器上下文。登录后从页面顶部打开“权限治理”，企业选北辰科技。普通成员无法使用旧管理台的管理员功能，仍可通过顶部链接打开本人治理入口。

## 动手验证 · 限时与代理

1. 管理员给李四临时授予库存管理员 30 秒。刷新 ERP，等待截止时刻后重新读取。
2. 以张三登录，选择代理本人直接角色，将采购主管代理给李四。确认生效后主动收回。非本人直接角色不得转授。

有效期取数据库时钟，过期记录即使未清理也不参与决策。后台每 3 秒清理，单次最长 30 天。代理不能继续转授。

## 代码与验收

- [核心实现](../08-enterprise-iam/src/main/java/demo/keycloak/ch08/GovernanceJobs.java) · [数据查询](../08-enterprise-iam/src/main/resources/mapper/GovernanceMapper.xml) · [前端](../../frontend/governance.ts)
- [Compose](compose.yml) · [Realm](realms/demo-realm.json) · [浏览器与接口用例](../../scripts/governance-test.mjs)
- 手工练习完成后执行 `docker compose down`，保留本章数据。释放端口后，在仓库根目录运行 `./scripts/verify-governance.ps1 -Chapters 12`，会构建本地 JAR 并创建全新的隔离测试环境，结束后清理该轮容器与专用卷。
