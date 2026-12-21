# 第 01 章 · 单应用表单登录

在本目录运行 `docker compose up --build -d`。首次启动会初始化 PostgreSQL。查看启动日志用 `docker compose logs -f`，停止用 `docker compose down`。

## 测试账号

本章预置账号的初始密码与用户名相同，仅供本地学习。

| 系统（点击访问） | 端口 | 入口 | 账户 | 初始密码 | 可访问页面与用途 |
|:--|:--|:--|:--|:--|:--|
| [App A](http://localhost:18101/) | 18101 | [/](http://localhost:18101/) | `zhangsan` | `zhangsan` | 用本地账号登录，查看角色并审核采购单 |

## 测试步骤

用 `zhangsan` 登录，点击「生成演示单据」新增一条待审核的采购单。新单据排在最上方，历史记录会保留。记下单据编号，点击「通过审核」，在 `/api/records` 中找到同一编号，确认状态为 `APPROVED`。可随时生成下一条继续演示。SecurityConfig 配置登录与 BCrypt，LocalAccounts 加载账号并初始化角色。

在两个标签页打开同一张待审核单据，先后点击「通过审核」。只有首次审核会改变状态，另一个页面提示「已审核，无需重复操作」。

在同一应用的两个标签页先后退出，第二次会直接回到登录页。如果另一标签页已重新登录，旧页面的退出请求会被拒绝，新的登录仍然有效。

## 单独开发

用 JDK 21 和 Maven 打开本目录的 [pom.xml](pom.xml)。[应用源码](src/main/java/demo/keycloak/ch01/) 和 [页面、配置与 SQL](src/main/resources/) 都在本章内。运行 `mvn clean verify` 可生成 `target/chapter-01-local-login-1.0.0.jar`。修改后再次执行 `docker compose up --build -d` 即可运行本章的新版本。

## 持久层与回归

AccountMapper 使用 MyBatis-Plus 按 subject 读取启用账号，AccountEntity 只在服务内部使用。RecordMapper.xml 让列表、审核和重复审核检查复用相同的数据范围。越界单据按不存在处理。自定义 SQL 位于 src/main/resources/mapper。执行 mvn clean test 和 mvn clean package，再启动本章并按上表验证。

## 错误响应复测

在本章运行 `mvn clean test`。`ErrorContractTest` 模拟上游返回 502，验证响应保留状态码并隐藏内部地址。`MapperTest` 加载本章的 Mapper XML，核对接口和语句映射。

### 双标签与刷新验收

启动本章后，在仓库根目录执行 `node scripts/browser.mjs 1`。登录后在同一浏览器打开第二页并分别刷新两页，检查页面未进入密码表单、受保护接口返回 200。本地会话由服务端校验。
