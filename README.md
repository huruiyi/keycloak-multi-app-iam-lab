# Keycloak Multi-App IAM Lab · Spring Boot 多应用身份与权限实战

[章节清单](chapters/index.json)

`keycloak-multi-app-iam-lab` 通过十八个可独立运行的章节演示企业身份与访问管理（IAM）。从单应用登录开始，逐步实现单点登录与登出、多租户隔离和统一授权，最后在 ERP 和 OA 中实践菜单、按钮、接口、字段和数据范围控制。

```powershell
git clone https://github.com/huruiyi/keycloak-multi-app-iam-lab.git
cd keycloak-multi-app-iam-lab
```

前八章提供独立源码项目，CH09～CH18 复用 CH08 工程并逐步开放实验功能。采用 Spring Boot **4.2.0** 项目，使用 Java 21、MyBatis-Plus **3.5.19**、PostgreSQL **18** 和 Docker Compose。第 03 至 18 章使用 Keycloak **26.8.2**。各章拥有独立的项目名、端口、网络、数据卷和浏览器会话。

**本地学习账号的初始密码与用户名相同。** 例如，李四的用户名和密码都填 `lisi`，第 03 章的应用账号管理员都填 `iam-admin`，Keycloak 控制台都填 `admin`。

## CH09～CH18 权限管理增强

先读[第 08 章](chapters/08-enterprise-iam/README.md)熟悉 ERP、OA 和权限中心。新章节使用相同的源码、独立的 Compose、回调、身份库和业务库，单独启动即可，不要求上一章在线。按章设置 DEMO_STAGE，治理服务仅在权限中心的 governance profile 开放。

