# 第 05 章 · 统一用户中心与多租户

在本目录运行 `docker compose up --build -d`。首次启动会初始化 PostgreSQL 并导入本章 Keycloak Realm。查看启动日志用 `docker compose logs -f`，停止用 `docker compose down`。

## 测试账号

本章预置账号的初始密码与用户名相同，仅供本地学习。

| 系统（点击访问） | 端口 | 入口 | 账户 | 初始密码 | 可访问页面与用途 |
|:--|:--|:--|:--|:--|:--|
| [App A](http://localhost:18501/)、[App B](http://localhost:18502/) | 18501、18502 | [/](http://localhost:18501/)、[/](http://localhost:18502/) | `zhangsan` | `zhangsan` | 切换北辰科技和海岳集团，比较可审核的单据 |
| [App A](http://localhost:18501/)、[App B](http://localhost:18502/) | 18501、18502 | [/](http://localhost:18501/)、[/](http://localhost:18502/) | `lisi` | `lisi` | 以普通用户身份访问北辰科技和远山商贸 |
| [App A](http://localhost:18501/)、[App B](http://localhost:18502/) | 18501、18502 | [/](http://localhost:18501/)、[/](http://localhost:18502/) | `iam-admin` | `iam-admin` | 未分配租户，登录后可看到「当前账号没有可用租户」 |
| [Keycloak 控制台](http://localhost:18500/ch05/admin/) | 18500 | [/ch05/admin/](http://localhost:18500/ch05/admin/) | `admin` | `admin` | 查看 `demo` Realm 的用户和客户端 |

## 测试步骤

用 `zhangsan` 登录 App A，选择北辰科技，再选择研发部或财务部。切换到海岳集团后，只有所属组织的单据可见。用同一账号访问 App B，比较海岳集团下的审核范围。切换到 `lisi` 后，还可以访问远山商贸。两个应用只读访问 `directory` 用户中心，独立维护业务数据和授权。

选择租户后，在「当前角色与数据权限」中对照下表。组织筛选会缩小单据列表，选择「全部已授权数据」可取消筛选。

| 用户 | 应用 | 租户 | 查看范围 | 审核范围 | 角色管理 |
|:--|:--|:--|:--|:--|:--|
| 张三 | App A | 北辰科技 | 整个租户 | 整个租户 | 有 |
| 张三 | App A | 海岳集团 | 所属组织（技术部） | 所属组织（技术部） | 无 |
| 张三 | App B | 海岳集团 | 整个租户 | 整个租户 | 有 |
| 李四 | App A | 北辰科技 | 仅本人 | 无权限 | 无 |

在 App A 的北辰科技，用张三打开「角色授权」，先选李四，再选「采购审核员」，点击「授予」。换人后需要重新选择角色。角色旁的「撤销」只移除该用户的这一个角色。操作后页面会提示结果并标出对应用户，重复授予时也会给出提示。对照授权页的「当前角色」和李四刷新后的首页。App B 的海岳集团初始只有张三一人，授权页会提示没有其他可授权的成员。

同一应用的多个标签页共用租户和组织选择。在另一个标签页切换租户后，旧页面提交的组织筛选、审核和角色变更会被取消，并在首页提示核对当前范围。切换组织后，旧页面的审核操作也会被取消。

首页的「角色授权」和两个 JSON 链接都会核对账号。换号后即使选择同一租户，旧链接也会返回 HTTP 409。账号相同时，切换租户后点击旧的「角色授权」入口会返回首页并提示重新确认，切换租户或组织后点击旧的 JSON 链接会返回 HTTP 409。直接访问不带参数的 `/api/me`、`/api/records` 仍使用当前会话。

浏览器后退至授权页时，「授予」按钮会根据恢复后的用户和角色重新判断是否可用。

「退出当前应用」只结束本地会话。返回应用时，Keycloak 会话有效就会自动登录。需要改用其他账号时，点击「切换账号」并在 Keycloak 确认退出。

在两个标签页打开同一张待审核单据，先后点击「通过审核」。只有首次审核会改变状态，另一个页面提示「已审核，无需重复操作」。

在同一应用的两个标签页先后退出，第二次会直接回到退出页。如果另一标签页已重新登录，旧页面的退出请求会被拒绝，新的登录仍然有效。

## 单独开发

用 JDK 21 和 Maven 打开本目录的 [pom.xml](pom.xml)。[应用源码](src/main/java/demo/keycloak/ch05/) 和 [页面、配置与 SQL](src/main/resources/) 都在本章内。运行 `mvn clean verify` 可生成 `target/chapter-05-multitenant-1.0.0.jar`。修改后再次执行 `docker compose up --build -d` 即可运行本章的新版本。

## 持久层与回归

RecordMapper.xml 让列表、审核和重复审核检查复用相同的数据范围。越界单据按不存在处理。业务 SQL 位于 src/main/resources/mapper。目录库使用独立的只读账号和 src/main/resources/directory/DirectoryMapper.xml。执行 mvn clean test 和 mvn clean package，再启动本章并按上表验证。

## 错误响应复测

在本章运行 `mvn clean test`。`ErrorContractTest` 模拟上游返回 502，验证响应保留状态码并隐藏内部地址。`MapperTest` 加载本章的 Mapper XML，核对接口和语句映射。

### 双标签与刷新验收

启动本章后，在仓库根目录执行 `node scripts/browser.mjs 5`。登录后在同一浏览器打开第二页并分别刷新两页，检查页面未进入密码表单、受保护接口返回 200。恢复登录后仍须选择租户才能访问记录。
