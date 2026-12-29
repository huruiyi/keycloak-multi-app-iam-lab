# 第 03 章基础实验 · 双应用单点登录与登出

App A 和 App B 共用一套静态前端。Nginx 在 [18301](http://localhost:18301/) 和 [18302](http://localhost:18302/) 提供页面，按端口把同源请求转给相应的 Spring Boot 服务。每个后端独立管理自己的会话、业务账号和数据库，共用 [Keycloak 的 demo Realm](http://localhost:18300/ch03/admin/)。

| 目录 | 用途 |
| --- | --- |
| [backend](backend/) | OIDC 登录与登出、会话、账号映射和授权 API |
| [frontend](frontend/) | HTML、CSS、浏览器 JavaScript 和 Nginx 镜像 |
| [infrastructure](infrastructure/) | Nginx 路由、Keycloak Realm、PostgreSQL 初始化 |
| [scripts](scripts/) | 浏览器页面与账号管理回归 |
| [docs](docs/guide.md) | 测试账号、操作步骤与验收 |

在本目录执行 `docker compose up --build -d --wait`。后端已运行时，单独改页面可执行 `docker compose up --build --no-deps -d frontend`。从章根选择基础、高级或联启见[第 03 章启动指南](../README.md)。
