# 第 06 章 · 集中授权与用户生命周期

在本目录运行 `docker compose up --build -d`。首次启动会初始化 PostgreSQL 并导入本章 Keycloak Realm。查看启动日志用 `docker compose logs -f`，停止用 `docker compose down`。

[App A](http://localhost:18601/) · [App B](http://localhost:18602/) · [权限中心](http://localhost:18603/) · [Keycloak](http://localhost:18600/ch06/admin/)

使用 `iam-admin / IamDemo123!` 登录权限中心，打开「用户与统一授权」。创建用户、设置临时密码、分配组织和应用角色，再启用账号。在另一个浏览器会话中登录新账号。禁用账号后，检查两个应用的会话和中心审计记录。也可用 `zhangsan / Zhangsan123!` 体验租户切换。Compose 通过 `center` Profile 启动权限中心，两个业务应用通过内部 API 查询授权。

本章 Keycloak 控制台的演示管理员为 `admin / KeycloakAdmin123!`。

## 单独开发

用 JDK 21 和 Maven 打开本目录的 [pom.xml](pom.xml)。[应用源码](src/main/java/demo/keycloak/ch06/) 和 [页面、配置与 SQL](src/main/resources/) 都在本章内。运行 `mvn clean verify` 可生成 `target/chapter-06-permission-center-1.0.0.jar`。修改后再次执行 `docker compose up --build -d` 即可运行本章的新版本。
