# 第 07 章 · Realm、企业 IdP 与 Organizations

在本目录运行 `docker compose up --build -d`。首次启动会初始化 PostgreSQL 并导入本章 Keycloak Realm。查看启动日志用 `docker compose logs -f`，停止用 `docker compose down`。

[北辰](http://localhost:18701/) · [海岳](http://localhost:18702/) · [合作伙伴门户](http://localhost:18703/) · [Keycloak](http://localhost:18700/ch07/admin/)

分别用 `staff / AcmeDemo123!` 和 `staff / BetaDemo123!` 登录北辰、海岳，比较 `/api/me` 的 `subject`。北辰还可通过企业身份提供商使用 `corporate / AcmeIdp123!` 登录。合作伙伴门户的 `zhangsan / Zhangsan123!` 和 `lisi / LisiDemo123!` 属于不同的 Keycloak Organizations，可在页面查看组织声明。

本章 Keycloak 控制台的演示管理员为 `admin / KeycloakAdmin123!`。

## 单独开发

用 JDK 21 和 Maven 打开本目录的 [pom.xml](pom.xml)。[应用源码](src/main/java/demo/keycloak/ch07/) 和 [页面、配置与 SQL](src/main/resources/) 都在本章内。运行 `mvn clean verify` 可生成 `target/chapter-07-identity-isolation-1.0.0.jar`。修改后再次执行 `docker compose up --build -d` 即可运行本章的新版本。
