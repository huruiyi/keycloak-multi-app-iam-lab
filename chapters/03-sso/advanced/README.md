# 第 03 章进阶 · 双应用 SSO / SLO

[第 03 章启动入口](../README.md) · [基础实验](../basic/README.md)

App A 和 App B 是两个独立的 Spring Boot 应用，共用 Keycloak 的 `fairy.vip` Realm。登录其中一个应用后可直接进入另一个应用；从任一应用退出，可验证另一个应用的会话是否被注销。

| 应用 | 本机 Java 入口 | Docker 域名入口 |
| --- | --- | --- |
| App A | [localhost:10000](http://localhost:10000/) | [appa.tbk.com](http://appa.tbk.com/) |
| App B | [localhost:20000](http://localhost:20000/) | [appb.tbk.com](http://appb.tbk.com/) |

## 项目结构

| 目录 | 内容 |
| --- | --- |
| [backend/app-a](backend/app-a/) 和 [backend/app-b](backend/app-b/) | 两个 Maven 模块，各自包含 Java 代码、Thymeleaf 模板、配置和测试 |
| [frontend](frontend/) | 两个应用共用的 TypeScript 和 CSS；[构建映射](frontend/targets.json)指定各模块的静态资源输出路径 |
| [infrastructure](infrastructure/) | 本地 Docker 环境、隔离验收环境、Keycloak、PostgreSQL、Nginx 和 hosts 配置 |
| [scripts](scripts/) | Windows 启停、前端构建、浏览器回归和隔离验收脚本 |
| [docs](docs/) | 实验操作、配置指南与历史验收记录 |

## 启动与验收

通过[章根 Compose](../README.md)启动时，Docker 会构建两个后端，App A/B 的默认端口为 `31931` 和 `31932`。本机 Java 开发可在本目录使用 JDK 21 运行 `mvn package`。按[Docker 启动指南](docs/lab-guide.md#docker-本地域名环境)准备本地凭据和 hosts，或按[本机运行指南](docs/lab-guide.md#本机直接运行)启动两个 Java 进程。

[双应用登录与登出验收](docs/lab-guide.md#使用指南) · [前端构建与会话回归](docs/lab-guide.md#前端开发与会话回归) · [用户注册](docs/用户注册指南.md) · [GitHub 登录](docs/GitHub登录配置.md) · [管理 API](docs/管理接口配置.md)
