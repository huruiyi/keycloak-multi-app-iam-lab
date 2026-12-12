# 第 02 章 · 双应用独立登录

在本目录运行 `docker compose up --build -d`。首次启动会初始化 PostgreSQL。查看启动日志用 `docker compose logs -f`，停止用 `docker compose down`。

[App A](http://localhost:18201/) · [App B](http://localhost:18202/)

用 `zhangsan / ProcureA123!` 登录 App A，再用 `zhangsan / SupplierB123!` 登录 App B。两套系统各有一个 PostgreSQL 数据库和会话。在 App A 通过一条审核后，检查 App B 的单据状态。

## 单独开发

用 JDK 21 和 Maven 打开本目录的 [pom.xml](pom.xml)。[应用源码](src/main/java/demo/keycloak/ch02/) 和 [页面、配置与 SQL](src/main/resources/) 都在本章内。运行 `mvn clean verify` 可生成 `target/chapter-02-independent-login-1.0.0.jar`。修改后再次执行 `docker compose up --build -d` 即可运行本章的新版本。
