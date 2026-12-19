# DietTracker · 项目档案

> 本档案按项目汇总关键决策、版本记录、当前状态与对话索引。每次重要沟通后在「决策记录」追加，新对话先看「当前状态与下一步」。
> 最后更新：2026-12-19

## 一、项目概况

DietTracker 是一套个人饮食与身体数据追踪系统：口述、文字或照片录入食谱，自动估算热量与营养素；记录体重和围度；按身高体重生成每日营养目标。独立于「成长跟踪」项目，共用同一台阿里云服务器，以 `/diet/` 子路径与旧站隔离。

| 项目 | 内容 |
|-|-|
| 线上地址 | http://47.98.63.202/diet/ |
| 本地代码 | `F:\ChatGPT\DietTracker`（backend + frontend + deploy） |
| GitHub 仓库 | https://github.com/qiuziyan/DietTracker （私有仓库） |
| 服务器 | 47.98.63.202（阿里云 ECS，Alibaba Cloud Linux 3，2 核 1.8 GiB） |
| 服务器目录 | `/opt/diet-tracker/backend`、`/opt/diet-tracker/www/diet`、`/opt/diet-tracker/logs`、`/opt/diet-tracker/config.env` |
| 进程与端口 | systemd 服务 `diet-tracker`；Spring Boot 8081（仅监听 127.0.0.1）；Nginx 80 反代 `/diet/api/` 与静态 `/diet/` |
| 当前版本 | v1.0（2026-12-19 定版），本地标签 `v1.0` |

技术栈与要点：

- 前端 Vue 3 + Vite + TypeScript + vue-router + axios，部署在 `/diet/` 子路径（`base: '/diet/'`，history 模式 `/diet/`）。
- 后端 Spring Boot 3.2.12，JDK 17，Maven 打包 `diet-tracker-1.0.0.jar`。
- 数据库 H2 文件模式：`jdbc:h2:file:./data/dietdb;AUTO_SERVER=TRUE`，JPA `ddl-auto: update`。
- AI 识别接 DeepSeek（`deepseek-flash`，`https://api.deepseek.com`，OpenAI 兼容，同时支持文字与图片）；API Key 通过服务器 `/opt/diet-tracker/config.env` 的 `AI_API_KEY` 注入，不进代码仓库。
- 登录为单用户模式：仅可注册一个账号，注册后关闭注册入口；密码 PBKDF2-HMAC-SHA256 加盐哈希；登录签发 30 天令牌（Bearer）；除 `/api/auth/status`、`/api/auth/login`、`/api/auth/register` 外所有 `/api/**` 均校验令牌。
- 每日营养目标中总热量 = 蛋白质×4 + 碳水×4 + 脂肪×9 自动换算，只读；蛋白质、脂肪、碳水、纤维可手动修改，也可按档案自动计算。
- 页面底部两个 Tab：「饮食」「我的数据」。

## 二、版本与部署记录

| 版本 / 批次 | 日期 | 内容 |
|-|-|-|
| 初版上线 | 2026-12-19 | 系统首次部署：饮食记录（文字 / 语音 / 照片）、营养计算、身体记录、营养目标；照片识别接火山方舟 ARK |
| 第 2 版 | 2026-12-19 | 识别模型切换为 DeepSeek（文字 + 图片）；新增「从相册选择」入口；识别结果份量可调并按比例重算；每项支持「问 AI 重算」（`/api/ai/recalc-item`） |
| 第 3 版 | 2026-12-19 | 界面改版：饮食页重做（胶囊日期栏、营养环 + 宏量进度条、餐次必选、记录按餐次分组、新识别结果卡片）；「身体」与「我的」合并为「我的数据」 |
| **v1.0（当前线上）** | 2026-12-19 | 新增登录模块（注册 / 登录 / 修改密码 / 退出），全接口鉴权；定版为 v1.0，建立本档案 |

- 部署脚本：`deploy\deploy.ps1`（全量构建、上传、重启、健康检查），执行 `pwsh -NoProfile -ExecutionPolicy Bypass -File ".\deploy\deploy.ps1"`。
- 本地 git：`main` 分支首个提交「v1.0: DietTracker 首个正式版本」（48 个文件），标签 `v1.0`；远端 `https://github.com/qiuziyan/DietTracker.git`。
- 代码不含密钥：API Key 仅在服务器 `config.env`；`.gitignore` 排除构建产物、本地 H2 数据、日志与 `config.env`。
- Nginx 配置在 `/etc/nginx/conf.d/growth.conf`（追加 `/diet` 相关 location），改动前备份 `/root/growth.conf.bak-20261219`；旧站 `http://47.98.63.202/`（成长跟踪）不受影响。

## 三、决策记录

| 日期 | 决策 |
|-|-|
| 2026-12-19 | 新建独立系统 DietTracker，不复用「成长跟踪」库表；挂载 `/diet/` 子路径，端口 8081 仅本机监听，公网只走 Nginx 80。 |
| 2026-12-19 | 照片识别从火山方舟切换为 DeepSeek `deepseek-flash`，同时支持文字解析与单项重算；Key 走服务器环境变量注入。 |
| 2026-12-19 | 识别结果份量可调整并按比例缩放营养素，支持单项补充描述让 AI 重算。 |
| 2026-12-19 | 界面改版：饮食页按餐次（早餐 / 午餐 / 晚餐 / 加餐）必选并分组展示；「身体」与「我的」合并为「我的数据」。 |
| 2026-12-19 | 营养目标总热量由三大营养素自动换算，不手填；提供「根据档案自动计算」。 |
| 2026-12-19 | 登录模块采用单用户模式 + 支持注册：首个注册账号即唯一账号；PBKDF2 加盐存储密码，Bearer 令牌 30 天有效。 |
| 2026-12-19 | 当日版本定为 v1.0，建立版本追踪档案，代码推送 GitHub 私有仓库 DietTracker。 |

## 四、当前状态与下一步

- 线上 v1.0 已部署：登录页、饮食页、我的数据页均为新版；`/diet/api/auth/status` 正常，未登录访问业务接口返回 401。
- 线上尚无账号：首次打开页面为注册界面，由用户注册唯一账号。
- 本地仓库已提交并打标签 `v1.0`；GitHub 远端已配置，推送需用户完成 GitHub 授权。
- 后续候选需求（待确认）：多用户注册与数据隔离、体重 / 围度趋势图、常吃食物收藏、周报与数据导出。

## 五、对话索引

| 日期 | 对话 | 要点 |
|-|-|-|
| 2026-12-19 | 饮食 + 身体数据追踪系统搭建 | 需求提出：口述 / 照片录食谱、算热量与营养素、记录体重围度、按身高体重生成每日营养目标 |
| 2026-12-19 | 切换 DeepSeek 与识别结果调整 | 更换 API Key 为 DeepSeek；修复照片只能拍照不能选图；识别结果份量可调、单项问 AI 重算 |
| 2026-12-19 | 界面改版两条 | 饮食页重做、餐次必选与分组；身体与我的合并为「我的数据」，总热量自动换算 |
| 2026-12-19 | 添加登录模块 | 单用户注册 + 登录 + 修改密码 + 退出；全接口鉴权 |
| 2026-12-19 | 定版 v1.0 与 GitHub 上传 | 定义 v1.0，建立 DietTracker 项目档案（本文档），代码提交 / 打标签并推送 GitHub |