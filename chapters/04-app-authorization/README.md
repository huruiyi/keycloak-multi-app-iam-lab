# 第 04 章 · SSO 与应用独立授权

在本目录运行 `docker compose up --build -d`。首次启动会初始化 PostgreSQL 并导入本章 Keycloak Realm。查看启动日志用 `docker compose logs -f`，停止用 `docker compose down`。

## 测试账号

本章预置账号的初始密码与用户名相同，仅供本地学习。

| 系统（点击访问） | 端口 | 入口 | 账户 | 初始密码 | 可访问页面与用途 |
|:--|:--|:--|:--|:--|:--|
| [App A](http://localhost:18401/)、[App B](http://localhost:18402/) | 18401、18402 | [/](http://localhost:18401/)、[/](http://localhost:18402/) | `zhangsan` | `zhangsan` | 在 A 是采购管理员，在 B 是供应商普通用户 |
| [App A](http://localhost:18401/)、[App B](http://localhost:18402/) | 18401、18402 | [/](http://localhost:18401/)、[/](http://localhost:18402/) | `lisi` | `lisi` | 在 A 是采购普通用户，在 B 是供应商管理员 |
| [App A](http://localhost:18401/)、[App B](http://localhost:18402/) | 18401、18402 | [/](http://localhost:18401/)、[/](http://localhost:18402/) | `iam-admin` | `iam-admin` | 在「应用账号」中管理当前应用的用户状态 |
| [Keycloak 控制台](http://localhost:18400/ch04/admin/) | 18400 | [/ch04/admin/](http://localhost:18400/ch04/admin/) | `admin` | `admin` | 查看 `demo` Realm 的用户和客户端 |

## 测试步骤

用 `zhangsan` 登录两个应用，对比可见单据和审核按钮。用另一个浏览器会话登录 `lisi`。两个用户都登录过相应应用后，张三可以在 App A、李四可以在 App B 的「角色授权」中授予或撤销对方的角色。

在 App A 用张三打开「角色授权」，先选李四，再选「采购审核员」，点击「授予」。换人后需要重新选择角色。页面会提示操作结果并标出对应用户，重复授予时也会给出提示。刷新李四的首页，原来只能查看自己的采购单，现在可以查看本应用的全部采购单并审核待处理单据。点击李四「采购审核员」旁的「撤销」后，李四恢复为普通用户，App B 的角色独立生效。

如果选择用户和角色后先返回首页，再使用浏览器后退，「授予」按钮会根据浏览器恢复的选项重新判断是否可用。后退本身不会提交授权。

本章每个应用使用独立的数据库，权限中的 `TENANT` 对应本应用全部单据（`tenant_id = 0`）。审核员与管理员都能审核，只有管理员和授权管理员能管理角色。组织范围从第 05 章开始演示。

### 禁用后切换账号或恢复访问

在 403 页点击「退出当前应用」→「切换账号」，在 Keycloak 确认退出后可换用其他账号。另一个应用保留原来的本地会话。若要保留当前会话，可另开隐私窗口，用 `iam-admin` 进入 [App A 的应用账号](http://localhost:18401/admin/accounts) 或 [App B 的应用账号](http://localhost:18402/admin/accounts)，在对应用户行点击「启用」。回到原窗口，点击「重试访问首页」。

若点击「退出当前应用」后直接返回，Keycloak 会话有效时会自动登录原账号。

### 多标签页下的审核与退出

在两个标签页打开同一张待审核单据，先后点击「通过审核」。只有首次审核会改变状态，另一个页面提示「已审核，无需重复操作」。

在同一应用的两个标签页先后退出，第二次会直接回到退出页。如果另一标签页已重新登录，旧页面的退出请求会被拒绝，新的登录仍然有效。

## 单独开发

用 JDK 21 和 Maven 打开本目录的 [pom.xml](pom.xml)。[应用源码](src/main/java/demo/keycloak/ch04/) 和 [页面、配置与 SQL](src/main/resources/) 都在本章内。运行 `mvn clean verify` 可生成 `target/chapter-04-app-authorization-1.0.0.jar`。修改后再次执行 `docker compose up --build -d` 即可运行本章的新版本。

## 持久层与回归

AccountMapper 使用 MyBatis-Plus 按 subject 读取启用账号，AccountEntity 只在服务内部使用。RecordMapper.xml 让列表、审核和重复审核检查复用相同的数据范围。越界单据按不存在处理。自定义 SQL 位于 src/main/resources/mapper。执行 mvn clean test 和 mvn clean package，再启动本章并按上表验证。

## 错误响应复测

在本章运行 `mvn clean test`。`ErrorContractTest` 模拟上游返回 502，验证响应保留状态码并隐藏内部地址。`MapperTest` 加载本章的 Mapper XML，核对接口和语句映射。

### 双标签与刷新验收

启动本章后，在仓库根目录执行 `node scripts/browser.mjs 4`。登录后在同一浏览器打开第二页并分别刷新两页，检查页面未进入密码表单、受保护接口返回 200。两个应用仍按各自授权访问业务数据。
