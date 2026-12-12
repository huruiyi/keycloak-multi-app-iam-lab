# 第 07 章 · Realm、企业 IdP 与 Organizations

在本目录运行 `docker compose up --build -d`。首次启动会初始化 PostgreSQL 并导入本章 Keycloak Realm。查看启动日志用 `docker compose logs -f`，停止用 `docker compose down`。

## 测试账号

本章预置账号的初始密码与用户名相同，仅供本地学习。

| 登录入口 | 用户名 | 初始密码 | 测试内容 |
|:--|:--|:--|:--|
| [北辰科技](http://localhost:18701/) | `staff` | `staff` | 登录北辰的 `acme` Realm |
| [海岳集团](http://localhost:18702/) | `staff` | `staff` | 登录海岳的 `beta` Realm，对比同名用户的 `subject` |
| [北辰科技](http://localhost:18701/) → 北辰企业身份提供商 | `corporate` | `corporate` | 先在北辰登录页选择企业身份提供商，再输入账号密码 |
| [合作伙伴门户](http://localhost:18703/) | `zhangsan` | `zhangsan` | 查看北辰科技的组织声明 |
| [合作伙伴门户](http://localhost:18703/) | `lisi` | `lisi` | 查看海岳集团的组织声明 |
| [Keycloak 控制台](http://localhost:18700/ch07/admin/) | `admin` | `admin` | 查看各企业的 Realm 和 `partners` 中的组织 |

## 测试步骤

用两组 `staff` 账号分别登录北辰和海岳，比较 `/api/me` 的 `subject`。在北辰点击「退出当前应用」→「切换账号」，确认退出后，在北辰登录页选择「北辰企业身份提供商」，用 `corporate` 登录。再用普通窗口和隐私窗口分别以 `zhangsan` 和 `lisi` 登录合作伙伴门户，比较页面中的组织声明。

合作伙伴门户分两步登录。先输入用户名并点击「Sign In」，再输入密码。可以在同一浏览器同时打开三个入口，退出其中一个后刷新另外两个，确认仍保持登录。

「退出当前应用」只结束本地会话。返回应用时，Keycloak 会话有效就会自动登录。需要改用其他账号时，点击「切换账号」并在 Keycloak 确认退出。

在同一应用的两个标签页先后退出，第二次会直接回到退出页。如果另一标签页已重新登录，旧页面的退出请求会被拒绝，新的登录仍然有效。

## 单独开发

用 JDK 21 和 Maven 打开本目录的 [pom.xml](pom.xml)。[应用源码](src/main/java/demo/keycloak/ch07/) 和 [页面、配置与 SQL](src/main/resources/) 都在本章内。运行 `mvn clean verify` 可生成 `target/chapter-07-identity-isolation-1.0.0.jar`。修改后再次执行 `docker compose up --build -d` 即可运行本章的新版本。
