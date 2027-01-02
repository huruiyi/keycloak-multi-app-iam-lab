# 第 16 章 · 权限策略版本管理与回滚

保存权限策略的完整授权快照，恢复历史策略时检查并发版本并保留恢复前状态。

## 独立启动

在本目录执行 `docker compose up --build -d`，等待身份服务与三个应用就绪。章间不需要互相启动。当前章与 CH08 共用仓库内的 Spring Boot 源码和登录主题，使用自己的数据库卷、网络、Realm 导入文件与会话。

| 入口 | 实验身份 |
|---|---|
| [权限中心](http://localhost:31163/) · [治理工作台](http://localhost:31163/governance) | iam-admin、zhangsan、lisi |
| [ERP](http://localhost:31161/) · [OA](http://localhost:31162/) | zhangsan、lisi |
| [Keycloak](http://localhost:31160/ch16/admin/) | admin |

仅用于本地学习。预置密码与用户名相同，各身份分别使用独立浏览器上下文。登录后从页面顶部打开“权限治理”，企业选北辰科技。普通成员无法使用旧管理台的管理员功能，仍可通过顶部链接打开本人治理入口。

## 动手验证 · 策略版本

1. 给采购专员保存快照。打开原管理台调整该角色名称或金额权限，保存后回到治理页刷新历史列表。
2. 恢复原快照，核对名称、金额权限、授权范围和权限包。用未刷新的旧标签尝试再提交，确认过期修订号被拒绝。

快照范围是单个角色或权限包，不含用户绑定。直接保存会自动记录旧状态。恢复沿用策略编辑器及事务校验，回滚操作生成新修订号。

## 代码与验收

- [核心实现](../08-enterprise-iam/src/main/java/demo/keycloak/ch08/PolicyEditor.java) · [数据查询](../08-enterprise-iam/src/main/resources/mapper/GovernanceMapper.xml) · [前端](../../frontend/governance.ts)
- [Compose](compose.yml) · [Realm](realms/demo-realm.json) · [浏览器与接口用例](../../scripts/governance-test.mjs)
- 手工练习完成后执行 `docker compose down`，保留本章数据。释放端口后，在仓库根目录运行 `./scripts/verify-governance.ps1 -Chapters 16`，会构建本地 JAR 并创建全新的隔离测试环境，结束后清理该轮容器与专用卷。
