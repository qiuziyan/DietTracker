# DietTracker

个人饮食与身体数据追踪系统。支持口述 / 文字 / 照片录入食谱，自动估算热量与营养素；记录体重与围度；按身高体重生成每日营养目标。

当前版本：**v1.2**（2026-12-20）

## 功能

- **登录模块**：单用户版（仅可注册一个账号，注册后关闭注册入口）；PBKDF2 加盐哈希存储密码；令牌有效期 30 天；支持修改密码与退出登录。
- **饮食记录**：文字 / 语音 / 照片 / 扫码四种录入方式；扫码支持条形码与二维码：条码查 OpenFoodFacts 商品库、二维码链接 / 文本由 AI 解析商品营养；查不到时可拍营养成分表识别并「记住」条码，下次扫码直接出结果（结果按码缓存在本地 H2）；AI（DeepSeek）识别菜品并估算份量、热量与营养素；识别结果可调整份量并按比例重算、可单项「问 AI 重算」；文字录入时边输入边检索历史吃过的食物，点选即可加入识别结果；餐次（早餐 / 午餐 / 晚餐 / 加餐）必选；记录按餐次分组展示，已记录项可随时「改重量」并按比例重算营养。
- **营养看板**：每日营养环 + 蛋白质 / 脂肪 / 碳水 / 膳食纤维进度条。
- **我的数据**：个人档案（性别、生日、身高、体重、活动水平、BMI）；每日营养目标（总热量 = 蛋白×4 + 碳水×4 + 脂肪×9 自动换算，支持按档案自动计算与手动修改；只需设置一次，之后每天自动继承上一日目标，无需重复填写）；身体记录（体重、腰围、胸围、臀围、臂围、大腿围、小腿围，按指标切换的变化曲线图查看趋势）。
- **账号管理**：修改密码、退出登录、AI 连接状态。

## 技术栈

| 层 | 技术 |
|---|---|
| 前端 | Vue 3 + Vite + TypeScript + vue-router + axios；扫码解码用 @zxing/browser + @zxing/library（按需加载） |
| 后端 | Spring Boot 3.2 + Spring Data JPA + H2（文件库） |
| AI | DeepSeek（`deepseek-flash`，OpenAI 兼容接口，支持文字与图片） |
| 运行环境 | JDK 17、Nginx 反向代理、systemd |

## 目录结构

```
DietTracker/
├── backend/                 Spring Boot 后端（端口 8081，仅监听本机）
│   └── src/main/java/com/diettacker/
│       ├── config/          拦截器、跨域配置
│       ├── controller/      REST 接口
│       ├── dto/             接口数据对象
│       ├── entity/          数据实体
│       ├── repository/      数据访问
│       └── service/         业务逻辑（营养计算、餐食、AI、认证）
├── frontend/                Vue 3 前端（部署在 /diet/ 子路径）
│   └── src/
│       ├── api/             接口封装与登录令牌处理
│       ├── router/          路由与登录守卫
│       └── views/           LoginView / DiaryView / MeView
└── deploy/deploy.ps1        一键构建部署脚本
```

## 本地开发

后端（需 JDK 17 + Maven）：

```bash
cd backend
mvn spring-boot:run
# 默认 http://localhost:8081 ，数据文件位于 ./data/dietdb
```

前端（需 Node.js）：

```bash
cd frontend
npm install
npm run dev
```

## 配置

`backend/src/main/resources/application.yml` 中的 AI Key 通过环境变量注入：

```
AI_API_KEY=你的 DeepSeek API Key
```

服务器上放在 `/opt/diet-tracker/config.env`（权限 600），由 systemd `EnvironmentFile` 读取，不进入代码仓库。

## 线上地址

http://47.98.63.202/diet/ （Nginx 80 → `/diet/api/` 反代 127.0.0.1:8081，`/diet/` 静态资源）

## 版本记录

| 版本 | 日期 | 说明 |
|---|---|---|
| v1.0 | 2026-12-19 | 首个正式版本：饮食 / 营养 / 身体数据追踪 + DeepSeek 识别 + 登录模块 + 新版界面 |
| v1.1 | 2026-12-19 | 新增扫码录入（条码 / 二维码查商品营养 + 营养成分表识别记住条码） |
| v1.2 | 2026-12-20 | 每日营养目标从上一日自动继承（无需每天填写）；身体记录改为变化曲线图；已记录项支持改重量并按比例重算营养；文字录入时按输入内容检索历史食物并可点选加入 |

## 后续版本规划

- 多用户注册与数据隔离
- 更多数据导出方式（CSV / 周报）
