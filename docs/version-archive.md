# DietTracker · 项目档案

> 本档案按项目汇总关键决策、版本记录、当前状态与对话索引。每次重要沟通后在「决策记录」追加，新对话先看「当前状态与下一步」。  
> 最后更新：2026-12-20 13:40

## 一、项目概况

DietTracker 是一套个人饮食与身体数据追踪系统：口述、文字、照片或扫码录入食谱，自动估算热量与营养素；记录体重和围度；按身高体重生成每日营养目标。独立于「成长跟踪」项目，共用同一台阿里云服务器，以 `/diet/` 子路径与旧站隔离。

| 项目 | 内容 |
|-|-|
| 线上地址 | http://47.98.63.202/diet/ |
| 本地代码 | `F:\ChatGPT\DietTracker`（backend + frontend + deploy） |
| GitHub 仓库 | [https://github.com/qiuziyan/DietTracker](https://github.com/qiuziyan/DietTracker) （私有仓库） |
| 服务器 | 47.98.63.202（阿里云 ECS，Alibaba Cloud Linux 3，2 核 1.8 GiB） |
| 服务器目录 | `/opt/diet-tracker/backend`、`/opt/diet-tracker/www/diet`、`/opt/diet-tracker/logs`、`/opt/diet-tracker/config.env` |
| 进程与端口 | systemd 服务 `diet-tracker`；Spring Boot 8081（仅监听 127.0.0.1）；Nginx 80 反代 `/diet/api/` 与静态 `/diet/` |
| 当前版本 | v1.3（2026-12-20 定版），本地标签 `v1.3` |

技术栈与要点：

- 前端 Vue 3 + Vite + TypeScript + vue-router + axios，部署在 `/diet/` 子路径（`base: '/diet/'`，history 模式 `/diet/`）。
- 后端 Spring Boot 3.2.12，JDK 17，Maven 打包 `diet-tracker-1.0.0.jar`。
- 数据库 H2 文件模式：`jdbc:h2:file:./data/dietdb;AUTO_SERVER=TRUE`，JPA `ddl-auto: update`。
- AI 文字解析接 DeepSeek（`deepseek-flash`，`https://api.deepseek.com`）；照片识别（食物 / 营养成分表）接通义千问 `qwen3.8-max`（阿里云百炼，`https://dashscope.aliyuncs.com/compatible-mode/v1`，OpenAI 兼容，默认关闭思考模式）；API Key 通过服务器 `/opt/diet-tracker/config.env` 的 `AI_API_KEY`、`VISION_API_KEY` 注入，不进代码仓库。
- 识别流程为「模型认菜 + 估份量 + 判断做法/烹调油，营养由标准食物成分表换算」：`FoodCompositionTable` 加载 `resources/food-data/food-composition.json`（341 种食物、990 个匹配词，每 100 克热量与蛋白/脂肪/碳水/纤维，参考《中国食物成分表》标准版第 6 版整理）；命中成分表 `source=table`，否则用模型兜底估算 `source=ai`；热量按 蛋白×4+碳水×4+脂肪×9 计算，清炒/红烧/油炸按做法校正烹调油（蒸煮卤烤凉拌汤为 0）。
- 登录为单用户模式：仅可注册一个账号，注册后关闭注册入口；密码 PBKDF2-HMAC-SHA256 加盐哈希；登录签发 30 天令牌（Bearer）；除 `/api/auth/status`、`/api/auth/login`、`/api/auth/register` 外所有 `/api/**` 均校验令牌。
- 每日营养目标中总热量 = 蛋白质×4 + 碳水×4 + 脂肪×9 自动换算，只读；蛋白质、脂肪、碳水、纤维可手动修改，也可按档案自动计算。
- 页面底部两个 Tab：「饮食」「我的数据」。
- 扫码录入：饮食页支持拍 / 选条形码或二维码图片，前端 @zxing/browser 按需加载解码；后端 `BarcodeService` 条码查 OpenFoodFacts、二维码链接抓页面文字 / 文本码交 AI 提取营养；结果按码缓存到 H2 `product_cache` 表；查不到时引导拍营养成分表识别并记住条码。

## 二、版本与部署记录

| 版本 / 批次 | 日期 | 内容 |
|-|-|-|
| 初版上线 | 2026-12-19 | 系统首次部署：饮食记录（文字 / 语音 / 照片）、营养计算、身体记录、营养目标；照片识别接火山方舟 ARK |
| 第 2 版 | 2026-12-19 | 识别模型切换为 DeepSeek（文字 + 图片）；新增「从相册选择」入口；识别结果份量可调并按比例重算；每项支持「问 AI 重算」（`/api/ai/recalc-item`） |
| 第 3 版 | 2026-12-19 | 界面改版：饮食页重做（胶囊日期栏、营养环 + 宏量进度条、餐次必选、记录按餐次分组、新识别结果卡片）；「身体」与「我的」合并为「我的数据」 |
| v1.0 | 2026-12-19 | 新增登录模块（注册 / 登录 / 修改密码 / 退出），全接口鉴权；定版为 v1.0，建立本档案 |
| v1.1 | 2026-12-19 | 新增「扫码」录入（饮食页第 4 种方式）：条形码查 OpenFoodFacts 商品库获取每 100 克热量与营养素；二维码链接抓页面文字 / 文本码交 DeepSeek 解析；查不到时引导拍营养成分表识别，并把条码与结果写入本地 H2 `product_cache` 缓存记住；缓存按码命中，下次直接出结果 |
| **v1.2** | 2026-12-20 | 每日营养目标从上一日自动继承，无需每天填写（`TargetService.effective`：当日未单独设置则沿用此前最近一次设置）；身体记录改为变化曲线图（SVG，7 项指标可切换）；已记录项支持「改重量」并按比例重算热量与营养素（`PUT /api/meals/{id}`）；文字录入时边输入边检索历史吃过的食物（`GET /api/meals/history?q=`），点选加入识别结果后可改重量再记录 |
| **v1.3（当前线上）** | 2026-12-20 | 照片识别准确度升级：① 视觉模型从 DeepSeek flash 换为通义千问 `qwen3.8-max`（阿里云百炼，失败自动降级 DeepSeek）；② 新增标准食物成分表换算（341 种食物 / 990 匹配词），模型只认菜估量与做法油量，营养由成分表计算；③ 识别结果标注「成分表 / AI 估算 / 建议核对」；文字解析与「问 AI」重算也走成分表换算；服务端配置新增 `VISION_API_KEY`、`VISION_MODEL` |

- 部署脚本：`deploy\deploy.ps1`（全量构建、上传、重启、健康检查），执行 `pwsh -NoProfile -ExecutionPolicy Bypass -File ".\deploy\deploy.ps1"`。
- 本地 git：`main` 分支 v1.1 提交 `f5d6350`「v1.1: 新增扫码录入（条码/二维码查商品营养 + 营养成分表识别记住条码）」，标签 `v1.1`（上一版 v1.0 为 `79ac6c3`）；v1.2 提交 `208e893`「v1.2: 每日营养目标从上一日继承 + 身体记录改为变化曲线图」与 `94365ef`「v1.2: 已记录项支持改重量 + 录入时检索历史食物」，标签 `v1.2` 指向 `94365ef`；均已推送远端 `https://github.com/qiuziyan/DietTracker.git`（main 与标签 v1.0 / v1.1 / v1.2），`frontend/package-lock.json` 已上传，本地 main 跟踪 origin/main。
- 代码不含密钥：API Key 仅在服务器 `config.env`；`.gitignore` 排除构建产物、本地 H2 数据、日志与 `config.env`。
- Nginx 配置在 `/etc/nginx/conf.d/growth.conf`（追加 `/diet` 相关 location），改动前备份 `/root/growth.conf.bak-20261219`；旧站 `http://47.98.63.202/`（成长跟踪）不受影响。
- 版本看板：本地 `F:\ChatGPT\DietTracker\docs\DietTracker版本发布看板.html`；在线豆包 HTML：[DietTracker · 版本与发布看板](https://4ms4cha925d7v.doubao.link/app/app_17m9kt0wyag)；云端地址：http://47.98.63.202/boards/diet/（看板中心 http://47.98.63.202/boards/，可切换两个项目的看板）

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
| 2026-12-19 | 扫码录入方案：因线上是 HTTP（非安全上下文）无法用实时摄像头，改为拍照 / 相册选图 + 前端 ZXing 解码；8–14 位数字条码查 OpenFoodFacts 商品库，二维码链接抓页面文字窗口 / 文本码交 DeepSeek 提取每 100 克营养；结果按码缓存到 H2 `product_cache` 表；未收录时引导拍营养成分表识别（`mode=label`）并记住条码；缓存与外部查询均在服务端执行（链接抓取做 SSRF 防护）。 |
| 2026-12-20 | 每日营养目标不再每天填写：每日目标 = 当日设置（若有）否则取此前最近一次设置（从上一日继承），`/api/target` 与饮食汇总接口均按此解析；身体记录不再逐日列表展示，改为按指标（体重 / 腰围 / 胸围 / 臀围 / 臂围 / 大腿围 / 小腿围）切换的变化曲线图。 |
| 2026-12-20 | 已记录项支持改重量：`PUT /api/meals/{id}` 按 新重量/原重量 等比重算热量、蛋白、脂肪、碳水、纤维（重量需 > 0，记录不存在返回 404）；录入时历史食物联想：文字输入边打字边检索（`GET /api/meals/history?q=`，按名称去重取最近一次记录的营养，最多 8 条，空关键词返回最近吃过的），点选后加入识别结果列表，可调重量再「全部记录」。 |
| 2026-12-20 | 用户确认部署 v1.2 上线（11:53，提交 `94365ef`）：沿用 `deploy.ps1 -SkipBuild` 上传现有构建产物；线上 `/diet/` 200、`index-RIikSfHm.js` 与 `DiaryView-EwWqN3GS.js` 200、`PUT /api/meals/1` 与 `GET /api/meals/history` 未登录均 401、旧站 200，H2 数据原样保留；版本看板同步更新到 v1.2（本地、云端 `/opt/boards/diet/`、豆包 HTML）。 |
| 2026-12-20 | 照片识别准确度方案：用户采纳两条——「标准食物成分表换算，模型只负责认菜 + 估份量」与「换视觉能力最强的模型」。视觉模型选通义千问 `qwen3.8-max`（阿里云百炼，Vision Arena 国产最高分；约 5 分钱/张，普通模式不开深度思考）；文字解析仍用 DeepSeek `deepseek-flash` 控成本；海外 Claude/Gemini 因服务器跨境不可直连不采用。 |
| 2026-12-20 | 成分表实现：内置 `food-composition.json`（341 种食物：主食/肉蛋奶/水产/蔬菜水果/零食饮品/调味油/常见家常菜，990 个名称与别名匹配词）；模型输出 name/food/grams/cooking/oilGrams/confidence 及兜底营养；后端精确→包含（最长词优先）匹配后按每 100 克换算，热量统一 蛋白×4+碳水×4+脂肪×9；生食材按做法加烹调油（蒸煮卤烤凉拌汤=0，清炒 5–10g，红烧/干煸 10–15g，油炸/干锅 15–25g），成菜条目不重复加油；未命中用模型估算并标 `source=ai`。 |
| 2026-12-20 | 用户提供百炼 API Key 并明确同意部署 v1.3（13:36，提交 `3ec5598`）：服务器 `config.env` 新增 `VISION_API_KEY`、`VISION_MODEL=qwen3.8-max`（Key 仅存服务器，不进仓库）；本地用真实菜品照片验证 3 项全部命中成分表、耗时约 5.6 秒，文字解析与单项「问 AI」重算（水煮/吃一半）验证通过后部署。 |

## 四、当前状态与下一步

- 线上 v1.3 已部署（2026-12-20 13:36，提交 `3ec5598`）：照片识别切通义千问 `qwen3.8-max`（百炼）+ 标准食物成分表换算（341 种食物 / 990 匹配词）；识别结果带「成分表 / AI 估算 / 建议核对」标签；文字解析与「问 AI」重算同步走成分表。服务器 `config.env` 已加 `VISION_API_KEY`、`VISION_MODEL=qwen3.8-max`；重启后 `diet-tracker` active（MainPID 29571），`/diet/` 与 `/diet/login` 200、旧站 200。
- v1.2 功能（目标继承、身体曲线、已记录改重量、历史食物联想）保持不变；线上 H2 数据保留，已注册唯一账号（当前未登录）。
- 本地验证记录：菜品照片（番茄炒蛋 + 米饭 + 西兰花）识别为 米饭 180g / 210 kcal、番茄炒蛋 120g / 109 kcal、西兰花 30g / 12 kcal，全部 `source=table`，耗时 5.6s；文字「一碗米饭、两个卤鸡腿、一份清炒油麦菜」全部命中成分表并计入烹调油；「问 AI」补充「只吃了一半、水煮没放油」后油麦菜 100g / 19 kcal / 脂肪 0.3g。
- 本地 git：`main` 分支 v1.3 提交 `3ec5598`「feat: 视觉模型升级为通义千问 qwen3.8-max + 标准食物成分表换算」，标签 `v1.3`。
- 版本看板已同步 v1.2（数据截至 2026-12-20 11:55）：本地 `F:\ChatGPT\DietTracker\docs\DietTracker版本发布看板.html`、云端 http://47.98.63.202/boards/diet/（旧版备份 `index.html.bak-v11`）、豆包 HTML https://4ms4cha925d7v.doubao.link/app/app_17m9kt0wyag 。
- 代码：本地 `F:\ChatGPT\DietTracker` 已与 GitHub 私有仓库（[https://github.com/qiuziyan/DietTracker](https://github.com/qiuziyan/DietTracker)）同步：main 分支已推送 v1.2 提交 `208e893`、`94365ef`，标签 `v1.2` 指向 `94365ef`；标签 `v1.0` = `79ac6c3`、`v1.1` = `f5d6350`；`frontend/package-lock.json` 已上传，本地 main 跟踪 origin/main。
- 后续候选需求（待确认）：多用户注册与数据隔离、常吃食物收藏、周报与数据导出。

## 五、对话索引

| 日期 | 对话 | 要点 |
|-|-|-|
| 2026-12-19 | 饮食 + 身体数据追踪系统搭建 | 需求提出：口述 / 照片录食谱、算热量与营养素、记录体重围度、按身高体重生成每日营养目标 |
| 2026-12-19 | 切换 DeepSeek 与识别结果调整 | 更换 API Key 为 DeepSeek；修复照片只能拍照不能选图；识别结果份量可调、单项问 AI 重算 |
| 2026-12-19 | 界面改版两条 | 饮食页重做、餐次必选与分组；身体与我的合并为「我的数据」，总热量自动换算 |
| 2026-12-19 | 添加登录模块 | 单用户注册 + 登录 + 修改密码 + 退出；全接口鉴权 |
| 2026-12-19 | 定版 v1.0 与 GitHub 上传 | 定义 v1.0，建立 DietTracker 项目档案（本文档），代码提交 / 打标签并推送 GitHub |
| 2026-12-19 | 添加扫码录入 | 饮食页新增「扫码」录入：条码 / 二维码读商品营养（OpenFoodFacts + AI 解析），未收录可拍营养成分表识别并记住条码，缓存于 product_cache；发布 v1.1，更新看板 |
| 2026-12-20 | 完成 v1.1 GitHub 同步 | 推送 v1.1 提交 f5d6350 并补齐标签 v1.0 / v1.1，补传 package-lock.json，本地与远端对齐 |
| 2026-12-20 | 完成 v1.2 功能开发 | 每日营养目标从上一日继承（无需每天填写）；身体记录改为变化曲线图；本地构建 + 后端冒烟测试通过，待确认部署 |
| 2026-12-20 | 补充 v1.2 改动与项目合并 | 已记录项改重量、录入时历史食物检索；豆包「饮食体重」项目合并入 DietTracker（2 个对话移入，空项目移除） |
| 2026-12-20 | 部署 v1.2 上线 | 用户确认部署 v1.2（11:53）；线上验证通过，H2 数据保留；版本看板本地 / 云端 / 豆包 HTML 同步更新为 v1.2 |
| 2026-12-20 | 照片识别准确度升级（v1.3） | 用户反馈图片识别准确度不高；评估方案后采纳「标准食物成分表换算 + 最强视觉模型」；选通义千问 qwen3.8-max + 341 种食物成分表；用户提供百炼 Key 并同意部署，13:36 上线 |
