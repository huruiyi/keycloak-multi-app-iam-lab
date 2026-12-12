# 第 07 章 · Realm、企业 IdP 与 Organizations

在本目录运行 `docker compose up --build -d`。首次启动会初始化 PostgreSQL 并导入本章 Keycloak Realm。查看启动日志用 `docker compose logs -f`，停止用 `docker compose down`。

## 测试账号

| 登录入口 | 用户名 | 初始密码 | 测试内容 |
|:--|:--|:--|:--|
| [北辰科技](http://localhost:18701/) | `staff` | `AcmeDemo123!` | 登录北辰的 `acme` Realm |
| [海岳集团](http://localhost:18702/) | `staff` | `BetaDemo123!` | 登录海岳的 `beta` Realm，对比同名用户的 `subject` |
| [北辰科技](http://localhost:18701/) → 北辰企业身份提供商 | `corporate` | `AcmeIdp123!` | 先在北辰登录页选择企业身份提供商，再输入账号密码 |
| [合作伙伴门户](http://localhost:18703/) | `zhangsan` | `Zhangsan123!` | 查看北辰科技的组织声明 |
| [合作伙伴门户](http://localhost:18703/) | `lisi` | `LisiDemo123!` | 查看海岳集团的组织声明 |
| [Keycloak 控制台](http://localhost:18700/ch07/admin/) | `admin` | `KeycloakAdmin123!` | 查看各企业的 Realm 和 `partners` 中的组织 |

## 测试步骤

用两组 `staff` 账号分别登录北辰和海岳，比较 `/api/me` 的 `subject`。退出北辰后，在北辰登录页选择「北辰企业身份提供商」，用 `corporate` 登录。再用 `zhangsan` 和 `lisi` 分别登录合作伙伴门户，比较页面中的组织声明。

## 单独开发

用 JDK 21 和 Maven 打开本目录的 [pom.xml](pom.xml)。[应用源码](src/main/java/demo/keycloak/ch07/) 和 [页面、配置与 SQL](src/main/resources/) 都在本章内。运行 `mvn clean verify` 可生成 `target/chapter-07-identity-isolation-1.0.0.jar`。修改后再次执行 `docker compose up --build -d` 即可运行本章的新版本。
