# 星界 (Star Realm)

[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](./LICENSE)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3.5-6DB33F.svg)](https://spring.io/projects/spring-boot)
[![Vue](https://img.shields.io/badge/Vue-3.5-4FC08D.svg)](https://vuejs.org/)

基于 Spring Boot 3.3.5 与 Vue 3.5 开发的个人收支记账与账单分析 Web 应用。

## 主要功能

- **收支记账与多渠道导入**
  - 支持日常收支录入、多条件检索及 Excel 导出。
  - 支持微信支付、支付宝、银行卡流水、PayPal 对账单的四步向导导入：后端读取 `category-rules.json` 规则匹配分类，并结合交易单号与滑动窗口指纹（微信/支付宝/银行卡 120 秒、PayPal 24 小时）跳过疑似重复入账。
- **统计看板、双端分析与汇率换算**
  - **工作台与个人活跃画像**：工作台总览展示精简账户收支条、活跃存钱计划小卡片与现代滚动公告；普通用户个人中心同步嵌入近 180 天账单/存钱/博客活跃贡献热力图。
  - **用户与管理员数据看板**：基于 ECharts 6.1.0 构建普通用户数据看板（`/main/charts`，折断轴收支趋势、支付渠道→分类流向和弦图、消费节律矩阵 ↔ 分类环比、收支与渠道环形图）及管理员全站聚合监控看板（`/main/site-analytics`，日活会话双轴趋势、六模块审计密度矩阵、渠道构成与治理闭环柱状图，不穿透私密明细）；字号与主题色联动切换。
  - 侧边栏提供常见货币换算与临时理财问答（需管理员在「网站公共配置」填入 `finexly_api_key` 或用户个人中心配置模型密钥）。
- **存钱计划与理财博客**
  - **存钱计划与明细**：双栏现代化弹窗支持 4:3 封面裁剪、5 套极光预设图与星界 Logo 加载失败占位兜底；「存一笔」绑定本人真实账单多选入账并防重复关联（收入正向计入、支出作扣减，支持批量移除释放账单）；明细页提供汇总 Hero、五阶充能进度条、GitHub 风格每日攒钱活跃点阵图与照片墙式按日分组时间线及原账单溯源摘要。
  - **理财博客与内容治理**：升级为基于 Tiptap 的独立编辑页与杂志感 Hero 展示页，支持 4:3 封面与 21:9 背景图 Canvas 裁剪与 5 套预设高清极光背景、三档可见范围、白名单网易云音乐/B站/YouTube 媒体卡片及内容自动初审；支持「小黑屋（最多 2 次整改重发）」与「陶片放逐」30 天冷静期无损回滚，超期物理清理孤儿附件。
- **DeepSeek 账单分析**
  - 用户在个人中心配置自己的 DeepSeek API Key 或兼容端点后开启；密钥在后端以 AES 加密落盘，详情接口仅返回是否已配置的状态，不回传密钥内容。
  - 支持流式对话、会话历史保存，以及 24 小时敏感词与违规次数监测（触发后按 4 档时长阶梯限制调用）。
- **多语言国际化、角色权限与安全体系**
  - 支持 `简体中文 (zh-CN)`、`English (en-US)`、`日本語 (ja-JP)`、`Deutsch (de-DE)` 全站 4 语种切换（含国旗矢量图标与 `Element Plus` / `dayjs` 同步），并在个人中心支持云端持久化语言、日期格式（`auto`/`iso`/`us`/`de`）及仅切换展示符号与千分位的账务主货币偏好（`CNY`/`USD`/`JPY`/`EUR`）。
  - 划分普通用户、管理员、超级管理员三级权限；初始密码账号未修改密码前受后端拦截器限制，仅放行改密与登出相关接口；支持个人中心近期登录设备/IP 追踪与一键撤销信任。
  - 支持「7 天内自动登录」（168 小时 JWT 与 Cookie 同步）与普通会话模式；内置极客蓝、青翠绿、紫罗兰、蛋黄琥珀 4 套主题色、深浅色切换、站内通知中心及全屏开屏转场。

## 技术栈

- **后端 (`springboot/`)**：Java 21、Spring Boot 3.3.5、MyBatis 3.0.3、PageHelper 1.4.7、MySQL 8、Spring WebFlux、Hutool 5.8.35、Apache POI 5.3.0、`java-jwt` 4.3.0
- **前端 (`vue/`)**：Vue 3.5、Vite 6.2、Vue Router 4.5、`vue-i18n` 11.7、Element Plus 2.14、ECharts 6.1、`@tiptap/vue-3` (3.35)、`@vueuse/core`、`@vueuse/motion`、`markdown-it`

## 目录结构

```text
PersonalFiPlat/
├── springboot/     # Spring Boot 后端源码、Mapper 与账单分类规则库 (rules/)
├── vue/            # Vue 3 前端源码、组件、工具逻辑与单元测试 (tests/)
├── sql/            # MySQL 建表脚本与分类记忆扩展建表脚本
├── docs/           # 首页界面设计评审归档文档
└── LICENSE         # Apache 2.0 开源协议
```

## 本地运行

### 前置环境

- JDK 21、Maven 3.9+
- MySQL 8.0+
- Node.js 20+（含 `npm`）

### 1. 初始化数据库

1. 创建 MySQL 数据库 `personal_fi_plat`（建议字符集 `utf8mb4`）。
2. 导入基础建表与演示数据脚本：[sql/personal_fi_plat.sql](./sql/personal_fi_plat.sql)。
3. 可选脚本：[sql/update_category_rules.sql](./sql/update_category_rules.sql) 为后续个人习惯与全局共识分类预留的建表结构，当前版本后端尚未读写这两张表。

### 2. 配置后端参数

可通过环境变量或私有文件 `springboot/src/main/resources/application-local.yml`（已被 `.gitignore` 忽略，不会入库）覆盖默认配置：

| 参数 / 环境变量 | 说明 | 默认值 |
| :--- | :--- | :--- |
| `SERVER_PORT` | 后端服务端口 | `8080` |
| `MYSQL_URL` | MySQL JDBC 连接串 | `jdbc:mysql://localhost:3306/personal_fi_plat?...` |
| `MYSQL_USERNAME` | 数据库用户名 | `root` |
| `MYSQL_PASSWORD` | 数据库密码 | `root` |
| `ip`（`application.yml` 配置项） | 拼接上传文件访问地址的主机名 | `localhost` |

- **关于 `STAR_REALM_AES_KEY`**：`ApiKeyCryptoUtil` 与预置护栏解密工具 `GuardrailCryptoUtil` 当前共用该环境变量，若未在源码中重新加密生成护栏正则或解耦两者密钥，切勿直接改写该环境变量，否则 `DeepseekController` 初始化解密护栏规则时将失败并阻止后端启动。

### 3. 启动后端

```bash
cd springboot
mvn spring-boot:run
```

### 4. 启动前端与登录说明

```bash
cd vue
npm install
npm run dev
```

启动后访问 `http://localhost:5173`。默认对接 `http://localhost:8080` 上的本地后端；所有 API、文件上传、导出及流式请求均已通过环境变量 `VITE_API_BASE_URL` 与 [vue/src/utils/apiBase.js](./vue/src/utils/apiBase.js) 统一收口管理，如需更改后端地址仅需调整配置。

初始化脚本内置了以下可登录账号（预设资源路径若缺少本地 `files/` 上传目录可能裂图，重新上传即可）：

- **超级管理员**：`admin` / `superadmin`（需在登录页切换身份为「系统管理员」；管理员账号不支持前端自助注册）
- **普通用户演示账号**：`Zirconium` / `12345`（也可点击注册创建新账号；若使用预设初始密码 `123456` 的测试账号登录，需按弹窗提示修改为强密码后使用）
- **实时汇率功能**：需先以管理员身份登录，在「网站公共配置」页面填入 `finexly_api_key`。

### 5. 构建与测试

请在仓库根目录分别进入前后端目录执行（避免在同一终端连续相对路径跳转）：

**前端测试与构建**（`vue/` 目录）：

```bash
node --test tests/*.test.mjs
npm run build
```

**后端测试**（`springboot/` 目录）：

```bash
mvn test
```

> `SpringbootApplicationTests` 需连接本地已初始化的 MySQL，`ChannelBillParserTest` 依赖本地 `temp-examples/` 对账单样本；无数据库与样本环境时，可使用 Maven `-Dtest` 参数单独运行纯单测 `TokenUtilsTest`、`BillCategoryClassifierTest` 与 `BillDeduplicationEngineTest`。

## 开源协议

本项目基于 [Apache License 2.0](./LICENSE) 开源协议发布。

Copyright © 2026 Star Realm Team
