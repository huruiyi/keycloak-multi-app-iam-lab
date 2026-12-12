# 第 04 章 · SSO 与应用独立授权

在本目录运行 `docker compose up --build -d`。首次启动会初始化 PostgreSQL 并导入本章 Keycloak Realm。查看启动日志用 `docker compose logs -f`，停止用 `docker compose down`。

[App A](http://localhost:18401/) · [App B](http://localhost:18402/) · [Keycloak](http://localhost:18400/ch04/admin/)

用 `zhangsan / Zhangsan123!` 登录两个应用，对比可见单据和审核按钮。用另一个浏览器会话登录 `lisi / LisiDemo123!`，李四在 App B 有管理权限。两个用户都登录过相应应用后，可在「角色授权」中授予或撤销对方的角色。

本章 Keycloak 控制台的演示管理员为 `admin / KeycloakAdmin123!`。

## 单独开发

用 JDK 21 和 Maven 打开本目录的 [pom.xml](pom.xml)。[应用源码](src/main/java/demo/keycloak/ch04/) 和 [页面、配置与 SQL](src/main/resources/) 都在本章内。运行 `mvn clean verify` 可生成 `target/chapter-04-app-authorization-1.0.0.jar`。修改后再次执行 `docker compose up --build -d` 即可运行本章的新版本。
