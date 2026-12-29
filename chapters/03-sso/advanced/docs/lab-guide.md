# Keycloak SSO / SLO Lab · Spring Boot 4 单点登录与单点登出

[GitHub 登录](GitHub登录配置.md) · [管理 API](管理接口配置.md) · [用户注册](用户注册指南.md)

> 🤖 **AI 生成项目** - 本项目由 Kiro AI 助手协助开发，旨在提供完整的 Keycloak SSO/SLO 学习示例

基于 Spring Boot 4 和 Keycloak 的单点登录（SSO）和单点登出（SLO）完整演示项目，包含两个独立的 Spring Boot 应用。

## 项目特性

✅ **单点登录（SSO）** - 一次登录，多应用访问
✅ **单点登出（SLO）** - 一处登出，全局退出
✅ **Backchannel Logout** - 服务器端登出通知
✅ **会话管理** - 自动会话注册和失效处理
✅ **调试信息** - 详细的认证状态显示
✅ **响应式 UI** - 现代化的用户界面
✅ **AI 辅助开发** - 完整的代码注释和文档

## 关于本项目

### 🎯 学习目标

本项目专为学习 Keycloak 单点登录而设计，提供：
- 完整的 SSO/SLO 实现示例
- 详细的代码注释和调试信息
- 一步步的配置指南
- 常见问题的解决方案

### 🤖 AI 辅助开发

本项目由 **Kiro AI** 助手协助开发，具有以下特点：
- **完整性**: 从需求分析到代码实现的全流程覆盖
- **教学性**: 每个关键步骤都有详细说明
- **实用性**: 可直接运行的完整示例
- **可扩展性**: 易于理解和修改的代码结构

### 📚 适合人群

- Spring Boot 开发者
- 需要集成 Keycloak 的项目团队
- 学习 OAuth 2.0 / OpenID Connect 的开发者
- 希望了解单点登录实现原理的技术人员

## 技术栈

- **Spring Boot**: 4.2.0
- **Java**: 21
- **Spring Security**: OAuth 2.0 / OpenID Connect
- **Thymeleaf**: 模板引擎
- **Keycloak**: 26.8.4 (身份认证服务器)
- **Maven**: 项目管理工具

文中的命令从进阶实验目录（`chapters/03-sso/advanced`）执行。项目布局见[进阶实验首页](../README.md)。

## Docker 本地域名环境

