# 第 13 章 · 权限申请与多级审批

以一个权限申请验证申请人、主管与管理员分离，以及只有最终复核才产生的限时权限。

## 独立启动

在本目录执行 `docker compose up --build -d`，等待身份服务与三个应用就绪。章间不需要互相启动。当前章与 CH08 共用仓库内的 Spring Boot 源码和登录主题，使用自己的数据库卷、网络、Realm 导入文件与会话。

| 入口 | 实验身份 |
|---|---|
| [权限中心](http://localhost:31133/) · [治理工作台](http://localhost:31133/governance) | iam-admin、zhangsan、lisi |
| [ERP](http://localhost:31131/) · [OA](http://localhost:31132/) | zhangsan、lisi |
| [Keycloak](http://localhost:31130/ch13/admin/) | admin |

仅用于本地学习。预置密码与用户名相同，各身份分别使用独立浏览器上下文。登录后从页面顶部打开“权限治理”，企业选北辰科技。普通成员无法使用旧管理台的管理员功能，仍可通过顶部链接打开本人治理入口。

## 动手验证 · 权限申请

1. 用李四申请库存管理员并填写期限和原因。张三登录同企业完成初审。此时李四仍无该角色。
2. 管理员完成复核，验证角色生效。另建申请测试驳回和申请人撤回。已生效授权可以提前回收。

演示链为业务专员自助申请、业务主管初审、权限管理员复核，按当前企业任职校验。仅处理角色申请，不引入通用业务审批引擎。

## 代码与验收

- [核心实现](../08-enterprise-iam/src/main/java/demo/keycloak/ch08/GovernanceService.java) · [数据查询](../08-enterprise-iam/src/main/resources/mapper/GovernanceMapper.xml) · [前端](../../frontend/governance.ts)
- [Compose](compose.yml) · [Realm](realms/demo-realm.json) · [浏览器与接口用例](../../scripts/governance-test.mjs)
- 手工练习完成后执行 `docker compose down`，保留本章数据。释放端口后，在仓库根目录运行 `./scripts/verify-governance.ps1 -Chapters 13`，会构建本地 JAR 并创建全新的隔离测试环境，结束后清理该轮容器与专用卷。
