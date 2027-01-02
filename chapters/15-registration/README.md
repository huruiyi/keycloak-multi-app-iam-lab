# 第 15 章 · 应用注册与统一接入管理

以现有 SSO 会话注册受控应用入口，按企业、应用和角色校验访问。

## 独立启动

在本目录执行 `docker compose up --build -d`，等待身份服务与三个应用就绪。章间不需要互相启动。当前章与 CH08 共用仓库内的 Spring Boot 源码和登录主题，使用自己的数据库卷、网络、Realm 导入文件与会话。

| 入口 | 实验身份 |
|---|---|
| [权限中心](http://localhost:31153/) · [治理工作台](http://localhost:31153/governance) | iam-admin、zhangsan、lisi |
| [ERP](http://localhost:31151/) · [OA](http://localhost:31152/) | zhangsan、lisi |
| [Keycloak](http://localhost:31150/ch15/admin/) | admin |

仅用于本地学习。预置密码与用户名相同，各身份分别使用独立浏览器上下文。登录后从页面顶部打开“权限治理”，企业选北辰科技。普通成员无法使用旧管理台的管理员功能，仍可通过顶部链接打开本人治理入口。

## 动手验证 · 应用接入

1. 管理员注册 reports（经营报表），准入角色选择采购专员。李四登录治理页，访问应用，观察返回的企业和身份。
2. 停用应用后刷新目录，再访问原入口，必须被拒绝。把企业参数切至海岳也不能取得北辰的入口。

本章注册的是权限中心内的示例应用，受控入口 GET /governance/apps/{id}?tenant=1 每次重新判断角色。复用现有 OIDC 登录，不向 Keycloak 写入新客户端。

## 代码与验收

- [核心实现](../08-enterprise-iam/src/main/java/demo/keycloak/ch08/GovernanceController.java) · [数据查询](../08-enterprise-iam/src/main/resources/mapper/GovernanceMapper.xml) · [前端](../../frontend/governance.ts)
- [Compose](compose.yml) · [Realm](realms/demo-realm.json) · [浏览器与接口用例](../../scripts/governance-test.mjs)
- 手工练习完成后执行 `docker compose down`，保留本章数据。释放端口后，在仓库根目录运行 `./scripts/verify-governance.ps1 -Chapters 15`，会构建本地 JAR 并创建全新的隔离测试环境，结束后清理该轮容器与专用卷。
