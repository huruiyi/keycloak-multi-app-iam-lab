# 第 09 章 · 权限变更影响分析与模拟授权

在不写入正式授权的前提下，判断给李四增加库存管理员会改变哪些操作、部门范围和金额权限。

## 独立启动

在本目录执行 `docker compose up --build -d`，等待身份服务与三个应用就绪。章间不需要互相启动。当前章与 CH08 共用仓库内的 Spring Boot 源码和登录主题，使用自己的数据库卷、网络、Realm 导入文件与会话。

| 入口 | 实验身份 |
|---|---|
| [权限中心](http://localhost:31093/) · [治理工作台](http://localhost:31093/governance) | iam-admin、zhangsan、lisi |
| [ERP](http://localhost:31091/) · [OA](http://localhost:31092/) | zhangsan、lisi |
| [Keycloak](http://localhost:31090/ch09/admin/) | admin |

仅用于本地学习。预置密码与用户名相同，各身份分别使用独立浏览器上下文。登录后从页面顶部打开“权限治理”，企业选北辰科技。普通成员无法使用旧管理台的管理员功能，仍可通过顶部链接打开本人治理入口。

## 动手验证 · 模拟授权

1. 管理员在北辰科技的 ERP 中选择李四和库存管理员，点击“模拟增加”。对比授权前后角色和 stock 开头的权限码。
2. 刷新李四的 ERP，库存菜单仍不可见。正式授予后刷新，验证库存入口出现。再模拟移除并正式收回。

模拟调用与正式授权共用的角色表和决策查询，事务返回前标记回滚。不会污染 Redis 或提高修订号。只模拟单个成员的直接角色增减。

## 代码与验收

- [核心实现](../08-enterprise-iam/src/main/java/demo/keycloak/ch08/GovernanceService.java) · [数据查询](../08-enterprise-iam/src/main/resources/mapper/GovernanceMapper.xml) · [前端](../../frontend/governance.ts)
- [Compose](compose.yml) · [Realm](realms/demo-realm.json) · [浏览器与接口用例](../../scripts/governance-test.mjs)
- 手工练习完成后执行 `docker compose down`，保留本章数据。释放端口后，在仓库根目录运行 `./scripts/verify-governance.ps1 -Chapters 9`，会构建本地 JAR 并创建全新的隔离测试环境，结束后清理该轮容器与专用卷。
