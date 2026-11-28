# 知席 · 校园资源服务平台

Vue 3 + TypeScript 前端，Java 21 + Spring Boot 4.1.2 后端，前后端分离。包含 M1 座位预约、M2 整教室审批、M3 物业报修、D 身份/资源/通知/审计四个独立服务。

## 1. 已实现的功能

| 模块 | 功能 |
|---|---|
| M1 | 按时段/教室/插座找座位、整点小时与可配时长限制、院系权限、并发冲突、取消、每日教室编码签到、预约历史与再次预约、提醒、未签到取消及违约、运营统计 |
| M2 | 整室申请、院系与空间两级审批、审批记录、驳回、撤销、超时撤销、真实 HTTP 整室占用、冲突与同步重试、维修影响提示 |
| M3 | 报修、派单、维修开始、超时升级、完工、验收通过/不通过与评分、取消未处理工单、真实 HTTP 下架和恢复、多工单叠加 |
| D | BCrypt 密码、JWT 与实时权限验证、动态角色、用户管理、院系/教室/座位/开放时间、策略参数、持久通知、SMTP 邮件发送与重试、审计 |
| 交付 | Maven Wrapper、Flyway V001/V002、独立迁移账号、Docker Compose/Nginx、测试脚本、CI、发布/应用回滚/备份恢复脚本与解释文档 |

本地开发使用四个独立 H2 文件库，便于没有 Docker 的同学启动；云上 Compose 使用一个 PostgreSQL 实例中的四个独立数据库及账号。开发模式不是对 PostgreSQL 验收的替代。附加 DSH 自然语言 Agent 不在本版基础实现范围。

## 2. 本地快速启动（不需要 Docker）

前置条件：Java 21、Python 3.9+、Node.js 22.18+（22 系列）或满足 Vite 要求的新 LTS、可联网下载依赖。Maven Wrapper 会使用固定 Maven 版本。

在项目根目录执行：

```bash
python3 scripts/dev.py start
```

该命令先构建后端、安装前端依赖，再启动四个后端和 Vite。首次下载依赖可能较慢。打开 **http://127.0.0.1:5173**。

已完成构建、安装后可跳过：

```bash
python3 scripts/dev.py start --no-build
python3 scripts/dev.py status
python3 scripts/dev.py stop
```

开发进程只监听本机；8080/8081/8082/8083/5173 必须空闲，脚本不会杀其他项目。日志在 `.run/logs`，数据在 `.run/db`。重启保留数据，不需要每次重新初始化。Windows 建议通过 WSL 使用本脚本，也可用 `mvnw.cmd` 构建后分别启动四个 JAR，再运行前端。

### 演示账号（仅本地/显式 demo 环境）

初始密码均为 `Campus2026!`，可通过 `DEMO_PASSWORD` 在首次初始化前更改。已有库不会被启动脚本重置密码。

| 账号 | 角色 |
|---|---|
| student | 计算机学院学生、申请人、报修人 |
| student2 | 管理学院学生，用于跨院系和并发验收 |
| approver1 | 院系一级审批人 |
| approver2 | 空间二级审批人 |
| dispatcher | 物业调度员 |
| technician | 维修人员 |
| operator | 只看运营汇总的运营管理员 |
| admin | 系统管理员 |

演示数据包含三间教室、每间 12 个座位。`计算机学院 201` 为院系自管，其他为公共空间。学生可申请和报修，审批/派单/维修需切换对应账号。编码只在管理员“教室签到屏”可见。

## 3. 工程目录与运行端口

```text
libs/shared/              安全、HTTP、错误、Outbox、健康与版本
apps/common-d/           D 公共服务，8080
apps/m1-reservation/     M1 预约，8081
apps/m2-room-approval/   M2 审批，8082
apps/m3-repair/          M3 报修，8083
apps/web/                Vue 源码与浏览器测试，5173
contracts/openapi.yaml  接口契约
infra/                   Docker、Nginx、PostgreSQL 初始化、运维脚本
scripts/                 本地启动、环境密钥生成、真实 HTTP 验收
docs/                    代码解释、对接、部署、需求追踪、验证记录
```

