# 第 11 章 · 权限冲突检测与职责分离

同时检查用户直接角色、岗位角色和后续章节中的限时角色，阻止互斥角色同时生效。

## 独立启动

在本目录执行 `docker compose up --build -d`，等待身份服务与三个应用就绪。章间不需要互相启动。当前章与 CH08 共用仓库内的 Spring Boot 源码和登录主题，使用自己的数据库卷、网络、Realm 导入文件与会话。

| 入口 | 实验身份 |
|---|---|
| [权限中心](http://localhost:31113/) · [治理工作台](http://localhost:31113/governance) | iam-admin、zhangsan、lisi |
| [ERP](http://localhost:31111/) · [OA](http://localhost:31112/) | zhangsan、lisi |
| [Keycloak](http://localhost:31110/ch11/admin/) | admin |

仅用于本地学习。预置密码与用户名相同，各身份分别使用独立浏览器上下文。登录后从页面顶部打开“权限治理”，企业选北辰科技。普通成员无法使用旧管理台的管理员功能，仍可通过顶部链接打开本人治理入口。

## 动手验证 · 职责分离

1. 在北辰 ERP 中模拟给采购专员李四增加采购审核员，核对冲突提示。再尝试正式授予。
2. 冲突时应返回 409，原有权限与版本保持不变。切到 OA 查看行政专员和行政审计的互斥规则。

以角色 ID 对定义互斥，角色改名不影响约束。检查在修订号行锁内进行，涵盖原管理台的人员和岗位授权。

## 代码与验收

- [核心实现](../08-enterprise-iam/src/main/java/demo/keycloak/ch08/GovernanceGuard.java) · [数据查询](../08-enterprise-iam/src/main/resources/mapper/GovernanceMapper.xml) · [前端](../../frontend/governance.ts)
- [Compose](compose.yml) · [Realm](realms/demo-realm.json) · [浏览器与接口用例](../../scripts/governance-test.mjs)
- 手工练习完成后执行 `docker compose down`，保留本章数据。释放端口后，在仓库根目录运行 `./scripts/verify-governance.ps1 -Chapters 11`，会构建本地 JAR 并创建全新的隔离测试环境，结束后清理该轮容器与专用卷。
