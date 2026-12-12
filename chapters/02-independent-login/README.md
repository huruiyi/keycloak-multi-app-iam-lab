# 第 02 章 · 双应用独立登录

在本目录运行 `docker compose up --build -d`。首次启动会初始化 PostgreSQL。查看启动日志用 `docker compose logs -f`，停止用 `docker compose down`。

## 测试账号

本章预置账号的初始密码与用户名相同，仅供本地学习。

| 登录入口 | 用户名 | 初始密码 | 测试内容 |
|:--|:--|:--|:--|
| [App A](http://localhost:18201/) | `zhangsan` | `zhangsan` | 登录采购管理系统并审核单据 |
| [App B](http://localhost:18202/) | `zhangsan` | `zhangsan` | 单独登录供应商管理系统，检查单据状态 |

## 测试步骤

用 `zhangsan` 登录 App A，再打开 App B，使用相同的用户名和密码再次登录。两套系统各有一个 PostgreSQL 数据库和会话。在 App A 通过一条审核后，检查 App B 的单据状态。退出 App A 后刷新 App B，确认 App B 仍保持登录。

点击「生成演示单据」可以反复练习。App A 新增一条待审核采购单，App B 新增一条待审核的供应商申请。新单据显示在列表顶部，不改变历史记录。两套系统分别编号，即使编号相同也属于不同的单据。

在两个标签页打开同一张待审核单据，先后点击「通过审核」。只有首次审核会改变状态，另一个页面提示「已审核，无需重复操作」。

在同一应用的两个标签页先后退出，第二次会直接回到登录页。如果另一标签页已重新登录，旧页面的退出请求会被拒绝，新的登录仍然有效。

## 单独开发

用 JDK 21 和 Maven 打开本目录的 [pom.xml](pom.xml)。[应用源码](src/main/java/demo/keycloak/ch02/) 和 [页面、配置与 SQL](src/main/resources/) 都在本章内。运行 `mvn clean verify` 可生成 `target/chapter-02-independent-login-1.0.0.jar`。修改后再次执行 `docker compose up --build -d` 即可运行本章的新版本。
