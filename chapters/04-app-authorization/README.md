# 第 04 章 · SSO 与应用独立授权

在本目录运行 `docker compose up --build -d`。首次启动会初始化 PostgreSQL 并导入本章 Keycloak Realm。查看启动日志用 `docker compose logs -f`，停止用 `docker compose down`。

## 测试账号

| 登录入口 | 用户名 | 初始密码 | 测试内容 |
|:--|:--|:--|:--|
| [App A](http://localhost:18401/)、[App B](http://localhost:18402/) | `zhangsan` | `Zhangsan123!` | 在 A 是采购管理员，在 B 是供应商普通用户 |
| [App A](http://localhost:18401/)、[App B](http://localhost:18402/) | `lisi` | `LisiDemo123!` | 在 A 是采购普通用户，在 B 是供应商管理员 |
| [App A](http://localhost:18401/)、[App B](http://localhost:18402/) | `iam-admin` | `IamDemo123!` | 在「应用账号」中管理当前应用的用户状态 |
| [Keycloak 控制台](http://localhost:18400/ch04/admin/) | `admin` | `KeycloakAdmin123!` | 查看 `demo` Realm 的用户和客户端 |

## 测试步骤

用 `zhangsan` 登录两个应用，对比可见单据和审核按钮。用另一个浏览器会话登录 `lisi`。两个用户都登录过相应应用后，张三可以在 App A、李四可以在 App B 的「角色授权」中授予或撤销对方的角色。

### 禁用后切换账号或恢复访问

在 403 页点击「退出并切换账号」→「重新登录」，即可换用其他账号。同一浏览器中本章两个应用会一起退出。若要保留当前会话，可另开隐私窗口，用 `iam-admin` 进入 [App A 的应用账号](http://localhost:18401/admin/accounts) 或 [App B 的应用账号](http://localhost:18402/admin/accounts)，在对应用户行点击「启用」。回到原窗口，点击「重试访问首页」。

## 单独开发

用 JDK 21 和 Maven 打开本目录的 [pom.xml](pom.xml)。[应用源码](src/main/java/demo/keycloak/ch04/) 和 [页面、配置与 SQL](src/main/resources/) 都在本章内。运行 `mvn clean verify` 可生成 `target/chapter-04-app-authorization-1.0.0.jar`。修改后再次执行 `docker compose up --build -d` 即可运行本章的新版本。
