# 第 03 章 · OIDC 单点登录、用户映射、单点登出

从 `basic/` 目录运行 `docker compose up --build -d`。首次启动会初始化 PostgreSQL 并导入本章 Keycloak Realm。查看启动日志用 `docker compose logs -f`，停止用 `docker compose down`。

本页是基础实验。完成后可进入[进阶实验 · 双应用 SSO/SLO](../../advanced/README.md)，用独立 Realm 验证双向登录、后端登出通知和多标签会话失效。

## 测试账号

本章预置账号的初始密码与用户名相同，仅供本地学习。

| 系统（点击访问） | 端口 | 入口 | 账户 | 初始密码 | 可访问页面与用途 |
|:--|:--|:--|:--|:--|:--|
| [App A](http://localhost:18301/)、[App B](http://localhost:18302/) | 18301、18302 | [/](http://localhost:18301/)、[/](http://localhost:18302/) | `zhangsan` | `zhangsan` | 登录 A 后直接访问 B，退出后检查两边的会话 |
| [App A](http://localhost:18301/)、[App B](http://localhost:18302/) | 18301、18302 | [/](http://localhost:18301/)、[/](http://localhost:18302/) | `lisi` | `lisi` | 换成李四登录，对比两个应用中同一用户的 `subject` |
| [App A](http://localhost:18301/)、[App B](http://localhost:18302/) | 18301、18302 | [/](http://localhost:18301/)、[/](http://localhost:18302/) | `iam-admin` | `iam-admin` | 在「应用账号」中启用或停用已映射的用户 |
| [Keycloak 控制台](http://localhost:18300/ch03/admin/) | 18300 | [/ch03/admin/](http://localhost:18300/ch03/admin/) | `admin` | `admin` | 查看 `demo` Realm 的用户和客户端 |

## 测试步骤

### 单点登录与单点登出（SLO）

1. 用 `lisi` / `lisi` 登录 App A，点击「打开 App B」。新标签页直接进入 App B。两个应用的 `/api/me` 应返回相同的 `subject`。
2. 在 App B 点击「单点登出」。Keycloak 结束当前 SSO 会话，并通过后端通知让 App A 的对应会话失效。
3. 刷新 App A，确认再次出现登录页。交换 A、B 的操作顺序也可以验证。其他章节保持各自的登录状态。

也可以在第 2 步后保留 App A 的旧页面，直接点击「单点登出」。页面提示「当前应用已退出」，不会再次向 Keycloak 发起登出。如果已在其他标签页重新登录 App A，旧页面的退出请求会被拒绝，新登录仍然有效。

也可在 Keycloak 登录页注册用户，首次访问应用后用 `iam-admin` 在「应用账号」中管理该用户。

### 禁用后切换账号或恢复访问

- **切换账号**　张三被禁用后，在 403 页点击「退出并切换账号」→「重新登录」，改用 `lisi` 或 `iam-admin`。也可以在 [App A 退出页](http://localhost:18301/logout) 或 [App B 退出页](http://localhost:18302/logout) 确认退出。同一浏览器中本章两个应用会一起退出。
- **恢复张三**　在独立浏览器会话中用 `iam-admin` 打开 [App A 的应用账号](http://localhost:18301/admin/accounts) 或 [App B 的应用账号](http://localhost:18302/admin/accounts)，在 `zhangsan` 行点击「启用」。若两个应用都禁用了张三，需分别启用。回到张三的 403 页点击「重试访问首页」。

## 单独开发

后端使用 JDK 21，从 `basic/` 执行 `mvn -f backend/pom.xml clean verify`。见[后端源码](../backend/src/main/java/demo/keycloak/ch03/)和[数据库映射](../backend/src/main/resources/mapper/)。[前端页面](../frontend/pages/)通过同源 `/api/session`、`/api/me` 和 `/api/accounts` 读取数据。Spring Security 处理 OIDC、会话和表单 CSRF，Nginx 在后端允许访问后提供相应页面。前端单独构建，无须重新打包 Java。

## 持久层与回归

AccountMapper 使用 MyBatis-Plus 按 subject 读取启用账号，AccountEntity 只在服务内部使用。自定义 SQL 位于 src/main/resources/mapper。从 `backend/` 执行 `mvn clean test` 和 `mvn clean package`，再启动本章并按上表验证。

## 错误响应复测

从 `basic/` 运行 `mvn -f backend/pom.xml clean test`。`ErrorContractTest` 模拟上游返回 502，验证响应保留状态码并隐藏内部地址。`MapperTest` 加载本章的 Mapper XML，核对接口和语句映射。

### 双标签与刷新验收

启动本章后，在仓库根目录执行 `node scripts/browser.mjs 3`。登录后在同一浏览器打开第二页并分别刷新两页，检查页面未进入密码表单、受保护接口返回 200。脚本分别从 A、B 登录，核对两端用户名与 subject；再从对端登出，检查两个受保护接口均要求重新登录。

在仓库根目录完成 `pnpm install --frozen-lockfile` 和 `pnpm exec playwright install chromium` 后，从 `basic/` 执行 `node scripts/check-pages.mjs` 核对页面数据和管理员权限。在专用验收数据库中追加 `--write-fixtures` 可实际禁用张三、验证 403 页面和切换账号，再恢复张三的访问。