App A 和 App B 的导航始终按 A、B 排列，白底项表示当前应用。导航地址由部署配置提供。默认入口为 [App A](http://appa.tbk.com/) 和 [App B](http://appb.tbk.com/)。

1. 在管理员 PowerShell 中运行 `./scripts/set-local-hosts.ps1`，将两个域名解析到 `127.0.0.1`。也可按 [hosts 示例](../infrastructure/hosts/hosts.txt) 手动添加。
2. 在进阶实验目录（`chapters/03-sso/advanced`）用 JDK 21 和 Maven 打包。首次启动时生成本地凭据，之后复用同一文件。默认目录为 `%TEMP%\iam-ch03-advanced`。系统临时文件清理可能移除其中的文件；长期使用的凭据请另行保存。

```powershell
# 可在当前 PowerShell 设置 $env:SSO_SLO_RUNTIME_DIR，选择仓库外的运行目录。
$runtimeDir = if ($env:SSO_SLO_RUNTIME_DIR) { $env:SSO_SLO_RUNTIME_DIR } else {
    Join-Path ([IO.Path]::GetTempPath()) 'iam-ch03-advanced'
}
New-Item -ItemType Directory -Force -Path $runtimeDir | Out-Null
$envFile = Join-Path $runtimeDir 'domains.env'
if (!(Test-Path -LiteralPath $envFile)) {
    'APP_A_CLIENT_SECRET','APP_B_CLIENT_SECRET','KEYCLOAK_ADMIN_PASSWORD','POSTGRES_PASSWORD' |
        ForEach-Object { "$_=$([guid]::NewGuid().ToString('N'))" } |
        Set-Content -LiteralPath $envFile -Encoding ascii
}
mvn -B package -DskipTests
if ($LASTEXITCODE) { throw 'Maven build failed' }
docker compose --env-file "$envFile" -f infrastructure/local/compose.yml up -d
docker compose --env-file "$envFile" -f infrastructure/local/compose.yml ps -a
```

本地环境需要空闲端口 80、11000、21000、18081 和 15433。若原独立仓库或其他实验已占用这些端口，在本进阶实验首次启动前，把以下配置追加到本实验自己的 `domains.env`。此例中无须修改 hosts，登录入口为 [A](http://127.0.0.1:31931/) 和 [B](http://127.0.0.1:31932/)，Keycloak 为 [31930](http://127.0.0.1:31930/admin/)。Compose 默认项目名为 `iam-ch03-advanced`，子网可用 `IAM_CH03_ADVANCED_SUBNET` 覆盖。

```dotenv
SSO_KC_PORT=31930
SSO_APP_A_PORT=31931
SSO_APP_B_PORT=31932
SSO_DOMAINS_PORT=31933
SSO_DB_PORT=31934
APP_A_PUBLIC_URL=http://127.0.0.1:31931
APP_B_PUBLIC_URL=http://127.0.0.1:31932
```

[Nginx 配置](../infrastructure/nginx/docker-domains.conf) 将两个域名分别转发到 bridge 的 11000 和 21000 端口，保留原始 Host。[Keycloak 控制台](http://127.0.0.1:18081/admin/) 使用账号 `regadmin` 和本地环境文件中的管理员密码。

个人主页的“应用信息”显示当前请求的域名和端口。例如，通过 `http://appa.tbk.com/` 访问时显示 `appa.tbk.com` 和 `80`，通过 `http://127.0.0.1:11000/` 访问时显示 `127.0.0.1` 和 `11000`。Nginx 向应用转发浏览器的 Host，包括显式端口。

首次启动导入 [fairy.vip Realm](../infrastructure/local/realm.json)，随后 profile 服务配置注册属性并以 0 退出。登录回调路径为 `/login/oauth2/code/keycloak`，退出回调路径为 `/logout-success`。两个客户端各自允许本应用的域名和直接访问地址。后端登出通知使用 Docker 网络内的 `bridge:11000` 和 `bridge:21000`。已有 Realm 请在客户端设置中同步相应 URI，并核对凭据。

使用 IP 入口时，可在外置运行目录的 `domains.env` 中设置 `APP_A_PUBLIC_URL=http://127.0.0.1:11000` 和 `APP_B_PUBLIC_URL=http://127.0.0.1:21000` 后重新执行 Compose。使用本机 Java 进程时，在各进程内设置 `OTHER_APP_URL` 为对方的浏览器访问地址，例如 App A 使用 `http://localhost:20000`。地址末尾省略斜杠。

## 本机直接运行

[客户端配置](../infrastructure/keycloak/clients/) · [数据库脚本](../infrastructure/postgres/) · [Nginx 配置](../infrastructure/nginx/nginx.conf) · [hosts 示例](../infrastructure/hosts/hosts.txt)

### 前置要求

1. **JDK 21**
2. **Maven 3.6+**
3. **Keycloak 26.8.4** (运行在 http://localhost:8080)
4. 管理员权限（用于修改 hosts 文件）

### 1. 配置 Hosts 文件

**Windows:**
```bash
# 以管理员身份编辑 C:\Windows\System32\drivers\etc\hosts
# 添加以下内容:
127.0.0.1 appa.tbk.com
127.0.0.1 appb.tbk.com
```

**Linux/Mac:**
```bash
sudo nano /etc/hosts
# 添加以下内容:
127.0.0.1 appa.tbk.com
127.0.0.1 appb.tbk.com
```

### 2. 配置 Keycloak

详细配置步骤请参考 [Keycloak 配置指南](#keycloak-配置)

### 3. 启动应用

启动前分别设置 APP_A_CLIENT_SECRET 和 APP_B_CLIENT_SECRET，值取自各自客户端的凭据页。默认 KEYCLOAK_URL 为 http://localhost:8080。使用已有外部数据库时显式指定 APP_A_DB_URL、APP_A_DB_USER、APP_A_DB_PASSWORD 和 B 的同名变量。默认使用本机 PostgreSQL 5432 的 db1、db2 和 postgres 用户。新库分别执行 infrastructure/postgres 下对应脚本，已有库先核对结构。只有注册及管理接口需要 KEYCLOAK_ADMIN_USERNAME、KEYCLOAK_ADMIN_PASSWORD。

系统（点击访问） | 端口 | 入口 | 账户 | 初始密码 | 可访问页面与用途
--- | --- | --- | --- | --- | ---
[应用 A](http://localhost:10000/) | 10000 | [个人页](http://localhost:10000/home) | fairy.vip 用户 | 创建时自定 | 登录、查看会话、发起退出
[应用 B](http://localhost:20000/) | 20000 | [个人页](http://localhost:20000/home) | 同一用户 | 同上 | 验证免登录与单点退出
[Keycloak](http://localhost:8080/) | 8080 | [控制台](http://localhost:8080/admin/) | 管理员 | 部署时设定 | 管理客户端与用户


**方式一：使用批处理脚本（Windows）**
```bash
# 启动 App A
scripts\start-app-a.bat

# 启动 App B
scripts\start-app-b.bat

# 或同时启动两个应用
scripts\start-all.bat
```

停止本机 Maven 启动的应用时，运行 `scripts\stop-all.bat` 或对应的单应用停止脚本。脚本使用 JDK 自带的 `jps` 核对监听端口和 Java 主类。端口由其他程序占用时会保留该进程并报告原因。

**方式二：手动启动**
```bash
# 启动 App A
cd backend/app-a
mvn spring-boot:run

# 启动 App B（新终端）
cd backend/app-b
mvn spring-boot:run
```

### 4. 访问应用

- **App A**: http://appa.tbk.com/ 或 http://localhost:10000/
- **App B**: http://appb.tbk.com/ 或 http://localhost:20000/

## Keycloak 配置

### 创建 Realm

1. 访问 Keycloak Admin Console: http://localhost:8080/admin
2. 创建或选择 Realm: `fairy.vip`

### 创建客户端 App A

1. 进入 `Clients` → `Create client`

2. **基本设置**:
   - Client ID: `app-a`
   - Client type: `OpenID Connect`

3. **Capability config**:
   - Client authentication: `ON`
   - Authorization: `OFF`

4. **Login settings**:
   - Valid redirect URIs:
     ```
     http://appa.tbk.com/login/oauth2/code/keycloak
     http://localhost:10000/login/oauth2/code/keycloak
     ```
   - Valid post logout redirect URIs:
     ```
     http://appa.tbk.com/logout-success
     http://localhost:10000/logout-success
     ```
   - Web origins:
     ```
     http://appa.tbk.com
     http://localhost:10000
     ```

5. **Advanced → Logout settings**:
   - Backchannel logout URL: `http://appa.tbk.com/logout/connect/back-channel/keycloak`
   - Backchannel logout session required: `ON`
   - Backchannel logout revoke offline sessions: `ON`

6. **获取凭证**:
   - 进入 `Credentials` 标签
   - 复制 `Client secret`
   - 设置环境变量 `APP_A_CLIENT_SECRET`

### 创建客户端 App B

重复上述步骤，创建 `app-b` 客户端：
- Client ID: `app-b`
- Backchannel logout URL: `http://appb.tbk.com/logout/connect/back-channel/keycloak`
- 其他配置类似，只需将 URL 中的 `appa` 改为 `appb`，端口改为 `20000`

## 核心功能实现

### 1. 单点登录（SSO）

**工作原理**:
- 两个应用共享同一个 Keycloak Realm (`fairy.vip`)
- 使用相同的 `issuer-uri`
- Keycloak 通过全局会话管理认证状态
- 用户在一个应用登录后，访问其他应用时自动完成认证

**关键配置** (`application.yml`):
```yaml
spring:
  security:
    oauth2:
      client:
        provider:
          keycloak:
            issuer-uri: http://localhost:8080/realms/fairy.vip
```

### 2. 单点登出

两个应用各用独立的会话 Cookie。登录成功后 OAuth2LoginSuccessHandler 将 subject 和 sid 一同注册到 SessionRegistry。两个客户端均需开启 Backchannel logout session required。Keycloak 在容器中运行时，回调地址中的 localhost 要改为容器可达的应用主机地址。

LogoutTokenJwtDecoder 验证签名、签发方、受众、时间与事件，拒绝携带 nonce 或缺少 sid 的通知。LogoutService 只标记匹配的会话过期，重复通知仍返回 200。另一个应用下一次请求时清理会话。同一用户其他独立登录保持有效。

## 使用指南

### 测试单点登录

1. **访问 App A**: http://appa.tbk.com/
2. 点击"通过 Keycloak 登录"
3. 输入 Keycloak 凭证并登录
4. 登录成功后，查看用户信息和调试信息
5. **访问 App B**: http://appb.tbk.com/
6. 应该直接进入 App B，无需重新登录 ✅

### 测试单点登出

1. 确保已在两个应用中登录
2. 在 **App A** 点击"退出登录"
3. 查看 **App B** 的 /api/session/status，确认会话已失效
4. 刷新 **App B** 页面
5. 应该自动跳转到首页，显示未登录状态 ✅

### 自动回归

- JDK 21 下执行 mvn clean test 和 mvn clean package。注册表单和退出单测无需访问外部服务。
- 运行 `bash scripts/test-registration-matrix.sh`，在独立 Compose 项目中完整验收 Keycloak 26.8.4。每次新建 PostgreSQL 卷、测试 Realm 和证据目录。Maven 3.10.2 / Temurin 21 构建两个应用并执行并发注册、补偿、重启恢复和双向 SSO/SLO 检查。退出码及原始日志保存在外置运行目录的 `registration-matrix-evidence/<运行标识>/`。详见[用户注册指南](用户注册指南.md)。
- 浏览器验收默认访问 localhost 的 10000 和 20000 端口。验证 Docker 域名或其他入口时，设置 `SSO_TEST_APP_A_URL` 和 `SSO_TEST_APP_B_URL` 为两个浏览器入口；脚本会对照地址栏核对登录后显示的域名和端口。
- 启动两个应用后设置 SSO_TEST_USERNAME 和 SSO_TEST_PASSWORD，使用无强制更新操作的专用测试用户。执行 pnpm install --frozen-lockfile、pnpm exec playwright install chromium、pnpm test，检查两个方向的免登录、退出、另一应用首次请求重定向和刷新。真实 GitHub 登录单独验证。
- /api/session/status 显示是否登录，会话标识已隐藏。排查时避免记录 Cookie、请求正文或令牌。

## 故障排查

### 问题 1: 单点登录不工作

**症状**: 在 App A 登录后，访问 App B 仍需要登录

**解决方案**:
1. 确认两个应用使用相同的 `issuer-uri`
2. 确认两个应用使用相同的 Keycloak Realm
3. 清除浏览器 Cookie 并重试
4. 检查 Keycloak 中的 redirect URIs 配置

### 问题 2: 单点登出不工作

**症状**: 在 App A 退出后，App B 仍然保持登录状态

**检查清单**:
- [ ] 两个应用使用不同的 `client-id` (app-a 和 app-b)
- [ ] Keycloak 中为每个客户端配置了 Backchannel logout URL
- [ ] Backchannel logout URL 可以从 Keycloak 服务器访问
- [ ] 应用是否收到 Backchannel logout 请求
- [ ] SessionRegistry 中是否有注册的会话

**调试步骤**:
1. 检查 App B 回调响应码，确认是否收到 Backchannel logout 请求
2. 如果没有收到，检查 Keycloak 的 Backchannel logout URL 配置
3. 如果收到但会话未失效，检查 SessionRegistry 中的会话注册

### 问题 3: Logout Token 解码失败

**错误信息**: `JOSE header typ (type) logout+jwt not allowed`

**解决方案**:
- 确认使用了自定义的 `LogoutTokenJwtDecoder`
- 确认 JwtDecoder 配置为接受 `logout+jwt` 类型

### 问题 4: 会话过期显示错误页面

**症状**: 显示 "This session has been expired" 错误

**解决方案**:
- 在 SecurityConfig 中添加 `.expiredUrl("/")`
- 会话过期后会自动跳转到首页

### 问题 5: 无法访问域名

**解决方案**:
1. 检查 hosts 文件是否正确配置
2. 使用 `ping appa.tbk.com` 验证域名解析
3. 确认应用正在运行

## 架构说明

### 单点登录流程

```
用户访问 App A
    ↓
App A 检测到未认证
    ↓
重定向到 Keycloak 登录页面
    ↓
用户输入凭证
    ↓
Keycloak 验证成功，创建全局会话
    ↓
返回授权码到 App A
    ↓
App A 用授权码换取 Token
    ↓
OAuth2LoginSuccessHandler 注册会话到 SessionRegistry
    ↓
用户访问 App B
    ↓
App B 重定向到 Keycloak
    ↓
Keycloak 检测到已有会话，直接授权
    ↓
App B 获取 Token，用户自动登录 ✅
```

### 单点登出流程

```
用户在 App A 点击退出
    ↓
App A 调用 Keycloak logout endpoint
    ↓
Keycloak 清除全局会话
    ↓
Keycloak 查找该用户的所有活动客户端
    ↓
向 App A 发送 Backchannel logout 请求
    ↓
App A 的 BackchannelLogoutController 处理请求
    ↓
解码 logout token，获取用户 ID
    ↓
从 SessionRegistry 查找匹配 sid 的会话
    ↓
使会话失效
    ↓
向 App B 发送 Backchannel logout 请求
    ↓
App B 的 BackchannelLogoutController 处理请求
    ↓
App B 使会话失效
    ↓
用户访问任何应用都需要重新登录 ✅
```

### 为什么需要独立的客户端？

1. **独立的 Backchannel logout URL**: 每个客户端可以配置自己的回调 URL
2. **会话追踪**: Keycloak 可以追踪每个客户端的会话状态
3. **精确通知**: 登出时 Keycloak 知道要通知哪些应用
4. **更好的隔离**: 每个应用有独立的配置和权限管理

如果使用同一个 client-id，Keycloak 的 Backchannel logout URL 只能配置一个，无法同时通知多个应用。

## 项目文件说明

### 核心 Java 文件

| 文件 | 说明 |
|------|------|
| `SecurityConfig.java` | Spring Security 配置，定义认证规则、会话管理 |
| `OAuth2LoginSuccessHandler.java` | 登录成功处理器，注册会话到 SessionRegistry |
| `LogoutTokenJwtDecoder.java` | 自定义 JWT 解码器，支持 logout+jwt 类型 |
| `BackchannelLogoutController.java` | 处理 Keycloak 的 Backchannel logout 请求 |
| `HomeController.java` | 主页控制器，显示用户信息和调试信息 |

### 配置文件

| 文件 | 说明 |
|------|------|
| `application.yml` | Spring Boot 应用配置，包含 OAuth2 和 Keycloak 配置 |
| `pom.xml` | Maven 项目配置，定义依赖和构建配置 |

### 批处理脚本

| 文件 | 说明 |
|------|------|
| `scripts/start-app-a.bat` | 启动 App A |
| `scripts/start-app-b.bat` | 启动 App B |
| `scripts/start-all.bat` | 同时启动两个应用 |
| `scripts/stop-app-a.bat` | 停止 App A |
| `scripts/stop-app-b.bat` | 停止 App B |
| `scripts/stop-all.bat` | 停止所有应用 |
| `scripts/restart-all.bat` | 重启所有应用 |

## 安全建议

### 开发环境

当前配置适用于开发环境，使用 HTTP 和简单的配置。

### 生产环境

在生产环境中，建议：

1. **使用 HTTPS**:
   ```yaml
   server:
     ssl:
       enabled: true
       key-store: classpath:keystore.p12
       key-store-password: <password>
   ```

2. **启用 Cookie 安全**:
   ```yaml
   server:
     servlet:
       session:
         cookie:
           secure: true
           http-only: true
           same-site: strict
   ```

3. **使用强密钥**: 定期更换 client-secret

4. **配置会话超时**:
   ```yaml
   spring:
     session:
       timeout: 15m  # 根据需求调整
   ```

5. **启用 CSRF 保护**: 已默认启用

6. **配置 CORS**: 限制允许的来源

7. **日志脱敏**: 避免在日志中输出敏感信息

## 扩展功能

### 添加更多应用

1. 复制 `backend/app-a` 或 `backend/app-b` 目录
2. 修改 `application.yml` 中的端口和 client-id
3. 在 Keycloak 中创建新的客户端
4. 配置 Backchannel logout URL
5. 更新 hosts 文件添加新域名

### 数据库

注册和关联查询使用 MyBatis-Plus 3.5.19，详见[用户注册指南](用户注册指南.md)。

### 添加 API 接口

创建 REST Controller：
```java
@RestController
@RequestMapping("/api")
public class ApiController {

    @GetMapping("/user")
    public Map<String, Object> getUserInfo(@AuthenticationPrincipal OidcUser user) {
        // 返回用户信息
    }
}
```

### 集成前端框架

可以将 Thymeleaf 替换为：
- React
- Vue.js
- Angular

使用前后端分离架构，后端提供 REST API。

## 常见问题 FAQ

### Q: 可以使用同一个 client-id 吗？

A: 不推荐。使用同一个 client-id 时，Keycloak 的 Backchannel logout URL 只能配置一个，无法实现真正的单点登出。

### Q: Backchannel logout 和 Frontchannel logout 有什么区别？

A:
- **Backchannel logout**: Keycloak 服务器直接向应用服务器发送 HTTP POST 请求，更可靠
- **Frontchannel logout**: 通过浏览器重定向通知应用，依赖浏览器和网络状态

推荐使用 Backchannel logout。

### Q: 如果应用在内网，Keycloak 无法访问怎么办？

A: 可以考虑：
1. 配置反向代理，让 Keycloak 可以访问应用
2. 使用较短的会话超时时间
3. 使用 Frontchannel logout（不太可靠）

### Q: 如何调试 Backchannel logout？

A:
1. 查看应用控制台日志
2. 检查 Keycloak Admin Console 中的 Sessions
3. 使用 curl 手动测试 Backchannel logout URL:
   ```bash
   curl -X POST http://appa.tbk.com/logout/connect/back-channel/keycloak
   ```

### Q: 会话过期时间如何配置？

A: 在 `application.yml` 中配置：
```yaml
spring:
  session:
    timeout: 30m  # 30 分钟
```

同时在 Keycloak 中也可以配置会话超时时间。

## 技术细节

### SessionRegistry 的作用

`SessionRegistry` 是 Spring Security 提供的会话管理接口，用于：
1. 追踪所有活动会话
2. 根据用户 principal 查找会话
3. 使会话失效

在本项目中，我们使用用户的 Keycloak ID (subject) 作为 principal，这样可以：
- 在 Backchannel logout 时匹配 sid 和可选的用户 ID
- 支持同一用户在多个设备上登录

### Logout Token 的结构

Keycloak 发送的 logout token 是一个 JWT，包含：
```json
{
  "typ": "logout+jwt",  // 类型
  "alg": "RS256"        // 签名算法
}
{
  "sub": "user-id",     // 用户 ID
  "sid": "session-id",  // 会话 ID
  "iss": "http://localhost:8080/realms/fairy.vip",
  "aud": "app-a",
  "iat": 1738425600,
  "exp": 1738425660
}
```

### 为什么需要自定义 JwtDecoder？

Spring Security 的默认 `NimbusJwtDecoder` 只接受 `typ: JWT` 的 token，而 Keycloak 的 logout token 使用 `typ: logout+jwt`。

我们的 `LogoutTokenJwtDecoder` 通过配置 `JWSTypeVerifier` 来接受两种类型：
```java
processor.setJWSTypeVerifier(new DefaultJOSEObjectTypeVerifier<>(
    new JOSEObjectType("JWT"),
    new JOSEObjectType("logout+jwt")
));
```

### CSRF 保护

项目中启用了 CSRF 保护，但对 Backchannel logout URL 进行了例外处理：
```java
.csrf(csrf -> csrf
    .csrfTokenRepository(new HttpSessionCsrfTokenRepository())
    .ignoringRequestMatchers("/logout/connect/back-channel/keycloak")
)
```

这是因为 Keycloak 发送的 Backchannel logout 请求不包含 CSRF token。

## 性能优化

### 1. 会话管理

当前配置允许无限会话 (`maximumSessions(-1)`)，在生产环境中可以限制：
```java
.sessionManagement(session -> session
    .maximumSessions(1)  // 每个用户只允许一个会话
    .maxSessionsPreventsLogin(false)  // 新登录踢掉旧会话
)
```

### 2. Token 缓存

可以配置 JwtDecoder 缓存 JWK Set：
```java
NimbusJwtDecoder.withJwkSetUri(jwkSetUri)
    .cache(new ConcurrentMapCache("jwks"))
    .build();
```

### 3. 日志级别

生产环境中将日志级别改为 INFO：
```yaml
logging:
  level:
    org.springframework.security: INFO
```

## 监控和运维

### 健康检查

Spring Boot Actuator 提供健康检查端点：
```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-actuator</artifactId>
</dependency>
```

访问: http://localhost:10000/actuator/health

### 查看活动会话

可以添加管理端点查看 SessionRegistry：
```java
@GetMapping("/admin/sessions")
public List<String> getActiveSessions() {
    return sessionRegistry.getAllPrincipals().stream()
        .map(Object::toString)
        .collect(Collectors.toList());
}
```

### 日志收集

建议使用 ELK Stack 或类似工具收集和分析日志。

## 许可证

MIT License

## 致谢

### 🤖 Kiro AI 助手

感谢 Kiro AI 在项目开发过程中提供的全方位支持：
- 架构设计和技术选型建议
- 完整的代码实现和优化
- 详细的文档编写和维护
- 问题诊断和解决方案

### 🎓 学习价值

本项目展示了 AI 辅助开发的优势：
- **快速原型**: 从概念到可运行代码的快速实现
- **最佳实践**: 遵循 Spring Security 和 Keycloak 的最佳实践
- **完整文档**: 详细的使用说明和故障排查指南
- **教学导向**: 适合学习和理解 SSO/SLO 实现原理

## 贡献

欢迎提交 Issue 和 Pull Request！

如果你觉得这个项目对学习 Keycloak 有帮助，请给个 ⭐️ Star！

## 更新日志

### v1.0.0 (2026-02-02)
- ✅ 实现单点登录（SSO）
- ✅ 实现单点登出（SLO）
- ✅ 支持 Backchannel logout
- ✅ 添加会话管理和注册
- ✅ 添加调试信息显示
- ✅ 支持 logout+jwt token 解码
- ✅ 会话过期自动跳转

## 联系方式

如有问题，请通过以下方式联系:
- 提交 GitHub Issue
- 发送邮件至项目维护者

### 💡 学习建议

1. **先理解概念**: 阅读文档中的架构说明和工作原理
2. **动手实践**: 按照快速开始指南搭建环境
3. **查看日志**: 运行时观察控制台输出，理解认证流程
4. **调试测试**: 使用调试信息面板了解会话状态
5. **扩展功能**: 基于现有代码添加自己的业务逻辑

---

**注意**: 本项目仅用于学习和演示目的，生产环境使用前请进行充分的安全评估和测试。

> 🚀 **快速开始**: 如果你是第一次接触 Keycloak，建议先阅读 [快速开始](#docker-本地域名环境) 部分，然后按步骤操作。整个过程大约需要 30 分钟即可看到效果！

## 前端开发与会话回归

保留服务端模板和原有 Maven 启动方式。修改 `frontend/` 中的 TypeScript 后在进阶实验目录（`chapters/03-sso/advanced`）执行以下命令。构建生成的浏览器脚本随项目提交，映射见 [targets.json](../frontend/targets.json)。

```sh
pnpm install --frozen-lockfile
pnpm run lint
pnpm run format:check
pnpm run build
pnpm run typecheck
pnpm run test:session
```

类型检查同时比对已提交的脚本。会话测试用 Playwright 拦截网络请求，需本机有 Chromium（可用 `pnpm exec playwright install chromium` 安装）。启动实验环境后再用 `pnpm test` 验证真实登录流程。按钮可见性仅用于交互提示，最终授权由服务端执行。


## 工程验收入口

双应用会话回归使用 Playwright 模拟响应。跨应用真实注销另在服务就绪后执行 pnpm test。在进阶实验目录（`chapters/03-sso/advanced`）运行 `pwsh -File scripts/check-project.ps1`。使用 PowerShell 7，先按项目说明安装前端依赖。脚本按目录执行静态检查、离线测试和适用的构建，任一命令失败即停止。不会自动启动或停止实验服务。

### 双应用会话检查

用新浏览器上下文访问任一应用的 `/api/session/status`，匿名响应为 `authenticated=false`，不应创建会话 Cookie。时间字段在没有会话时为 null。接口声明 `Cache-Control: no-store`。个人页在网络恢复时重新检查状态，单次请求最多等待 8 秒。网络故障本身不会触发退出。

在容器中运行 Keycloak、在宿主机上运行两个应用时，后台退出地址必须从 Keycloak 容器可达。Docker Desktop 可在实验客户端上把后台回调主机改为 `host.docker.internal`，端口仍为 10000 和 20000。浏览器登录和退出跳转仍使用 localhost。分别由 A、B 发起退出，核对另一应用不再显示原用户。客户端密钥和测试口令仅通过本地环境提供。

### 双标签与刷新回归

在本实验的 `fairy.vip` Realm 准备一个能登录的普通用户（首次登录的必需操作应先完成）。在进阶目录设置两个应用的实际入口和测试凭据，再运行浏览器回归。以下是上文隔离端口的示例。

```powershell
$env:SSO_TEST_APP_A_URL = 'http://127.0.0.1:31931'
$env:SSO_TEST_APP_B_URL = 'http://127.0.0.1:31932'
$env:SSO_TEST_USERNAME = Read-Host '实验用户名'
$env:SSO_TEST_PASSWORD = Read-Host '实验密码' -MaskInput
try { pnpm test } finally { Remove-Item Env:SSO_TEST_PASSWORD }
```
分别从 A、B 登录，在两个应用内各开第二页并刷新两页，验证 /home 与服务端会话状态。单点注销后再次刷新须离开受保护页面。
