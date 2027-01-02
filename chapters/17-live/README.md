# 第 17 章 · 权限变更实时通知与在线生效

不退出 SSO 会话，观察访问权限变更如何同步到已经打开的 ERP 和 OA 页面。

## 独立启动

在本目录执行 `docker compose up --build -d`，等待身份服务与三个应用就绪。章间不需要互相启动。当前章与 CH08 共用仓库内的 Spring Boot 源码和登录主题，使用自己的数据库卷、网络、Realm 导入文件与会话。

| 入口 | 实验身份 |
|---|---|
| [权限中心](http://localhost:31173/) · [治理工作台](http://localhost:31173/governance) | iam-admin、zhangsan、lisi |
| [ERP](http://localhost:31171/) · [OA](http://localhost:31172/) | zhangsan、lisi |
| [Keycloak](http://localhost:31170/ch17/admin/) | admin |

仅用于本地学习。预置密码与用户名相同，各身份分别使用独立浏览器上下文。登录后从页面顶部打开“权限治理”，企业选北辰科技。普通成员无法使用旧管理台的管理员功能，仍可通过顶部链接打开本人治理入口。

## 动手验证 · 在线生效

1. 让李四的 ERP 保持在前台，管理员在另一浏览器中为李四授予库存管理员。观察菜单、角色标签和版本提示。
2. 撤销该授权后观察菜单自动刷新。即使在轮询间隔内提交，业务 API 也必须校验最新权限。

可见页面每 3 秒轮询，检测到身份范围或修订号改变后刷新，后台标签页回到前台后继续检查。此实验使用短轮询，不依赖消息中间件。

## 代码与验收

- [核心实现](../08-enterprise-iam/src/main/java/demo/keycloak/ch08/AuthorizationCenter.java) · [数据查询](../08-enterprise-iam/src/main/resources/mapper/GovernanceMapper.xml) · [前端](../../frontend/governance.ts)
- [Compose](compose.yml) · [Realm](realms/demo-realm.json) · [浏览器与接口用例](../../scripts/governance-test.mjs)
- 手工练习完成后执行 `docker compose down`，保留本章数据。释放端口后，在仓库根目录运行 `./scripts/verify-governance.ps1 -Chapters 17`，会构建本地 JAR 并创建全新的隔离测试环境，结束后清理该轮容器与专用卷。
