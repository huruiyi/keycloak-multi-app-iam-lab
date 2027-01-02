# 第 10 章 · 数据权限 SQL 过滤与分页

在业务库完成数据范围过滤和分页。查看权限、导出权限和金额字段权限分别计算。

## 独立启动

在本目录执行 `docker compose up --build -d`，等待身份服务与三个应用就绪。章间不需要互相启动。当前章与 CH08 共用仓库内的 Spring Boot 源码和登录主题，使用自己的数据库卷、网络、Realm 导入文件与会话。

| 入口 | 实验身份 |
|---|---|
| [权限中心](http://localhost:31103/) · [治理工作台](http://localhost:31103/governance) | iam-admin、zhangsan、lisi |
| [ERP](http://localhost:31101/) · [OA](http://localhost:31102/) | zhangsan、lisi |
| [Keycloak](http://localhost:31100/ch10/admin/) | admin |

仅用于本地学习。预置密码与用户名相同，各身份分别使用独立浏览器上下文。登录后从页面顶部打开“权限治理”，企业选北辰科技。普通成员无法使用旧管理台的管理员功能，仍可通过顶部链接打开本人治理入口。

## 动手验证 · SQL 分页

1. 用李四进入 ERP 采购订单。对比第一、第二页，每页最多 12 行。搜索“分页实验-000001”和“分页实验-000002”。
2. 第一条属于李四，第二条属于张三。确认查询总数、内容和搜索都看不到第二条。再打开 OA 费用报销检查不同应用的数据。

每个业务库为三个企业各生成 2 万条演示单据。SQL 合并 OWN、DEPT、TREE、CUSTOM、TENANT 范围，计数与列表共用谓词。导出取查看和导出范围交集，按字段策略处理金额。

## 代码与验收

- [核心实现](../08-enterprise-iam/src/main/java/demo/keycloak/ch08/Documents.java) · [数据查询](../08-enterprise-iam/src/main/resources/mapper/DocumentMapper.xml) · [前端](../../frontend/business.ts)
- [Compose](compose.yml) · [Realm](realms/demo-realm.json) · [浏览器与接口用例](../../scripts/governance-test.mjs)
- 手工练习完成后执行 `docker compose down`，保留本章数据。释放端口后，在仓库根目录运行 `./scripts/verify-governance.ps1 -Chapters 10`，会构建本地 JAR 并创建全新的隔离测试环境，结束后清理该轮容器与专用卷。
