# 第 05 章 · 统一用户中心与多租户

在本目录运行 `docker compose up --build -d`。首次启动会初始化 PostgreSQL 并导入本章 Keycloak Realm。查看启动日志用 `docker compose logs -f`，停止用 `docker compose down`。

[App A](http://localhost:18501/) · [App B](http://localhost:18502/) · [Keycloak](http://localhost:18500/ch05/admin/)

用 `zhangsan / Zhangsan123!` 登录 App A，选择北辰科技，再选择研发部或财务部。切换到海岳集团后，只有所属组织的单据可见。用同一账号访问 App B，比较海岳集团下的审核范围。李四 `lisi / LisiDemo123!` 还可以访问远山商贸。两个应用只读访问 `directory` 用户中心，独立维护业务数据和授权。

本章 Keycloak 控制台的演示管理员为 `admin / KeycloakAdmin123!`。

## 单独开发

用 JDK 21 和 Maven 打开本目录的 [pom.xml](pom.xml)。[应用源码](src/main/java/demo/keycloak/ch05/) 和 [页面、配置与 SQL](src/main/resources/) 都在本章内。运行 `mvn clean verify` 可生成 `target/chapter-05-multitenant-1.0.0.jar`。修改后再次执行 `docker compose up --build -d` 即可运行本章的新版本。