| 章 | 章节说明与编排 | 应用和身份入口 |
|:--|:--|:--|
| 09 | [权限变更影响分析与模拟授权](chapters/09-impact/README.md) · [Compose](chapters/09-impact/compose.yml) | [权限中心](http://localhost:31093/) · [ERP](http://localhost:31091/) · [OA](http://localhost:31092/) · [Keycloak](http://localhost:31090/ch09/admin/) |
| 10 | [数据权限 SQL 过滤与分页](chapters/10-data-scope/README.md) · [Compose](chapters/10-data-scope/compose.yml) | [权限中心](http://localhost:31103/) · [ERP](http://localhost:31101/) · [OA](http://localhost:31102/) · [Keycloak](http://localhost:31100/ch10/admin/) |
| 11 | [权限冲突检测与职责分离](chapters/11-separation/README.md) · [Compose](chapters/11-separation/compose.yml) | [权限中心](http://localhost:31113/) · [ERP](http://localhost:31111/) · [OA](http://localhost:31112/) · [Keycloak](http://localhost:31110/ch11/admin/) |
| 12 | [临时权限、代理授权与自动回收](chapters/12-time-grants/README.md) · [Compose](chapters/12-time-grants/compose.yml) | [权限中心](http://localhost:31123/) · [ERP](http://localhost:31121/) · [OA](http://localhost:31122/) · [Keycloak](http://localhost:31120/ch12/admin/) |
| 13 | [权限申请与多级审批](chapters/13-requests/README.md) · [Compose](chapters/13-requests/compose.yml) | [权限中心](http://localhost:31133/) · [ERP](http://localhost:31131/) · [OA](http://localhost:31132/) · [Keycloak](http://localhost:31130/ch13/admin/) |
| 14 | [权限盘点与定期评审](chapters/14-reviews/README.md) · [Compose](chapters/14-reviews/compose.yml) | [权限中心](http://localhost:31143/) · [ERP](http://localhost:31141/) · [OA](http://localhost:31142/) · [Keycloak](http://localhost:31140/ch14/admin/) |
| 15 | [应用注册与统一接入管理](chapters/15-registration/README.md) · [Compose](chapters/15-registration/compose.yml) | [权限中心](http://localhost:31153/) · [ERP](http://localhost:31151/) · [OA](http://localhost:31152/) · [Keycloak](http://localhost:31150/ch15/admin/) |
| 16 | [权限策略版本管理与回滚](chapters/16-versions/README.md) · [Compose](chapters/16-versions/compose.yml) | [权限中心](http://localhost:31163/) · [ERP](http://localhost:31161/) · [OA](http://localhost:31162/) · [Keycloak](http://localhost:31160/ch16/admin/) |
| 17 | [权限变更实时通知与在线生效](chapters/17-live/README.md) · [Compose](chapters/17-live/compose.yml) | [权限中心](http://localhost:31173/) · [ERP](http://localhost:31171/) · [OA](http://localhost:31172/) · [Keycloak](http://localhost:31170/ch17/admin/) |
| 18 | [企业统一权限管理综合平台](chapters/18-governance/README.md) · [Compose](chapters/18-governance/compose.yml) | [权限中心](http://localhost:31183/) · [ERP](http://localhost:31181/) · [OA](http://localhost:31182/) · [Keycloak](http://localhost:31180/ch18/admin/) |

例如执行 `./scripts/chapters.ps1 up -Chapters 9`，使用 iam-admin 登录权限中心，打开顶部“权限治理”。另开独立浏览器上下文登录 lisi 和 zhangsan。完成后运行 `./scripts/chapters.ps1 down -Chapters 9`。默认保留实验数据。

### 按章在线验收

使用 PowerShell 7.3+、JDK 21、Maven、Docker、Node.js、pnpm 和 Playwright Chromium。先运行 `pnpm install --frozen-lockfile` 和 `pnpm exec playwright install chromium`。目标章端口应空闲。独立验收网段默认为 10.246.(200 + 章号).0/24，若冲突可使用 `-SubnetBase 180` 调整第三段基数。每章使用独立 Compose 项目与临时数据卷，检查所有登录跳转、会话 Cookie 和浏览器场景。脚本退出时清理本轮专用环境，报告保存在仓库同级的 `report/iamqa-*`。

```powershell
./scripts/verify-governance.ps1 -DockerBuild -Chapters (1..18)  # 全部编号章节
./scripts/verify-governance.ps1 -DockerBuild -Chapters 3,8,18  # 只复验指定章节
./scripts/verify-governance.ps1 -Chapters 8  # 使用本地 Maven 构建的 JAR
./scripts/verify-governance.ps1 -Chapters 9
./scripts/verify-governance.ps1 -Chapters 10,11,12
./scripts/verify-governance.ps1
```

`-DockerBuild` 使用仓库中的 Dockerfile。CH01～07 按各章编排构建，CH08～18 在本轮共用一次镜像构建，直接运行镜像内的程序。CH03 默认跑基础版，包含账号禁用和恢复，另见[进阶版的双应用会话与注册验收](chapters/03-sso/advanced/README.md)。省略 `-DockerBuild` 时使用本地 Maven 打包并只读挂载 JAR，支持 CH08～18。

[验收脚本](scripts/verify-governance.ps1)默认按 09 到 18 顺序执行，遇错即停。CH18 将模拟、SQL 分页、职责分离、临时授权、两级申请、盘点、应用准入、回滚、在线刷新和审计串联。只在全新的测试环境执行[会写入实验数据的用例](scripts/governance-test.mjs)。前端源码见[治理工作台](frontend/governance.ts)，服务实现见[治理服务](chapters/08-enterprise-iam/src/main/java/demo/keycloak/ch08/GovernanceService.java)。

修改 CH08 编排或 Realm 后，运行 `node scripts/governance-chapters.mjs --write` 重新生成新章节配置，提交前运行不带参数的命令核对一致性。CH08 保留原来的数据库迁移和授权缓存。CH12 起为保证精确到期，每次决策直接读取数据库。

## 分章启动和测试

在仓库根目录用 PowerShell 5.1 或更高版本运行 [scripts/chapters.ps1](scripts/chapters.ps1)。

```powershell
.\scripts\chapters.ps1 up -Chapters 8
```

只运行部分章节时，可在 up、test 或 down 后附加 `-Chapters 1,3`。章节目录以 [清单](chapters/index.json) 为准，脚本会先核对目录是否齐全。各章使用独立的 `10.237.N.0/24` 网络，N 为章节数字。例如第 03 章可在启动前设置环境变量 `IAM_CH03_SUBNET` 覆盖默认值。

脚本先检查宿主机端口、Compose 项目名、网络、数据卷、应用 Cookie 名和 Keycloak 路径是否重复，再并行构建并启动所选章节。全部十八章同时启动会占用较多资源，建议按需选择。每个应用的登录入口和会话 Cookie 验证成功后会输出一行 `OK`，全部十八章共 48 行。第 03 至 18 章还会校验登录跳转是否到达本章的 Keycloak Realm。

| 常用操作 | 在仓库根目录执行 |
|:--|:--|
| 再次检查所有登录入口 | `.\scripts\chapters.ps1 test` |
| 查看各章运行状态 | `docker compose ls` |
| 停止第 03 章基础实验 | `docker compose -f chapters/03-sso/compose.yml --profile basic down` |
| 停止全部十八章并保留数据 | `.\scripts\chapters.ps1 down` |

默认编排共使用 64 个宿主机端口。CH09～CH18 端口基数为 31000 加章节号乘 10，依次分配给 Keycloak、ERP、OA 和权限中心。第 01 章使用 `18101`，第 02 章使用 `18201`、`18202`，第 03 至 08 章分别使用 `18300–18302`、`18400–18402`、`18500–18502`、`18600–18603`、`18700–18703`、`18800–18803`。各章的 PostgreSQL 只在本章 Docker 网络内监听 `5432`。应用通过独立的宿主机端口映射到各自容器的 `8080`。

## 在第 03 章演示单点登出（SLO）

[第 03 章启动指南](chapters/03-sso/README.md)列出了仅启动基础、仅启动高级和同时启动两套环境的命令。批量章节脚本仍运行基础实验。

1. 用 `lisi` / `lisi` 登录 [App A](http://localhost:18301/)，点击「打开 App B」。新标签页会自动登录同一账号。
2. 在任意一边点击「单点登出」。回到另一个标签页刷新，确认它也回到 Keycloak 登录页。已打开的页面在下次请求时反映会话状态。
3. 用第 02 章对照测试。两个应用都用 `zhangsan` / `zhangsan` 分别登录，退出其中一个，另一个仍可使用。

| 章节 | 点击应用退出按钮后的效果 |
|:--|:--|
| 01、02 | 只结束当前应用的表单登录会话。 |
| 03 | 结束本章当前浏览器的 Keycloak 会话。Keycloak 通过后端通知让 App A 和 App B 的对应会话一起失效。 |
| 04、05、07 | 只退出当前应用。返回应用时可通过 Keycloak 自动登录，选择「切换账号」并确认后可重新输入账号。 |
| 06 | 只退出当前应用。管理员可在权限中心单独执行「清除 SSO 会话」，撤销指定用户的会话。 |
| 08 | 「仅退出当前应用」保留单点登录，其他应用不受影响。退出页可直接「切换账号」，与「退出全部应用」一样，会结束本浏览器中 ERP、OA 和权限中心的本次单点登录，回到统一登录页。 |

可在同一浏览器中用李四登录 [第 03 章 App A](http://localhost:18301/)，再用张三登录 [第 04 章 App A](http://localhost:18401/)。从 [第 03 章 App B](http://localhost:18302/) 退出后，刷新第 03 章 App A 会回到登录页，打开 [第 04 章 App B](http://localhost:18402/) 仍会以张三的身份进入。演示账号见下方「逐章操作」。

## 单独开发和运行一章

可以将任意一个章节目录单独复制到仓库外，或在 IDE 中直接打开该章的 `pom.xml`。每章自带 `src/`、`infrastructure/`、`Dockerfile`、`compose.yml` 和本章所需的 Realm 配置。章内多个应用使用本章的同一份构建产物，由 Compose 分别配置客户端、数据库和会话。

第 03 章将基础实验的 Maven 项目放在 `basic/backend/`，独立的 Nginx 前端放在 `basic/frontend/`，高级实验在 `advanced/`。单独开发基础实验时，从仓库根目录执行以下命令。

```powershell
cd chapters/03-sso/basic
docker compose up --build -d
docker compose ps
```

Docker 会在章内构建应用并启动依赖。容器进入 `running` 后，Spring Boot 还需要几秒钟启动。可用 `docker compose logs -f app-a app-b` 查看两个应用的 `Started DemoApplication` 日志，再打开 [App A](http://localhost:18301/) 和 [App B](http://localhost:18302/)。请使用 `localhost`，与 Keycloak 回调地址一致。修改本章源码后，再次执行 `docker compose up --build -d`。查看日志用 `docker compose logs -f`，停止用 `docker compose down`。

使用本机 JDK 21 和 Maven 时，在 Maven 项目目录（第 03 章基础实验为 `basic/backend/`）执行 `mvn clean verify`，可执行 JAR 生成在本章的 `target/`。根目录 [pom.xml](pom.xml) 仅用于聚合构建，在根目录执行 `mvn clean verify` 可一次构建前八章及新章节共用的工程。从根目录也可用 `docker compose -f chapters/03-sso/compose.yml --profile basic up --build -d` 指定单章。

`down` 保留数据。Keycloak Realm 文件和本地演示账号仅在首次初始化时写入。旧数据卷会沿用之前设置的密码和客户端配置。要恢复某章的初始数据，在该章执行 `docker compose down -v` 后重新启动。该操作会清空此章数据库以及 Keycloak 中的本章用户和配置。

| 章 | 章节说明与编排 | 应用和身份入口 |
|:--|:--|:--|
| 01 | [单应用表单登录](chapters/01-local-login/README.md) · [Compose](chapters/01-local-login/compose.yml) | [App A](http://localhost:18101/) |
| 02 | [双应用独立登录](chapters/02-independent-login/README.md) · [Compose](chapters/02-independent-login/compose.yml) | [App A](http://localhost:18201/) · [App B](http://localhost:18202/) |
| 03 | [OIDC 单点登录、用户映射、单点登出](chapters/03-sso/README.md) · [Compose](chapters/03-sso/compose.yml) | [App A](http://localhost:18301/) · [App B](http://localhost:18302/) · [Keycloak](http://localhost:18300/ch03/admin/) |
| 04 | [SSO 与应用独立授权](chapters/04-app-authorization/README.md) · [Compose](chapters/04-app-authorization/compose.yml) | [App A](http://localhost:18401/) · [App B](http://localhost:18402/) · [Keycloak](http://localhost:18400/ch04/admin/) |
| 05 | [统一用户中心与多租户](chapters/05-multitenant/README.md) · [Compose](chapters/05-multitenant/compose.yml) | [App A](http://localhost:18501/) · [App B](http://localhost:18502/) · [Keycloak](http://localhost:18500/ch05/admin/) |
| 06 | [集中授权与用户生命周期](chapters/06-permission-center/README.md) · [Compose](chapters/06-permission-center/compose.yml) | [App A](http://localhost:18601/) · [App B](http://localhost:18602/) · [权限中心](http://localhost:18603/) · [Keycloak](http://localhost:18600/ch06/admin/) |
| 07 | [Realm、企业 IdP 与 Organizations](chapters/07-identity-isolation/README.md) · [Compose](chapters/07-identity-isolation/compose.yml) | [北辰](http://localhost:18701/) · [海岳](http://localhost:18702/) · [合作伙伴门户](http://localhost:18703/) · [Keycloak](http://localhost:18700/ch07/admin/) |
| 08 | [企业级权限管理](chapters/08-enterprise-iam/README.md) · [Compose](chapters/08-enterprise-iam/compose.yml) | [权限中心](http://localhost:18803/) · [ERP](http://localhost:18801/) · [OA](http://localhost:18802/) · [Keycloak](http://localhost:18800/ch08/admin/) |

## 逐章操作

点击场景名称查看登录入口、测试账号和初始密码。

[场景一](#场景一测试账号) · [场景二](#场景二测试账号) · [场景三](#场景三测试账号) · [场景四](#场景四测试账号) · [场景五](#场景五测试账号) · [场景六](#场景六测试账号) · [场景七](#场景七测试账号) · [场景八](chapters/08-enterprise-iam/README.md#测试账号)

所有账号、密码和客户端密钥仅供本地演示。表中列出首次初始化时的密码，修改后请使用新密码。同一章内要同时测试不同用户，可分别使用普通窗口和隐私窗口。

1. **单应用登录。** 用 `zhangsan / zhangsan` 登录，查看当前角色并审核单据。应用用 Spring Security 表单认证，密码以 BCrypt 哈希保存。
2. **双应用独立登录。** App A 和 App B 均使用 `zhangsan / zhangsan`。在同一浏览器依次打开两套系统，第二套系统要求单独登录。分别审核一条单据，状态仅写入当前应用数据库。
3. **SSO 和业务用户映射。** 可先运行 `docker compose -f chapters/03-sso/compose.yml --profile basic up -d keycloak`，进入控制台查看 `demo` Realm 的两个 Client。启动全章后，用 `lisi / lisi` 登录 App A，再打开 App B。两边 `/api/me` 的 `subject` 相同，各自首次访问时按该 `sub` 建立本地映射。在任一应用点击「单点登出」后，重新访问两个应用都会要求登录。Keycloak 登录页开放注册。另用 `iam-admin / iam-admin` 登录，在「应用账号」停用已映射用户，该应用的现有会话也会失去业务访问权限。
4. **应用独立授权。** 同一个张三在 App A 是采购管理员，在 App B 是供应商普通用户。打开「业务单据」比较可见记录和审核按钮。李四使用 `lisi / lisi`，在 App B 有管理权限。目标账号在相应应用首次登录后，管理员可在当前应用授予或撤销角色。
5. **统一用户中心与多租户。** 用张三登录，切换北辰科技与海岳集团，再切换组织。北辰的张三可在 App A 审核全租户单据。海岳的张三在 App A 仅能审核所属组织的单据，在 App B 有租户范围的审核权限。远山商贸只对李四开放。用户中心集中保存用户资料、租户和组织关系，两个应用以只读账号查询该目录，并在各自数据库维护租户角色、菜单、按钮和业务数据。
6. **集中授权与生命周期。** 用 `iam-admin / iam-admin` 打开权限中心的「用户与统一授权」，创建用户、设置临时密码、分配租户与组织、授予应用角色，再启用账号。用户首次登录时需要修改临时密码。还可以改资料、重置密码、清除 SSO 会话或离职归档。归档会停用 Keycloak 账号并移除成员关系和角色，保留业务身份和审计记录。禁用和离职先更新目录再撤销 Keycloak 会话。如果 Keycloak 请求失败，中心会拒绝该账号的业务请求，管理员可以重试相同操作。业务应用调用中心获取用户上下文和权限，实时检查令牌的签名、发行者、受众及调用应用。
7. **企业身份隔离。** 北辰和海岳的 Realm 都使用 `staff / staff`。同名账号的身份各自独立，配置了不同密码策略。北辰还可经「北辰企业身份提供商」用 `corporate / corporate` 登录，独立的 `acme-idp` Realm 模拟企业 IdP。合作伙伴门户展示共享 Realm 中的 Keycloak Organizations，张三和李四分别属于北辰、海岳，`/api/me` 可查看组织声明。共享 Realm 下的业务租户权限见第 05 章。
8. **企业级权限管理。** 用 `iam-admin / iam-admin` 进入 [统一权限中心](http://localhost:18803/)，管理 ERP 与 OA 的 36 个模块、157 个目录、1000 个菜单和 8000 项操作权限。另开隐私窗口用 `lisi / lisi` 登录 [ERP](http://localhost:18801/)，对照直接授权、权限包和岗位角色对按钮、接口、金额字段和数据范围的影响。详见[第 08 章操作说明](chapters/08-enterprise-iam/README.md)。

各章 Keycloak 管理员均为 `admin / admin`。第 03 至 06 章和第 08 至 18 章的演示用户凭据相同，各章可以分别修改。Flyway SQL 定义演示角色、菜单和数据范围，管理页面支持授予与撤销角色。业务变更表单启用 CSRF 保护，业务 API 使用当前应用的浏览器会话。`GET /api/me` 返回登录用户和授权上下文，第 01、02、04 至 06 章的 `GET /api/records` 返回当前会话可见的单据。第 08 章按菜单访问 `GET /api/documents/{code}?tenant=1`。应用用数据库中的当前成员关系与业务授权校验每次请求。

## 原始架构设计

我建议把这个方案分成 **7 个阶段，从最简单的单应用登录，一直讲到大型企业、多租户、统一身份与权限中心**。

先明确一个设计原则：

**Keycloak 解决的是用户身份认证问题，不一定要承担所有用户、租户、组织、角色、权限的业务管理工作。**

对于 Spring Boot 项目，应该根据业务复杂度逐步扩展，不要一开始就设计成庞大的 IAM 平台。

下面以两个 Spring Boot 应用为基础，逐步扩展。

# Spring Boot + Keycloak 单点登录架构设计
## 从入门到企业级多租户统一身份认证与权限管理

---

# 一、先理解整体架构

假设我们有两个独立的 Spring Boot 应用：

| 应用 | 说明 |
|---|---|
| App A | 采购管理系统 |
| App B | 供应商管理系统 |
| Keycloak | 统一身份认证中心 |

希望实现：

1. 用户只需要注册一次。
2. 用户只需要登录一次。
3. 两个应用共用一套账号密码。
4. 用户可以属于多个租户。
5. 每个租户可以有多个组织。
6. 用户在不同租户可以拥有不同角色。
7. 每个应用可以拥有自己独立的菜单、按钮、数据权限。

最终可以逐步发展成：

```text
                  用户浏览器
                       |
             +---------+---------+
             |                   |
             v                   v
          App A                App B
       采购管理系统          供应商管理系统
             |                   |
             +---------+---------+
                       |
                       v
                  Keycloak
                 统一认证中心
                       |
                       v
                 统一用户中心
                       |
             +---------+---------+
             |                   |
             v                   v
          业务数据库A          业务数据库B
          用户角色              用户角色
          菜单权限              菜单权限
          数据权限              数据权限
```

先记住：

- Keycloak：负责证明你是谁。
- 用户中心：负责管理你属于哪个租户、哪个组织。
- Spring Boot：负责判断你在当前应用能做什么。

---

# 二、场景一：最简单的单应用登录

## 场景一测试账号

| 登录入口 | 用户名 | 初始密码 | 测试内容 |
|:--|:--|:--|:--|
| [App A](http://localhost:18101/) | `zhangsan` | `zhangsan` | 用本地账号登录，查看角色并审核采购单 |

## 业务需求

只有一个 Spring Boot 应用。

用户打开系统，输入用户名和密码，登录成功后进入系统。

```text
浏览器
   |
   v
Spring Boot
   |
   v
数据库
   |
   +-- sys_user
   +-- sys_role
   +-- sys_permission
```

### 数据存在哪里？

全部存放在 Spring Boot 对应的数据库中。

| 数据 | 存储位置 |
|---|---|
| 用户名 | Spring Boot 数据库 |
| 密码 | Spring Boot 数据库（安全哈希） |
| 用户资料 | Spring Boot 数据库 |
| 租户 | Spring Boot 数据库 |
| 组织 | Spring Boot 数据库 |
| 角色 | Spring Boot 数据库 |
| 权限 | Spring Boot 数据库 |

### 是否需要 Keycloak？

不需要。

Spring Security 就能实现。

### 适用场景

- 单体应用。
- 用户量不大。
- 没有多个系统统一登录的需求。

---

# 三、场景二：多个应用，各自独立登录

## 场景二测试账号

| 登录入口 | 用户名 | 初始密码 | 测试内容 |
|:--|:--|:--|:--|
| [App A](http://localhost:18201/) | `zhangsan` | `zhangsan` | 登录采购管理系统并审核单据 |
| [App B](http://localhost:18202/) | `zhangsan` | `zhangsan` | 单独登录供应商管理系统，检查单据状态 |

## 业务需求

现在有两个 Spring Boot 应用：

App A 和 App B。

两个应用都有自己的用户表。

```text
             用户
              |
       +------+------+
       |             |
       v             v
     App A         App B
       |             |
       v             v
    数据库A        数据库B
    sys_user       sys_user
    sys_role       sys_role
```

张三在两个应用中的用户名和初始密码都为 `zhangsan`。各自的用户表和会话独立，需要登录两次。

### 问题

1. 用户需要分别登录。
2. 修改密码需要修改两次。
3. 用户离职需要分别禁用。
4. 两个应用的用户信息容易不一致。

### 是否推荐？

如果两个系统需要统一登录，不推荐这种方式。

---

# 四、场景三：两个应用，实现真正的单点登录（SSO）

这是 Keycloak 最基础、也是最典型的应用场景。

## 场景三测试账号

| 登录入口 | 用户名 | 初始密码 | 测试内容 |
|:--|:--|:--|:--|
| [App A](http://localhost:18301/)、[App B](http://localhost:18302/) | `zhangsan` | `zhangsan` | 登录 A 后直接访问 B，退出后检查两边的会话 |
| [App A](http://localhost:18301/)、[App B](http://localhost:18302/) | `lisi` | `lisi` | 换成李四登录，对比两个应用中同一用户的 `subject` |
| [App A](http://localhost:18301/)、[App B](http://localhost:18302/) | `iam-admin` | `iam-admin` | 在「应用账号」中启用或停用已映射的用户 |
| [Keycloak 控制台](http://localhost:18300/ch03/admin/) | `admin` | `admin` | 查看 `demo` Realm 的用户和客户端 |

**禁用张三后如何切换账号？** 在 403 页点击「退出并切换账号」→「重新登录」，用 `lisi` 或 `iam-admin` 登录。退出会结束同一浏览器中本章 App A 和 App B 的单点登录会话。也可打开 [App A 退出页](http://localhost:18301/logout) 或 [App B 退出页](http://localhost:18302/logout) 确认退出。

**如何恢复张三？** 在独立浏览器会话中用 `iam-admin` 进入 [App A 的应用账号](http://localhost:18301/admin/accounts) 或 [App B 的应用账号](http://localhost:18302/admin/accounts)，在 `zhangsan` 行点击「启用」。两个应用分别保存账号状态，若都已禁用，需分别启用。张三原来的 403 页可点击「重试访问首页」。

## 业务需求

App A 和 App B：

- 共用一套用户名和密码。
- 登录 App A 后，访问 App B 不需要重新输入密码。
- 用户退出统一认证中心后，可以实现两个应用的统一注销。

## 4.1 架构

```text
                   浏览器
                     |
             +-------+-------+
             |               |
             v               v
           App A           App B
             |               |
             |               |
             +-------+-------+
                     |
                     v
                  Keycloak
                     |
                     v
                  用户数据库
```

## 4.2 Keycloak 创建几个 Client？

创建一个 Realm，两个 Client。

| 类型 | 名称 | 说明 |
|---|---|---|
| Realm | demo | 统一身份认证空间 |
| Client | app-a | App A |
| Client | app-b | App B |

注意：

一个独立的应用通常对应一个 Client，而不是一个用户对应一个 Client。

## 4.3 用户存在哪里？

用户账号和密码统一存储在 Keycloak。

例如：

| 用户ID | 用户名 | 密码 | 邮箱 |
|---|---|---|---|
| 1001 | zhangsan | 安全存储 | a@qq.com |
| 1002 | lisi | 安全存储 | b@qq.com |

App A 和 App B 不再保存用户密码。

但是两个应用仍然可以有自己的业务用户表。

例如：

App A：

```text
sys_user
------------------------------
id
keycloak_user_id
username
real_name
status
```

App B：

```text
sys_user
------------------------------
id
keycloak_user_id
username
real_name
status
```

其中：

`keycloak_user_id` 对应 Keycloak Token 中的 `sub`。

两个应用通过这个字段识别同一个用户。

## 4.4 登录流程

第一次登录：

```text
用户访问 App A
       |
       v
发现没有登录
       |
       v
跳转 Keycloak
       |
       v
输入用户名和密码
       |
       v
Keycloak 验证成功
       |
       v
返回 App A
       |
       v
App A 建立本地登录状态
```

接着访问 App B：

```text
用户访问 App B
       |
       v
发现 App B 没有本地登录状态
       |
       v
跳转 Keycloak
       |
       v
Keycloak 发现浏览器已有 SSO Session
       |
       v
无需再次输入密码
       |
       v
返回 App B
       |
       v
App B 建立自己的登录状态
```

这里要注意：

两个应用并不共享 Spring Boot Session。

它们共享的是 Keycloak 的统一认证状态。

### 适用场景

- 多个独立应用。
- 用户共用一套账号。
- 需要单点登录。
- 用户属性和权限还不复杂。

这是第一个建议实际动手实现的阶段。

---

# 五、场景四：单点登录 + 各应用独立权限

这个阶段开始涉及真正的业务权限管理。

## 场景四测试账号

| 登录入口 | 用户名 | 初始密码 | 测试内容 |
|:--|:--|:--|:--|
| [App A](http://localhost:18401/)、[App B](http://localhost:18402/) | `zhangsan` | `zhangsan` | 在 A 是采购管理员，在 B 是供应商普通用户 |
| [App A](http://localhost:18401/)、[App B](http://localhost:18402/) | `lisi` | `lisi` | 在 A 是采购普通用户，在 B 是供应商管理员 |
| [App A](http://localhost:18401/)、[App B](http://localhost:18402/) | `iam-admin` | `iam-admin` | 在「应用账号」中管理当前应用的用户状态 |
| [Keycloak 控制台](http://localhost:18400/ch04/admin/) | `admin` | `admin` | 查看 `demo` Realm 的用户和客户端 |

在 403 页点击「退出当前应用」→「切换账号」，在 Keycloak 确认退出后可换用其他账号。若要恢复已禁用的账号，用 `iam-admin` 进入 [App A 的应用账号](http://localhost:18401/admin/accounts) 或 [App B 的应用账号](http://localhost:18402/admin/accounts)，在对应用户行点击「启用」。

## 业务需求

App A 和 App B：

- 用户共用。
- 密码共用。
- 登录状态统一。
- 但是两个应用的角色不同。
- 菜单、按钮、数据权限各自管理。

例如：

张三登录两个应用。

App A：

```text
张三
  |
  +-- 系统管理员
  +-- 采购管理员
  +-- 采购审核员
```

App B：

```text
张三
  |
  +-- 供应商管理员
  +-- 普通用户
```

同一个用户，在两个系统中拥有不同权限。

## 5.1 架构

```text
                  Keycloak
                 统一认证
                      |
             +--------+--------+
             |                 |
             v                 v
           App A             App B
             |                 |
             v                 v
          数据库A            数据库B
             |                 |
          sys_user          sys_user
          sys_role          sys_role
          sys_menu          sys_menu
          sys_permission    sys_permission
```

## 5.2 数据如何划分？

| 数据 | Keycloak | App A | App B |
|---|---|---|---|
| 用户名 | ✓ | 可冗余 | 可冗余 |
| 密码 | ✓ | × | × |
| 邮箱 | ✓ | 可冗余 | 可冗余 |
| 用户基本资料 | 少量 | ✓ | ✓ |
| 角色 | 可选 | ✓ | ✓ |
| 菜单 | × | ✓ | ✓ |
| 按钮权限 | × | ✓ | ✓ |
| 数据权限 | × | ✓ | ✓ |

这里 Keycloak 的 Realm Role、Client Role 可以用于少量身份级角色或者应用访问控制。

但是不要把几百个业务角色、菜单、按钮权限全部搬到 Keycloak。

### 适用场景

这是很多企业系统的实际架构。

特点：

- 统一身份认证。
- 业务系统独立。
- 权限互不干扰。
- 应用可以独立开发和部署。

---

# 六、场景五：单点登录 + 统一用户中心 + 多租户

## 场景五测试账号

| 登录入口 | 用户名 | 初始密码 | 测试内容 |
|:--|:--|:--|:--|
| [App A](http://localhost:18501/)、[App B](http://localhost:18502/) | `zhangsan` | `zhangsan` | 切换北辰科技和海岳集团，比较可审核的单据 |
| [App A](http://localhost:18501/)、[App B](http://localhost:18502/) | `lisi` | `lisi` | 以普通用户身份访问北辰科技和远山商贸 |
| [App A](http://localhost:18501/)、[App B](http://localhost:18502/) | `iam-admin` | `iam-admin` | 未分配租户，登录后可看到「当前账号没有可用租户」 |
| [Keycloak 控制台](http://localhost:18500/ch05/admin/) | `admin` | `admin` | 查看 `demo` Realm 的用户和客户端 |

## 业务需求

这是我最建议作为企业级目标方案的阶段。

因为现在的业务需求已经不只是多个应用共用账号密码了。

还涉及：

- 用户有很多属性。
- 用户属于多个租户。
- 每个租户有多个组织。
- 用户在不同租户可能有不同角色。
- 多个应用需要共享同一套用户和组织信息。

这种情况下，需要增加统一用户中心。

## 6.1 架构

```text
                      浏览器
                         |
                +--------+--------+
                |                 |
                v                 v
              App A             App B
                |                 |
                +--------+--------+
                         |
                         v
                      Keycloak
                     统一认证
                         |
                         v
                   统一用户中心
                         |
             +-----------+-----------+
             |           |           |
             v           v           v
           用户表      租户表      组织表
             |
             v
          用户关联关系
             |
      +------+------+
      |             |
      v             v
    App A          App B
    数据库         数据库
    业务权限       业务权限
```

注意：

统一用户中心可以先作为一个独立数据库模块存在，不一定立即拆成一个独立微服务。

## 6.2 统一用户中心应该有哪些表？

建议先设计以下核心表。

### 用户表：sys_user

保存统一业务用户资料。

| 字段 | 说明 |
|---|---|
| id | 业务用户ID |
| keycloak_user_id | Keycloak 用户ID |
| username | 用户名 |
| real_name | 真实姓名 |
| phone | 手机号 |
| email | 邮箱 |
| status | 业务状态 |

`keycloak_user_id` 必须唯一。

不要用用户名或者手机号作为关联 Keycloak 的主键。

### 租户表：sys_tenant

| 字段 | 说明 |
|---|---|
| id | 租户ID |
| tenant_code | 租户编码 |
| tenant_name | 租户名称 |
| status | 状态 |
| expire_time | 到期时间 |

### 组织表：sys_org

| 字段 | 说明 |
|---|---|
| id | 组织ID |
| tenant_id | 所属租户 |
| parent_id | 上级组织 |
| org_name | 组织名称 |
| org_type | 组织类型 |

通过 `parent_id` 实现组织树。

### 用户租户关联表：sys_user_tenant

为什么需要这张表？

因为一个用户可能属于多个租户。

例如：

张三：

| 用户 | 租户 |
|---|---|
| 张三 | 租户A |
| 张三 | 租户B |
| 张三 | 租户C |

不能简单在 sys_user 中只放一个 tenant_id。

### 用户组织关联表：sys_user_org

一个用户可以属于一个或多个组织。

| 用户 | 租户 | 组织 |
|---|---|---|
| 张三 | 租户A | 研发部 |
| 张三 | 租户A | 财务部 |
| 张三 | 租户B | 技术部 |

### 关系图

```text
                  sys_user
                      |
                      |
                sys_user_tenant
                      |
                      v
                  sys_tenant
                      |
                      |
                    sys_org
                      |
                      |
                 sys_user_org
                      |
                      v
                  用户组织关系
```

实际数据库中，用户、租户、组织都是通过关联表实现多对多关系。

## 6.3 角色放在哪里？

这里要区分：

租户角色和应用业务角色。

假设张三属于两个租户：

租户A：

```text
张三
  |
  +-- 租户A
        |
        +-- 管理员
```

租户B：

```text
张三
  |
  +-- 租户B
        |
        +-- 普通用户
```

如果 App A 和 App B 的角色体系不同，还要进一步区分：

```text
张三
  |
  +-- 租户A
  |     |
  |     +-- App A：采购管理员
  |     |
  |     +-- App B：供应商审核员
  |
  +-- 租户B
        |
        +-- App A：普通用户
        |
        +-- App B：供应商管理员
```

所以角色关联应该考虑：

- 用户。
- 租户。
- 应用。
- 角色。

例如：

`sys_user_role`

```text
id
user_id
tenant_id
app_code
role_id
```

这样一个用户在不同租户、不同应用可以拥有不同角色。

## 6.4 用户登录后的流程

```text
1. 用户访问 App A
        |
2. 跳转 Keycloak
        |
3. Keycloak 验证身份
        |
4. 返回 Token
        |
5. App A 获取 Token 中的 sub
        |
6. 查询统一用户中心
        |
7. 获取用户资料
        |
8. 查询用户所属租户
        |
9. 用户选择当前租户
        |
10. 查询当前租户下的组织
        |
11. 查询 App A 对应角色
        |
12. 加载菜单、按钮、数据权限
        |
13. 进入系统
```

例如登录后得到：

```json
{
  "userId": 1001,
  "username": "zhangsan",
  "tenants": [
    {
      "tenantId": 1,
      "tenantName": "租户A"
    },
    {
      "tenantId": 2,
      "tenantName": "租户B"
    }
  ]
}
```

用户选择租户A后，再查询租户A下的组织和角色。

注意：前端传递的 tenantId 不能直接信任，后端必须验证用户是否属于该租户。

### 适用场景

- SaaS 多租户系统。
- 多个业务系统共用用户。
- 用户可以属于多个企业。
- 企业有组织架构。
- 不同租户拥有不同业务角色。
- 需要统一用户生命周期管理。

**这是目前最推荐的目标架构。**

---

# 七、场景六：统一身份中心 + 统一用户中心 + 统一权限中心

## 场景六测试账号

| 登录入口 | 用户名 | 初始密码 | 测试内容 |
|:--|:--|:--|:--|
| [App A](http://localhost:18601/)、[App B](http://localhost:18602/) | `zhangsan` | `zhangsan` | 切换北辰科技和海岳集团，检查两个应用的授权范围 |
| [App A](http://localhost:18601/)、[App B](http://localhost:18602/) | `lisi` | `lisi` | 查看北辰科技和远山商贸的单据，验证普通用户权限 |
| [权限中心](http://localhost:18603/) | `iam-admin` | `iam-admin` | 在「用户与统一授权」中管理用户、分配角色并查看审计记录 |
| [Keycloak 控制台](http://localhost:18600/ch06/admin/) | `admin` | `admin` | 查看 `demo` Realm 的用户和客户端 |

## 业务需求

当系统进一步扩大，可能出现：

- 10 个 Spring Boot 应用。
- 20 个微服务。
- 数百种业务角色。
- 多租户。
- 多级组织。
- 复杂的数据权限。
- 跨应用的统一授权。
- 统一权限审计。

这时可以考虑把权限管理也抽取出来。

## 7.1 架构

```text
                       用户浏览器
                            |
               +------------+------------+
               |            |            |
               v            v            v
             App A        App B        App C
               |            |            |
               +------------+------------+
                            |
                            v
                         Keycloak
                        身份认证中心
                            |
                            v
                        用户中心
                            |
                            v
                        权限中心
                            |
             +--------------+--------------+
             |              |              |
             v              v              v
          角色管理       权限管理        数据权限
             |              |              |
             +--------------+--------------+
                            |
                            v
                       授权服务
```

## 7.2 权限中心管理什么？

| 模块 | 说明 |
|---|---|
| 用户管理 | 统一用户 |
| 租户管理 | 统一租户 |
| 组织管理 | 统一组织 |
| 角色管理 | 统一角色 |
| 权限管理 | 统一权限 |
| 资源管理 | 系统资源 |
| 菜单管理 | 菜单权限 |
| 数据权限 | 数据范围 |
| 授权管理 | 用户角色关系 |
| 审计管理 | 权限变更记录 |

## 7.3 应用如何使用权限中心？

例如 App A 请求：

```text
用户张三
   |
   v
App A
   |
   v
权限中心
   |
   v
判断：
当前用户是否属于租户A？
是否拥有采购管理员角色？
是否拥有采购审核权限？
是否可以访问当前数据？
   |
   v
返回授权结果
```

应用根据授权结果决定是否允许操作。

这里可以采用：

- RBAC：基于角色的访问控制。
- ABAC：基于属性的访问控制。
- RBAC + ABAC：结合使用。

例如：

RBAC 判断用户是否是采购管理员。

ABAC 判断用户只能访问自己所属组织的数据。

### 优缺点

优点：

- 权限规则统一。
- 多个应用共用授权体系。
- 统一审计。
- 便于复杂权限治理。

缺点：

- 架构复杂。
- 服务之间依赖增加。
- 权限中心成为重要基础设施。
- 需要处理缓存、性能和服务不可用问题。

### 适用场景

大型企业平台、多业务系统、复杂组织和统一权限治理。

不建议初学阶段直接采用。

---

# 八、场景七：大型 SaaS，多企业身份隔离

## 场景七测试账号

| 登录入口 | 用户名 | 初始密码 | 测试内容 |
|:--|:--|:--|:--|
| [北辰科技](http://localhost:18701/) | `staff` | `staff` | 登录北辰的 `acme` Realm |
| [海岳集团](http://localhost:18702/) | `staff` | `staff` | 登录海岳的 `beta` Realm，对比同名用户的 `subject` |
| [北辰科技](http://localhost:18701/) → 北辰企业身份提供商 | `corporate` | `corporate` | 先在北辰登录页选择企业身份提供商，再输入账号密码 |
| [合作伙伴门户](http://localhost:18703/) | `zhangsan` | `zhangsan` | 查看北辰科技的组织声明 |
| [合作伙伴门户](http://localhost:18703/) | `lisi` | `lisi` | 查看海岳集团的组织声明 |
| [Keycloak 控制台](http://localhost:18700/ch07/admin/) | `admin` | `admin` | 查看各企业的 Realm 和 `partners` 中的组织 |

## 业务需求

这是更复杂的一类场景。

例如：

一个 SaaS 平台有 1000 家企业。

每家企业都有：

- 独立用户。
- 独立组织。
- 独立登录策略。
- 独立身份提供商。
- 独立管理员。

这时候还要考虑 Keycloak 的 Realm 和 Organizations。

## 8.1 方案一：一个 Realm，多个租户

```text
                  Keycloak
                      |
                   Realm
                      |
          +-----------+-----------+
          |           |           |
          v           v           v
        租户A        租户B        租户C
          |           |           |
        用户A        用户B        用户C
```

所有用户在同一个 Realm。

租户、组织关系主要由业务用户中心管理。

优点：

- 配置简单。
- 统一用户认证。
- 方便跨租户用户。
- Realm 数量少。
- 运维成本低。

适合大多数 SaaS 系统。

## 8.2 方案二：一个 Realm 对应一个租户

```text
                   Keycloak
                       |
          +------------+------------+
          |            |            |
          v            v            v
        Realm A      Realm B      Realm C
          |            |            |
        用户A         用户B         用户C
```

每个企业独立一个 Realm。

优点：

- 用户身份隔离更强。
- 每个租户可以独立认证配置。
- 可以设置不同登录策略。
- 可以使用不同身份提供商。
- 管理员权限可以按 Realm 隔离。

缺点：

- Realm 数量多。
- 配置和升级管理复杂。
- 用户跨租户访问困难。
- 运维成本较高。

适合对身份隔离有明确要求的大型企业客户。

## 8.3 Keycloak Organizations 是否有用？

有用。

Keycloak 的 Organizations 功能主要面向 B2B 身份管理。

例如：

- 企业成员管理。
- 企业邀请。
- 企业域名。
- 企业身份提供商。
- 企业成员分组。
- 组织相关身份信息传递。

但它不能直接替代完整的业务租户中心。

例如：

企业合同、套餐、账单、企业业务状态、复杂数据权限，仍然应该放在业务数据库中。

---

# 九、所有场景的对比

| 场景 | Keycloak | 用户中心 | 权限中心 | 适用情况 |
|---|---|---|---|---|
| 场景一：单应用 | 不需要 | 不需要 | 不需要 | 简单单体应用 |
| 场景二：多应用独立登录 | 不需要 | 可选 | 不需要 | 各系统独立 |
| 场景三：多应用 SSO | 需要 | 简单映射 | 不需要 | 统一登录 |
| 场景四：SSO + 独立权限 | 需要 | 简单映射 | 不需要 | 企业多应用 |
| 场景五：统一用户中心 | 需要 | 需要 | 不需要 | 多租户企业系统 |
| 场景六：统一权限中心 | 需要 | 需要 | 需要 | 大型企业平台 |
| 场景七：身份隔离 | 需要 | 需要 | 按需 | 大型 SaaS |

---

# 十、最终推荐的目标架构

结合前面的需求：

- Spring Boot 应用。
- 多个独立业务系统。
- 统一登录。
- 用户属性较多。
- 用户属于多个租户。
- 租户具有组织架构。
- 用户在不同租户有不同角色。
- 不同应用拥有独立菜单、按钮和数据权限。

我建议采用：

**场景五：Keycloak + 统一用户中心 + 应用独立权限。**

暂时不建设完整的统一权限中心。

## 10.1 目标架构

```text
                         浏览器
                            |
                +-----------+-----------+
                |                       |
                v                       v
              App A                   App B
                |                       |
                |                       |
                +-----------+-----------+
                            |
                            v
                        Keycloak
                       统一身份认证
                            |
                            |
                       用户身份 sub
                            |
                            v
                      统一用户中心
                            |
             +--------------+--------------+
             |              |              |
             v              v              v
          用户管理        租户管理        组织管理
             |
             v
          用户租户关系
             |
             v
          用户组织关系
             |
             |
        +----+--------------------+
        |                         |
        v                         v
      App A                     App B
        |                         |
        v                         v
      数据库A                   数据库B
        |                         |
     用户角色                   用户角色
     菜单权限                   菜单权限
     按钮权限                   按钮权限
     数据权限                   数据权限
```

## 10.2 组件数量

假设现在有两个 Spring Boot 应用：

| 组件 | 数量 |
|---|---:|
| Keycloak | 1 |
| Realm | 1 |
| Client | 2 |
| Spring Boot 应用 | 2 |
| 统一用户中心 | 1 |
| 权限中心 | 0 |
| 业务数据库 | 2（可以根据实际部署合并） |

统一用户中心可以先作为一个独立模块，和其中一个 Spring Boot 项目部署在一起，也可以独立部署。

不需要一开始就拆分成微服务。

## 10.3 数据归属最终清单

| 数据 | 存储位置 | 说明 |
|---|---|---|
| 用户名 | Keycloak | 身份账号 |
| 密码 | Keycloak | 统一密码 |
| 邮箱 | Keycloak | 身份属性 |
| 手机号 | Keycloak | 身份属性 |
| 用户真实姓名 | 用户中心 | 业务资料 |
| 员工编号 | 用户中心 | 业务资料 |
| 用户头像 | 用户中心 | 业务资料 |
| 租户 | 用户中心 | 统一租户 |
| 组织 | 用户中心 | 统一组织树 |
| 用户租户关系 | 用户中心 | 多对多 |
| 用户组织关系 | 用户中心 | 多对多 |
| 业务角色 | 各应用 | 独立管理 |
| 菜单权限 | 各应用 | 独立管理 |
| 按钮权限 | 各应用 | 独立管理 |
| 数据权限 | 各应用 | 独立管理 |
| SSO Session | Keycloak | 统一认证会话 |
| 应用 Session | 各应用 | 本地登录会话 |

---

# 十一、实际开发应该分几步？

不要一次性开发全部功能。

建议分为以下六个阶段。

### 第一阶段：Keycloak 基础部署

目标：

- Docker 部署 Keycloak。
- 创建 Realm。
- 创建两个 Client。
- 创建几个测试用户。
- 测试用户登录。

验收：

能够通过 Keycloak 登录。

### 第二阶段：Spring Boot 接入

目标：

- 创建 App A。
- 创建 App B。
- 接入 Spring Security OAuth2 Client。
- 配置 OIDC。
- 实现授权码登录。
- 实现单点登录。
- 实现单点注销。

验收：

先登录 A，再打开 B，不需要重新输入密码。

### 第三阶段：业务用户映射

目标：

- 两个应用建立 sys_user。
- 使用 Keycloak sub 关联业务用户。
- 实现首次登录用户映射。
- 实现用户禁用。
- 实现用户不存在时拒绝访问或受控创建。

验收：

两个应用可以正确识别同一个 Keycloak 用户。

### 第四阶段：统一用户中心

目标：

- 建立 sys_user。
- 建立 sys_tenant。
- 建立 sys_org。
- 建立 sys_user_tenant。
- 建立 sys_user_org。
- 实现租户切换。
- 实现组织选择。

验收：

一个用户可以属于多个租户和多个组织。

### 第五阶段：业务权限

目标：

- App A 独立管理角色。
- App B 独立管理角色。
- 实现用户与角色关联。
- 实现租户维度的角色。
- 实现菜单、按钮、数据权限。
- 实现租户数据隔离。

验收：

同一个用户在不同租户、不同应用拥有不同权限。

### 第六阶段：统一用户生命周期

目标：

- 创建用户。
- 修改用户。
- 禁用用户。
- 删除或注销用户。
- 密码重置。
- 用户离职。
- 用户关联租户变更。
- 用户权限变更。
- SSO 会话失效。
- 审计日志。

验收：

用户从创建到注销，整个生命周期可以统一管理。

---

# 十二、必须提前明确的几个设计原则

1. Keycloak 的 `sub` 是关联用户的稳定身份标识，不使用用户名关联。
2. 不要在 Spring Boot 业务数据库中保存 Keycloak 密码。
3. 不要把所有租户、组织、角色、菜单和数据权限塞进 Token。
4. 用户与租户应该支持多对多关系。
5. 用户在不同租户可以拥有不同角色。
6. 不同应用可以独立管理业务权限。
7. 所有业务数据都必须有可靠的租户隔离机制。
8. 用户禁用需要考虑 Keycloak 会话和各应用本地 Session。
9. 前端传入的租户 ID 必须经过后端授权校验。
10. 不要过早建设统一权限中心，先让统一身份和用户中心稳定运行。

---

# 十三、最终结论

对于初学者，建议按照这个顺序理解：

```text
第一步：先理解用户登录
       |
第二步：理解 Keycloak
       |
第三步：理解 SSO
       |
第四步：理解 Client 和 Realm
       |
第五步：理解业务用户映射
       |
第六步：理解租户和组织
       |
第七步：理解角色和权限
       |
第八步：理解统一用户中心
       |
第九步：理解统一权限中心
```

最终推荐：

**Keycloak 负责统一身份认证，统一用户中心负责用户、租户、组织及其关系，各 Spring Boot 应用负责自己的业务角色和权限。**

先实现一个 Realm、两个 Client、两个 Spring Boot 应用。

然后逐步扩展用户中心和多租户能力。

这条路线既能满足简单的单点登录，也能为将来发展成大型企业级身份认证平台留下空间。

## 十四、补充几个容易混淆的技术问题

在真正开始编码之前，还有 4 个地方值得特别注意。

### 1. 一个租户是否对应一个 Realm？

不一定。

**通常一个 Realm 可以管理很多租户。**

Realm 更接近身份认证的隔离边界，业务租户是业务概念，两者不要混淆。

### 2. 一个应用是否对应一个 Client？

通常是。

| 架构 | Client 数量 |
|---|---:|
| 两个独立 Spring Boot Web 应用 | 2 |
| 五个独立 Spring Boot Web 应用 | 5 |
| 一个应用的开发、测试、生产环境 | 建议分别配置 |
| 一个 SPA + 一个独立 API | 根据前后端认证架构配置 |

特别是 SPA + API 架构，前端通常使用 Public Client 和 PKCE，后端 API 主要作为 Resource Server 验证 Token，不一定需要再配置一个交互式登录 Client。

### 3. 是否需要把租户、组织、角色放进 Token？

不建议全部放进去。

Token 主要用于传递可信的身份和授权信息。大量动态业务信息应该由后端查询。

例如，一个用户有 20 个租户、100 个组织、几十个角色，如果全部放进 Token，会造成 Token 过大，而且权限变更后还可能存在旧 Token 信息。

### 4. Spring Security 和 Keycloak 是什么关系？

- Keycloak：认证服务端。
- Spring Security OAuth2 Client：让 Spring Boot 应用接入 Keycloak 登录。
- Spring Security OAuth2 Resource Server：保护 API、验证 Access Token。

官方技术文档：

- [Keycloak OIDC 接入文档](https://www.keycloak.org/securing-apps/oidc-layers?utm_source=chatgpt.com)
- [Spring Security OAuth2 官方文档](https://docs.spring.io/spring-security/reference/servlet/oauth2/?utm_source=chatgpt.com)
- [Keycloak Organizations 官方文档](https://www.keycloak.org/docs/latest/server_admin/?utm_source=chatgpt.com)

**我建议下一步先做一个完整的教学 Demo：一个 Keycloak、两个 Spring Boot 应用，从最基础的登录开始，逐步演示 SSO、用户映射、租户切换、组织、角色和权限。** 这样比直接搭建一个复杂的统一认证平台更容易理解，也方便后续把方案应用到实际项目中。

## 持久层及浏览器验收

每章独立执行 mvn clean test 和 mvn clean package。MapperTest 逐个解析 XML 并检查方法绑定。CH05 的目录查询使用单独的只读连接。CH06 由 LifecycleService 负责事务。CH08 业务库和权限库分别沿用原 Flyway 历史。

在仓库根目录执行 pnpm install --frozen-lockfile 和 pnpm exec playwright install chromium。启动目标章节后运行 pnpm test 8，数字可换为 1 至 18。第 09～18 章的该命令仅验证治理入口和跨应用会话，完整业务验收使用前述隔离脚本。检查基于未调整过权限的教学账户和初始样例数据，登录会建立会话，首次登录可能按原逻辑映射本地账户。

仅在隔离的样例库中追加 --write-fixtures。CH01、02 新增并审核示例单据。CH08 验证错误导入整批回滚、新建、审批和配置版本冲突，会推进配置版本并写审计。请勿对需要保留原状态的库执行写入测试。

## 前端开发与会话回归

保留服务端模板和原有 Maven 启动方式。修改 `frontend/` 中的 TypeScript 后在仓库根目录执行以下命令。构建生成的浏览器脚本随项目提交，映射见 [targets.json](frontend/targets.json)。

```sh
pnpm install --frozen-lockfile
pnpm run lint
pnpm run format:check
pnpm run build
pnpm run typecheck
pnpm run test:session
```

所有入口启用 TypeScript 严格模式，类型检查同时比对已提交的脚本。CH08 的成员与岗位管理代码位于 [members.ts](frontend/members.ts)，与 [admin.ts](frontend/admin.ts) 一起编译到权限中心的 admin.js。会话测试用 Playwright 拦截网络请求，需本机有 Chromium（可用 `pnpm exec playwright install chromium` 安装）。启动目标章节后运行 `pnpm test 6` 或 `pnpm test 8` 验证该章真实登录流程。按钮可见性仅用于交互提示，最终授权由服务端执行。


## 工程验收入口

十八章独立运行。业务错误通过 RequestErrors 或 CH08 的 Errors 映射为 HTTP 响应，保留各章页面和 JSON 契约。在仓库根目录运行 `pwsh -File scripts/check-project.ps1`。使用 PowerShell 7，先按项目说明安装前端依赖。脚本按目录执行静态检查、离线测试和适用的构建，任一命令失败即停止。不会自动启动或停止实验服务。

### 权限中心与错误响应回归

在根目录运行 `mvn clean test`。各章检查 Mapper XML 和错误响应，CH06、CH08 还用本机临时 HTTP 服务验证权限中心返回 401、403、空响应和无效决策时的行为。CH08 拒绝应用或租户不匹配的决策，工作台在登录失效后停止发起后续请求，刷新页面可重新登录。

在隔离的实验环境运行 `pnpm test 8 --write-fixtures` 可验证新增单据、重复审批和权限配置版本冲突。执行前先启动 CH08。该选项会写入数据，仅用于临时实验库。CH01、CH02 也支持写入演示记录，其他章节按脚本执行各自的场景。
