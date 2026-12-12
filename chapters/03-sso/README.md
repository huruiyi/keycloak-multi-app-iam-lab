# 第 03 章 · OIDC 单点登录、用户映射、单点注销

在本目录运行 `docker compose up --build -d`。首次启动会初始化 PostgreSQL 并导入本章 Keycloak Realm。查看启动日志用 `docker compose logs -f`，停止用 `docker compose down`。

[App A](http://localhost:18301/) · [App B](http://localhost:18302/) · [Keycloak](http://localhost:18300/ch03/admin/)

用 `zhangsan / Zhangsan123!` 登录 App A，再打开 App B。两个应用的 `/api/me` 返回相同的 `subject`。退出后重新访问两个应用，确认都需要登录。也可在 Keycloak 登录页注册用户，使用 `iam-admin / IamDemo123!` 在「应用账号」中管理已映射用户。

本章 Keycloak 控制台的演示管理员为 `admin / KeycloakAdmin123!`。

## 单独开发

用 JDK 21 和 Maven 打开本目录的 [pom.xml](pom.xml)。[应用源码](src/main/java/demo/keycloak/ch03/) 和 [页面、配置与 SQL](src/main/resources/) 都在本章内。运行 `mvn clean verify` 可生成 `target/chapter-03-sso-1.0.0.jar`。修改后再次执行 `docker compose up --build -d` 即可运行本章的新版本。
