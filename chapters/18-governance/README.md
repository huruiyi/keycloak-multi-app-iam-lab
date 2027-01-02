# 第 18 章 · 企业统一权限管理综合平台

在同一租户中串联模拟、冲突、限时授权、申请复核、盘点、应用接入、版本恢复和在线生效。

## 独立启动

在本目录执行 `docker compose up --build -d`，等待身份服务与三个应用就绪。章间不需要互相启动。当前章与 CH08 共用仓库内的 Spring Boot 源码和登录主题，使用自己的数据库卷、网络、Realm 导入文件与会话。

| 入口 | 实验身份 |
|---|---|
| [权限中心](http://localhost:31183/) · [治理工作台](http://localhost:31183/governance) | iam-admin、zhangsan、lisi |
| [ERP](http://localhost:31181/) · [OA](http://localhost:31182/) | zhangsan、lisi |
| [Keycloak](http://localhost:31180/ch18/admin/) | admin |

仅用于本地学习。预置密码与用户名相同，各身份分别使用独立浏览器上下文。登录后从页面顶部打开“权限治理”，企业选北辰科技。普通成员无法使用旧管理台的管理员功能，仍可通过顶部链接打开本人治理入口。

## 动手验证 · 综合看板

1. 权限管理员打开综合看板，同时查看 ERP 与 OA 的授权人数、待审批、限时授权、待评审和已启用应用。
2. 按 CH09～17 的步骤完成一轮变更，核对工作台统计、审计明细和员工会话。切换企业验证统计隔离。

看板聚合当前企业数据，事件列表按所选应用显示。普通成员只能看到本人可用的功能。自动验收会在同一套独立环境中串联前面九章。

## 代码与验收

- [核心实现](../08-enterprise-iam/src/main/java/demo/keycloak/ch08/GovernanceService.java) · [数据查询](../08-enterprise-iam/src/main/resources/mapper/GovernanceMapper.xml) · [前端](../../frontend/governance.ts)
- [Compose](compose.yml) · [Realm](realms/demo-realm.json) · [浏览器与接口用例](../../scripts/governance-test.mjs)
- 手工练习完成后执行 `docker compose down`，保留本章数据。释放端口后，在仓库根目录运行 `./scripts/verify-governance.ps1 -Chapters 18`，会构建本地 JAR 并创建全新的隔离测试环境，结束后清理该轮容器与专用卷。
