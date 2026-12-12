# 第 06 章 · 集中授权与用户生命周期

在本目录运行 `docker compose up --build -d`。首次启动会初始化 PostgreSQL 并导入本章 Keycloak Realm。查看启动日志用 `docker compose logs -f`，停止用 `docker compose down`。

## 测试账号

本章预置账号的初始密码与用户名相同，仅供本地学习。

| 登录入口 | 用户名 | 初始密码 | 测试内容 |
|:--|:--|:--|:--|
| [App A](http://localhost:18601/)、[App B](http://localhost:18602/) | `zhangsan` | `zhangsan` | 切换北辰科技和海岳集团，检查两个应用的授权范围 |
| [App A](http://localhost:18601/)、[App B](http://localhost:18602/) | `lisi` | `lisi` | 查看北辰科技和远山商贸的单据，验证普通用户权限 |
| [权限中心](http://localhost:18603/) | `iam-admin` | `iam-admin` | 在「用户与统一授权」中管理用户、分配角色并查看审计记录 |
| [Keycloak 控制台](http://localhost:18600/ch06/admin/) | `admin` | `admin` | 查看 `demo` Realm 的用户和客户端 |

## 测试步骤

使用 `iam-admin` 登录权限中心，打开「用户与统一授权」。创建用户、设置临时密码、分配组织和应用角色，再启用账号。在另一个浏览器会话中登录新账号。禁用账号后，检查两个应用的会话和中心审计记录。也可用 `zhangsan` 体验租户切换。Compose 通过 `center` Profile 启动权限中心，两个业务应用通过内部 API 查询授权。

「退出当前应用」只结束当前应用的本地会话。要演示管理员强制下线，请在隐私窗口用 `iam-admin` 进入「用户与统一授权」，对已登录两个应用的测试用户执行「清除 SSO 会话」。刷新两个应用，都应重新登录。

## 单独开发

用 JDK 21 和 Maven 打开本目录的 [pom.xml](pom.xml)。[应用源码](src/main/java/demo/keycloak/ch06/) 和 [页面、配置与 SQL](src/main/resources/) 都在本章内。运行 `mvn clean verify` 可生成 `target/chapter-06-permission-center-1.0.0.jar`。修改后再次执行 `docker compose up --build -d` 即可运行本章的新版本。
