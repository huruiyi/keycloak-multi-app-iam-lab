# 第 03 章 · 单点登录与单点登出

| 实验 | App A | App B | Keycloak |
| --- | --- | --- | --- |
| [基础 · 用户映射与单点登出](basic/README.md) | [18301](http://localhost:18301/) | [18302](http://localhost:18302/) | [18300 · demo](http://localhost:18300/ch03/admin/) |
| [高级 · 双应用会话与后端登出通知](advanced/README.md) | [31931](http://127.0.0.1:31931/) | [31932](http://127.0.0.1:31932/) | [31930 · fairy.vip](http://127.0.0.1:31930/admin/) |

在本目录执行以下 PowerShell 命令。章根的 [compose.yml](compose.yml) 通过 `basic` 和 `advanced` 两个 profile 选择服务。两个实验使用独立的网络、数据库和 Realm。Docker 直接从源码构建应用。

**仅启动基础实验**

```powershell
docker compose --profile basic up --build -d --wait
```

**仅启动高级实验**

```powershell
$envFile = ./advanced/scripts/initialize-compose-env.ps1
docker compose --env-file "$envFile" --profile advanced up --build -d --wait
```

**同时启动两个实验**

```powershell
$envFile = ./advanced/scripts/initialize-compose-env.ps1
docker compose --env-file "$envFile" --profile basic --profile advanced up --build -d --wait
```

生成的 `chapter.env` 默认保存在系统临时目录的 `iam-ch03-advanced` 下，并预选两个 profile。因此同时启动也可简写为 `docker compose --env-file "$envFile" up --build -d --wait`。初始化脚本可重复执行；请保留与已有数据库配套的凭据文件。可通过 `SSO_SLO_RUNTIME_DIR` 指定保存位置。高级实验还使用本机端口 31933（域名代理）和 31934（数据库）。可在该环境文件中覆盖 `SSO_KC_PORT`、`SSO_APP_A_PORT`、`SSO_APP_B_PORT`、`SSO_DOMAINS_PORT` 和 `SSO_DB_PORT`。

**停止和验收**

- 各模式将启动命令中的 `up --build -d --wait` 换成 `down` 即可停止，数据库卷保留。已运行另一组服务时，`up` 会追加选中的实验。
- 基础实验从仓库根目录执行 `node scripts/browser.mjs 3`，验证 A、B 两个方向的登录、身份映射和登出。
- 高级实验在 `advanced/` 下按[浏览器验收步骤](advanced/docs/lab-guide.md#双标签与刷新回归)设置普通测试账号和两个应用地址，再执行 `pnpm test`。
