# DietTracker

个人饮食与身体数据追踪系统。支持口述 / 文字 / 照片录入食谱，自动估算热量与营养素；记录体重与围度；按身高体重生成每日营养目标。

当前版本：**v1.0**（2026-12-19）

## 功能

- **登录模块**：单用户版（仅可注册一个账号，注册后关闭注册入口）；PBKDF2 加盐哈希存储密码；令牌有效期 30 天；支持修改密码与退出登录。
- **饮食记录**：文字 / 语音 / 照片三种录入方式；AI（DeepSeek）识别菜品并估算份量、热量与营养素；识别结果可调整份量并按比例重算、可单项「问 AI 重算」；餐次（早餐 / 午餐 / 晚餐 / 加餐）必选；记录按餐次分组展示。
- **营养看板**：每日营养环 + 蛋白质 / 脂肪 / 碳水 / 膳食纤维进度条。
- **我的数据**：个人档案（性别、生日、身高、体重、活动水平、BMI）；每日营养目标（总热量 = 蛋白×4 + 碳水×4 + 脂肪×9 自动换算，支持按档案自动计算与手动修改）；身体记录（体重、腰围、胸围、臀围、臂围、大腿围、小腿围及近 30 天历史）。
- **账号管理**：修改密码、退出登录、AI 连接状态。

## 技术栈

| 层 | 技术 |
|---|---|
| 前端 | Vue 3 + Vite + TypeScript + vue-router + axios |
| 后端 | Spring Boot 3.2 + Spring Data JPA + H2（文件库） |
| AI | DeepSeek（`deepseek-flash`，OpenAI 兼容接口，支持文字与图片） |
| 运行环境 | JDK 17、Nginx 反向代理、systemd |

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

http://47.98.63.202/diet/

## 版本记录

| 版本 | 日期 | 说明 |
|---|---|---|
| v1.0 | 2026-12-19 | 首个正式版本：饮食 / 营养 / 身体数据追踪 + DeepSeek 识别 + 登录模块 + 新版界面 |