前端通过 Vite 代理按 `/api/m1`、`/api/m2`、`/api/m3` 转发，其余 `/api` 转发 D。云上由 Nginx 完成相同转发。M2/M3 调用 M1 的 `/internal/room-blocks`，不访问 M1 数据库。

## 4. 编译与测试

```bash
./mvnw verify
cd apps/web
npm ci
npm test
npm run build
```

已启动本地全套服务后，在项目根目录执行：

```bash
python3 scripts/smoke.py
```

浏览器测试在 `apps/web` 执行，默认访问本地 Vite：

```bash
npx playwright install chromium
npm run test:e2e
```

Mac 已安装 Chrome 时，可用下列方式免下载测试浏览器：

```bash
PLAYWRIGHT_CHROMIUM_EXECUTABLE='/Applications/Google Chrome.app/Contents/MacOS/Google Chrome' npm run test:e2e
```

smoke 和浏览器测试会创建/取消演示业务记录，权限验收还会创建随后停用的 smoke 用户。**只在专用测试环境运行**。不能对真实用户数据运行这些写入式验收。

## 5. PostgreSQL / Docker 部署入口

先在安装好 Docker Compose 的独立测试主机执行：

```bash
python3 scripts/generate_env.py --output .env.test --demo --stack campus-test
ENV_FILE=.env.test bash infra/scripts/deploy.sh local --build
```

打开 http://127.0.0.1:18080。默认只绑定回环地址；通过 SSH 隧道访问，或由受控 TLS 入口代理。要供外部访问，应配置 `WEB_BIND_ADDRESS`、华为云安全组与 TLS，而不是开放数据库端口。

生产单独生成配置，**不加 `--demo`**。首次管理员密码为生成文件中的随机值，不使用演示密码。先在测试环境完成制品验证，再由 CI 平台人工审批发布。生产使用独立数据库和密钥；脚本要求审批节点传入 `APPROVED_RELEASE`。

完整命令和注意事项见 `docs/运行部署与验收指南.md`。本机没有 Docker，因此不能把提供的 Compose/CI 配置视为已经完成华为云或 PostgreSQL 实机验收。

## 6. 代码解释文档

- [代码结构与阅读指南](campus-resource-platform/docs/代码结构与阅读指南.md)：从启动类、前端路由、Service 逐层阅读。
- [核心业务与跨模块实现详解](campus-resource-platform/docs/核心业务与跨模块实现详解.md)：权限、并发、状态机、时间任务、幂等与恢复。
- [接口与前端对接说明](campus-resource-platform/docs/接口与前端对接说明.md)：URL、请求、角色、错误、页面调用关系。
- [运行部署与验收指南](campus-resource-platform/docs/运行部署与验收指南.md)：本地、华为云、迁移、生产审批、回滚、备份、邮件配置。
- [需求追踪与实现对照](campus-resource-platform/docs/需求追踪与实现对照.md)：任务要求对应源码和验证入口。
- [测试报告](campus-resource-platform/docs/测试报告.md)：已实际执行和尚未执行的验证边界。

需要验证测试有效性时，可在正常构建后运行 `python3 scripts/mutation_check.py`：脚本临时破坏规则、确认测试失败，再恢复源码并验证通过。

## 7. 设计边界

- 当前实现面向课程规模，M1 用数据库单行锁保证跨实例一致性，选择正确性与可解释性优先；高并发生产系统应进一步细化锁和查询。
- 日期按北京时间显示，保存和传输用带时区时间；签到窗口为开始前 15 分钟到开始后 15 分钟。
- 维修取消个人预约不记学生违约；验收不通过不恢复；解除限制只影响自己的来源。
- Outbox 为至少一次投递，接收端按键幂等。邮件在外部确认丢失时仍可能重复，不能承诺跨系统绝对一次。
- 邮件默认关闭，页面会显示真实待发送状态。启用需填写实际 SMTP 参数和有效收件邮箱；本轮没有向外部真实邮箱发送邮件。
- 资源配置变更先检查未结束使用情况；极端并发的跨服务主数据变更需维护窗口或进一步增加资源配置协调协议。
- 数据迁移和示例脚本不能替代真实课程组会、成员评审、连续提交和个人论文，不补造过去记录。
