# 数码商城 · UI 设计规范（Design Spec）

> **文档性质**：设计规范与实施契约。不含可直接粘贴运行的代码补丁，全部以「变量名 → 值」「规则 → 判定方法」表述。
> **品牌名**：数码商城（三端统一，不使用其他品牌名）。
> **适用代码**：`code/frontend` — Vue 3.4 + Element Plus 2.7 + Vite 5，现有 11 个商城路由 + 平台端 9 个运营 tab + 15 个 AI 页面 + 商家端 6 个 tab。
> **基线原则**：**以现有已实现的项目为唯一骨架**。设计与截图只提供视觉语言（配色、留白、圆角、卡片结构、状态表达），不改变路由、页面数量、字段、接口与交互流程。
> **版本**：v2.0 / 2026-11-22

---

## 0. 修订说明（v1.0 → v2.0）

上一版误将设计稿的**信息架构**当作目标，导致规范中出现大量本项目并不存在的页面与色值。本版按两条原则重写：

| 项 | v1.0（已废弃） | v2.0（本版） |
| --- | --- | --- |
| 品牌 | 旧品牌名（与设计稿同名，已弃用） | **数码商城**（三端仅副标题不同） |
| 主色 | `#1D5FE0`（新引入） | **`#2563EB`**（代码中已有 13 处 + `ai-admin.css` 权威定义） |
| 深色侧栏 | `#0E1B36 → #152A4E`（新引入） | **`#1E293B`**（`MerchantLayout.vue:59` 已有），激活态用主色 |
| 页面底色 | `#F4F7FB`（新引入） | **`#F5F7FA`**（`App.vue:10` 已有） |
| 价格红 | `#E23A3A`（新引入） | **`#DC2626`**（已有 17 处），与危险色同值、按用法区分 |
| 后台架构 | 建议拆为 8 个独立路由 | **维持单页 tab 现状**，不拆路由 |
| 页面清单 | 按设计稿 8+8+8 | **按现有 `router/index.js` 与 `menuConfig.js` 实际页面** |
| 设计稿定位 | 待对齐的目标 | **仅视觉参考**，逐项标注采用／不采用 |

**核心判断**：本项目的问题不是「缺页面」，而是「缺统一」。因此规范的产出应是**一套能套在现有 32 个页面上的 token 与组件规则**，而不是一张需要新建 6 个页面的改造蓝图。

---

## 1. 使用方式

| 角色 | 用法 |
| --- | --- |
| 实施者 | 按第 4 章建 token 层，按第 5 章对齐三端外壳，按第 8 章逐页落地，按第 9 章顺序推进 |
| 评审者 | 用第 2 章缺陷清单销项，用第 9.2 验收清单判定 |
| 后续 AI 智能体 | 本文件为唯一设计依据；与代码冲突时以「不改变功能」为前提处理，不允许新增页面或接口假设 |

---

## 2. 现状诊断

结论：**现有功能完整，视觉无系统**。32 个页面共用一套 Element Plus 默认主题，但各自覆写了不同色值，导致外壳不统一、语义色混用。

### 2.1 必须修正的缺陷（按优先级）

| # | 缺陷 | 证据 | 判定 |
| --- | --- | --- | --- |
| D1 | **双蓝混用** | 全项目 `grep "--el-"` = **0 处**。EP 主色仍为默认 `#409EFF`；自定义品牌蓝为 `#2563EB`（`ai-admin.css:60,73`、`AdminLayout.vue:125,165`） | P0。主按钮/聚焦/分页为一种蓝，侧栏激活/Logo/链接为另一种蓝，同屏可辨 |
| D2 | **主行动按钮用危险红** | `Cart.vue:46`「去结算」、`Checkout.vue:46`「提交订单」均为 `type="danger"` 实心红 | P0。危险色被用于正常交易主路径，语义错误；且这是商城转化最关键的两个按钮 |
| D3 | **品牌标识四套** | `🛒 数码电商平台`（`MainLayout.vue:4`）、`DM 数智商城`（`AdminLayout.vue:5-8`）、`🏪 商家工作台`（`MerchantLayout.vue:4`）、`数码电商平台`（`Login.vue:4`） | P0。同一产品四种呈现，且三处用 emoji 作 Logo |
| D4 | **侧栏配色两套** | 平台白底 `#fff`（`AdminLayout.vue:108`）；商家深灰 `#1E293B`（`MerchantLayout.vue:59`）；商城无侧栏 | P1。三端身份无法通过外壳区分 |
| D5 | **页面底色三种** | `#F5F7FA`（`App.vue:10`、`MainLayout.vue:117`）、`#F6F8FB`（`AdminLayout.vue:184`）、`#F1F5F9`（`MerchantLayout.vue:69`） | P1。端间切换明度跳变 |
| D6 | **表格操作按钮为实心彩底** | `AdminDashboard.vue:67-68,79-80` 使用 `size="small" type="danger"/"success"` 实心按钮 | P1。一行内 3~4 个实心彩块，视觉噪声高；设计稿统一为文字按钮 |
| D7 | **表格斑马纹与设计稿不符** | 表格均带 `stripe`（`AdminDashboard.vue:42`、`MerchantCenter.vue:55`、`AfterSaleList.vue:16`） | P2。设计稿全部为白底 + hover 高亮，无斑马纹 |
| D8 | **商品图裁切** | `Home.vue:44`、`ProductList.vue:103` 图区固定 `height:160px` + `fit="cover"` | P1。数码产品（手机/笔记本）为竖长构图，cover 会切掉主体 |
| D9 | **面向开发者的文案残留** | `Home.vue:20`「暂无热门商品（后端开发完成后展示）」、`ProductList.vue:51` 同 | P0。产品界面出现开发备注 |
| D10 | **emoji 混入业务文案** | `OrderList.vue:17` 店铺名前缀 `🏪` | P2 |
| D11 | **无 token 层** | 硬编码色值 200+ 处，21 个 `.vue` 各自 `<style scoped>`，仅有 `ai-admin.css`（86 行）覆盖 AI 模块 | P0。改一次主色需动 21 个文件 |
| D12 | **公共组件缺失** | 页头、统计卡、筛选栏、状态标签、空态在每页重复手写，字距与间距各行其是 | P1 |

### 2.2 现存结构（规范的骨架，不得改动）

| 端 | 入口 | 页面构成 | 来源 |
| --- | --- | --- | --- |
| 商城 | `MainLayout.vue`（横向顶栏） | 11 个路由：`/home` `/products` `/products/:id` `/chat` `/cart` `/checkout` `/orders` `/orders/:id` `/after-sales` `/complaints` `/merchant/apply`；另有 `/login` | `router/index.js:24-36` |
| 平台后台 | `AdminLayout.vue`（侧栏 228px） | 1 个页面 9 个 tab（`stats` `users` `applies` `products` `orders` `aftersales` `notices` `comments` `logs`）+ 15 个 AI 独立路由 | `menuConfig.js:11-64`、`router/index.js:52-80` |
| 商家后台 | `MerchantLayout.vue`（侧栏 210px） | 1 个页面 6 个 tab（`shop` `products` `orders` `aftersales` `complaints` `stats`） | `MerchantLayout.vue:6-11`、`MerchantCenter.vue` |

**总量**：32 个可访问页面/视图。规范必须覆盖全部，不得只美化首页。

---

## 3. 设计目标与原则

| 原则 | 表述 | 判定方法 |
| --- | --- | --- |
| **P1 单一色源** | 全站仅一套品牌蓝，Element Plus 必须纳入同一色板 | 全站蓝色种类 ≤ 4（主色、主色浅底、侧栏深灰、图表辅助青）；EP 变量覆盖命中 ≥ 1 |
| **P2 外壳统一** | 三端共用 Logo 结构、主色、圆角、字号梯度，仅侧栏宽度与密度区分身份 | 三端首屏并排，Logo 结构与主色一致 |
| **P3 数据优先** | 后台视觉重量向数据倾斜：数值 > 单位 > 标签 | 统计卡数值字号 ≥ 标签 × 1.8，字重 ≥ 600 |
| **P4 密集不拥挤** | 表格页首屏可见完整行 ≥ 8 | 1920×1080 下表格可见行数 ≥ 8 |
| **P5 语义不混用** | 主色只用于主行动与选中；危险色只用于破坏性操作 | 抽查全部 `type="danger"` 按钮，均属删除/禁用/拒绝类；交易主按钮为 `primary` |
| **P6 功能零改动** | 本次只改样式与模板结构，不改 script 逻辑、接口、字段、校验 | `git diff` 中 `script` 段变更 = 0 行 |

**禁止词表**（评审遇到即视为未完成）：「现代感」「高级感」「简洁大气」「科技感」——一律替换为可测量描述。

---

## 4. 设计 Token

### 4.1 色彩

#### 4.1.1 品牌蓝（沿用现有 `#2563EB`）

| Token | 值 | 来源／用途 |
| --- | --- | --- |
| `--color-primary` | `#2563EB` | 现有 13 处使用；主按钮、选中、链接、图表主序列 |
| `--color-primary-hover` | `#1D4ED8` | 悬停 |
| `--color-primary-active` | `#1E40AF` | 按下（`MainLayout.vue:113` 已用于 Logo，色系一致） |
| `--color-primary-light-3` | `#6B96F0` | 禁用态主按钮 |
| `--color-primary-light-5` | `#92B4F4` | 浅色悬停 |
| `--color-primary-light-7` | `#C7D9FA` | 弱化边框 |
| `--color-primary-light-8` | `#DBE6FC` | 浅分割 |
| `--color-primary-light-9` | `#EEF4FF` | 选中底（`AdminLayout.vue:162` 已用此值，保留） |
| `--color-primary-bg` | `#F5F8FF` | 大面积浅底、信息条（`Home.vue:39` 的 `#EFF6FF` 与此同族，可统一） |

#### 4.1.2 深色侧栏（沿用商家端现有的 `#1E293B`）

| Token | 值 | 来源／用途 |
| --- | --- | --- |
| `--color-nav-bg` | `#1E293B` | `MerchantLayout.vue:59` 已有；平台端改为同值 |
| `--color-nav-bg-deep` | `#0F172A` | 侧栏底部渐变收口（可选，180deg） |
| `--color-nav-text` | `#CBD5E1` | `MerchantLayout.vue:62` 已有 |
| `--color-nav-text-active` | `#FFFFFF` | 选中文字 |
| `--color-nav-item-active-bg` | `#2563EB` | 选中实心底（替代现有 `#334155`，使激活态与主色一致） |
| `--color-nav-item-hover-bg` | `#334155` | `MerchantLayout.vue:63-64` 已有 |
| `--color-nav-divider` | `rgba(255,255,255,0.08)` | 分组线 |

> **取舍**：设计稿侧栏为深藏蓝渐变，本规范不引入新色族，改用现有 `#1E293B`。理由：与全站 slate 灰阶同源，且商家端已实现，平台端只需换底色一处。

#### 4.1.3 红（合并，靠用法区分）

| Token | 值 | 用途 |
| --- | --- | --- |
| `--color-price` | `#DC2626` | 商品价格、实付金额、优惠数字（现有 17 处，保留） |
| `--color-danger` | `#DC2626` | 删除、禁用、拒绝、冻结（同值） |
| `--color-danger-bg` | `#FEE2E2` | 危险标签浅底 |

> **取舍说明**：上一版主张把价格红与危险红拆成两个值（`#E23A3A` / `#DC2626`）。本版放弃拆分，原因是引入新红需改动 17 处，且与 EP `danger` 默认值 `#F56C6C` 又形成第三套。同一色值下通过**使用位置**区分：价格只作文字与数字，危险只作按钮/标签的底或字，二者不同屏并列出现。同时 D2（用 danger 做主按钮）必须修正，否则真正的混淆源仍在。

#### 4.1.4 语义色

| Token | 值 | 浅底 | 用途 |
| --- | --- | --- | --- |
| `--color-success` | `#16A34A` | `#DCFCE7` | 正常、通过、已上架、已完成 |
| `--color-warning` | `#D97706` | `#FEF3C7` | 待付款、待审核、库存预警、草稿 |
| `--color-info` | `#64748B` | `#F1F5F9` | 已取消、已下架、拒绝的中性表达 |
| `--color-accent-cyan` | `#0D9488` | — | 图表第二序列（现有 `#0f766e` 同族，可统一） |

**状态语义固定表**（对应现有订单状态枚举 0–4）：

| 状态 | 枚举 | 标签色 |
| --- | --- | --- |
| 待付款 | 0 | warning |
| 待发货 | 1 | primary |
| 待收货 | 2 | accent-cyan |
| 已完成 | 3 | success |
| 已取消 | 4 | info |

> 现有 `OrderList.vue:27` 仅输出纯文字状态，后台表格用 `el-tag`，两处表达不一致。规范要求**全部改为标签**（6.5 节），语义按上表。

#### 4.1.5 中性灰阶（沿用 slate，即现有体系）

| Token | 值 | 现状证据 |
| --- | --- | --- |
| `--color-gray-950` | `#0F172A` | 18 处 |
| `--color-gray-700` | `#334155` | 15 处 |
| `--color-gray-600` | `#475569` | 10 处 |
| `--color-gray-500` | `#64748B` | 32 处 |
| `--color-gray-400` | `#94A3B8` | 47 处（最高频） |
| `--color-gray-300` | `#CBD5E1` | 3 处 |
| `--color-gray-200` | `#E2E8F0` | 12 处 |
| `--color-gray-100` | `#F1F5F9` | 17 处 |
| `--color-gray-50` | `#F8FAFC` | 13 处 |
| `--color-page-bg` | `#F5F7FA` | `App.vue:10` |
| `--color-surface` | `#FFFFFF` | — |

> 灰阶**一个值都不改**。这是改造能在 32 个页面安全推进的前提：代码已大量使用这套值，规范只是把它们登记为 token。

### 4.2 字体

字体栈沿用 `App.vue:10`：`-apple-system, "Segoe UI", "Microsoft YaHei", sans-serif`。
数值与单号建议 `font-variant-numeric: tabular-nums`（现有 `.mono` / `.mono-text` 已用等宽字体，保留）。

| Token | 字号/行高 | 字重 | 现有对应 |
| --- | --- | --- | --- |
| `--fs-display` | 34 / 44 | 700 | 商城首页横幅主标题 |
| `--fs-h1` | 24 / 34 | 700 | 页面主标题（现有 `ProductDetail` 24px 沿此档） |
| `--fs-h2` | 20 / 28 | 600 | 区块标题、统计数值 |
| `--fs-h3` | 17 / 24 | 600 | `ai-admin.css:12-17` 已定义 17px/600，沿用 |
| `--fs-body-lg` | 15 / 24 | 500 | 强调正文 |
| `--fs-body` | 14 / 22 | 400 | 默认正文、表格 |
| `--fs-caption` | 13 / 20 | 400 | 辅助列（现有大量使用） |
| `--fs-mini` | 12 / 18 | 400 | 时间戳、备注（现有大量使用） |

> 与现状兼容：现有高频字号为 12 / 13 / 14 / 17 / 22 / 26，本表保留 12 / 13 / 14 / 17，上限收敛到 34。**正文层级不动**。

### 4.3 间距（4px 基数）

`--space-1` 4 · `--space-2` 8 · `--space-3` 12 · `--space-4` 16 · `--space-5` 20 · `--space-6` 24 · `--space-8` 32

**分配规则**：
- 卡片内 padding：标准 16px，紧凑 12px（同页必须统一）
- 卡片间距：12px（后台）/ 16px（商城栅格）
- 区块间距：16px（现有 `.block { margin-top: 16px }` 已是此值，保留）
- 页面内边距：商城 24px，后台 20px 24px

### 4.4 圆角

| Token | 值 | 用途 |
| --- | --- | --- |
| `--radius-xs` | 4px | 角标 |
| `--radius-sm` | 6px | 小标签、缩略图（现有 `border-radius: 6px` 多处） |
| `--radius-md` | 8px | 按钮、输入框、菜单项 |
| `--radius-lg` | 12px | 卡片、统计卡、图表容器 |
| `--radius-xl` | 16px | 弹窗 |
| `--radius-pill` | 999px | 状态徽标、胶囊 |

### 4.5 阴影

| Token | 值 | 用途 |
| --- | --- | --- |
| `--shadow-card` | `0 1px 2px rgba(15,23,42,0.04), 0 4px 12px rgba(15,23,42,0.04)` | 卡片默认（替代 `el-card` 默认投影） |
| `--shadow-hover` | `0 8px 24px rgba(15,23,42,0.08)` | 商品卡悬停 |
| `--shadow-float` | `0 12px 32px rgba(15,23,42,0.12)` | 下拉、浮层 |

### 4.6 动效

`--dur-fast` 120ms（hover）· `--dur-base` 200ms（卡片/折叠）· `--ease-standard` `cubic-bezier(0.4,0,0.2,1)`

约束：不引入超过 8px 的位移动画；表格行无入场动画；图表无循环动画。

### 4.7 尺寸

| Token | 值 | 现状 → 目标 |
| --- | --- | --- |
| `--header-h-mall` | 64px | Element 默认 60 → 64 |
| `--header-h-console` | 56px | 平台 56 保持；商家默认 60 → 56 |
| `--aside-w-platform` | 228px | 保持不变（`AdminLayout.vue:3`） |
| `--aside-w-merchant` | 210px | 保持不变（`MerchantLayout.vue:3`） |
| `--content-max-mall` | 1200px | `ProductDetail.vue:231` 已用 1200，统一到全商城 |
| `--content-max-console` | 无（全宽） | 后台吃满，避免大屏留白 |
| `--table-row-h` | 52px | 现状约 48 → 52 |

**响应式断点**（沿用 `ai-admin.css:84` 的 1200 断点并补齐）：

| 断点 | 行为 |
| --- | --- |
| ≥1600px | 后台统计卡 4 列，图表并排 |
| 1200–1599px | 统计卡 4 列 |
| 992–1199px | 统计卡 2 列（现有实现，保留） |
| 768–991px | 商城商品 3 列 |
| <768px | 商城商品 2 列；表格横向滚动 |

### 4.8 层级

`--z-sticky` 100 · `--z-nav` 200 · `--z-dropdown` 1000 · `--z-modal` 2000（不低于 EP 默认）

---

## 5. 三端外壳规范

### 5.1 统一品牌标识

三端必须同构，仅副标题不同。**不使用任何 emoji 作为 Logo，不引入图形商标。**

```
[图标块 28×28，圆角 8，主色底，白色 EP 图标 ShoppingBag 16px]
+ [主名「数码商城」，18px / 700]
+ [副名，11px / 400]
```

| 端 | 主名 | 副名 | 主名颜色 |
| --- | --- | --- | --- |
| 商城（浅色顶栏） | 数码商城 | 探索科技 · 智能生活 | `--color-gray-950` |
| 平台后台（深色侧栏） | 数码商城 | 平台管理后台 | `#FFFFFF` |
| 商家后台（深色侧栏） | 数码商城 | 商家中心 | `#FFFFFF` |
| 登录页 | 数码商城 | —（居中：图标在上，22px/700） | `--color-gray-950` |

**改动落点**：`MainLayout.vue:4`、`AdminLayout.vue:4-10`、`MerchantLayout.vue:4`、`Login.vue:4`。四处必须一次性改完，这是品牌一致性的唯一验收点。

### 5.2 商城顶栏（`MainLayout.vue`）

| 区域 | 规格 |
| --- | --- |
| 高度 | 64px，白底，底部 1px `--color-gray-200`，`sticky` 吸顶 |
| 左：品牌 | 距左 24px（现有 `.logo` margin-right 24px 保留） |
| 中：主导航 | 现有 7 项不变（首页/商品/智能导购/购物车/我的订单/我的售后/商家入驻）；项间距 24px，14px/500；激活项 `--color-primary` + 底部 2px 下划线 |
| 右：用户区 | 头像 28px 圆形 + 昵称 14px + 下拉箭头；现有 `el-dropdown` 结构不变 |

> **不实现**设计稿中的胶囊搜索框与「消息/购物车/头像」三图标组。原因：本项目无全局搜索接口（搜索能力在 `ProductList` 筛选栏内），加一个点不动的输入框属于伪功能。见 10 章 P0-1。

### 5.3 平台后台外壳（`AdminLayout.vue`）

| 区域 | 现状 | 目标 |
| --- | --- | --- |
| 侧栏底色 | `#fff` | `--color-nav-bg`（`#1E293B`） |
| Logo 区 | 30px `DM` 方块 + 两行文字 | 按 5.1；文字转白，副名 `rgba(255,255,255,.55)` |
| 菜单分组标题 | EP 默认 | 13px/500 `#CBD5E1`；分组间距 8px |
| 菜单项 | 42px 高；选中 `#EEF4FF` 底 + `#2563EB` 字 + 左侧 2px 竖线 | 40px 高，圆角 8；选中改 **`#2563EB` 实心底 + 白字**，去左侧竖线（深底上不可见） |
| 悬停态 | `#F8FAFC` | `#334155` |
| 顶栏 | 56px 白底，面包屑 + 用户名 + 红色退出按钮 | 保持结构；退出按钮改 `default` 文字按钮（顶栏红色实心过重） |
| 面包屑 | `管理后台 / 组名 / 页面名` | 13px，根 `#94A3B8`，当前 `#0F172A`/500（现有实现，保留） |
| 主内容区 | `#F6F8FB`，padding 16 | `--color-page-bg`，padding 20px 24px |

### 5.4 商家后台外壳（`MerchantLayout.vue`）

| 区域 | 现状 | 目标 |
| --- | --- | --- |
| 侧栏 | `#1E293B`，210px，6 项平铺 | 保留宽度与底色；补 Logo 区（5.1），菜单项 40px 高圆角 8 |
| 选中态 | `#334155` 底白字 | `#2563EB` 实心底白字（与平台端一致） |
| 顶栏 | 默认 60px，标题「商家中心」+ 用户名 + 红色退出 | 56px；标题改面包屑「商家中心 / 当前 tab 名」；退出改文字按钮 |
| 主内容区 | `#F1F5F9` | `--color-page-bg` |

> 商家端菜单仅 6 项，与设计稿 8 项不同。**不新增菜单项**（设计稿的「营销中心」无对应功能，「店铺设置」在本项目是 `shop` tab 内的表单）。

### 5.5 三端身份区分（仅这四项）

| 维度 | 商城 | 平台后台 | 商家后台 |
| --- | --- | --- | --- |
| 外壳 | 横向顶栏 | 深色侧栏 228px | 深色侧栏 210px |
| 主内容 max-width | 1200px | 无（全宽） | 无（全宽） |
| 信息密度 | 宽松（卡片间距 16） | 紧凑（12） | 紧凑（12） |
| 视觉重心 | 商品图 | 统计数值与图表 | 待办与订单 |

---

## 6. 组件规范

所有组件以 Element Plus 为基础。标注「变量」= 只改 token；「覆盖」= 需少量选择器覆盖；「新建」= 需新增业务组件。

### 6.1 按钮

| 类型 | 高度 | 圆角 | 内距 | 字号 | 底色 | 文字 |
| --- | --- | --- | --- | --- | --- | --- |
| primary | 36 | 8 | 0 20 | 14/500 | `--color-primary` | `#FFF` |
| default | 36 | 8 | 0 20 | 14/500 | `#FFF` + 1px `gray-200` | `gray-700` |
| link | 32 | — | 0 4 | 13/500 | 透明 | `--color-primary` |
| danger | 36 | 8 | 0 20 | 14/500 | `--color-danger` | `#FFF` |
| small | 32 | 6 | 0 12 | 13/500 | 同上 | 同上 |
| large | 40 | 8 | 0 24 | 16/500 | 同上 | 同上 |

**用法规则（对应 D2、D6）**：
1. 交易主路径（去结算、提交订单、立即购买）→ **primary**。现有 `Cart.vue:46`、`Checkout.vue:46` 的 `danger` 必须改。
2. `danger` 仅用于：删除、禁用、冻结、拒绝、取消订单、退出登录；优先用 `link type="danger"` 而非实心块。
3. 表格行内操作（编辑/上架/下架/详情/处理）→ **`link` 类型**，间距 12px。现有实心 `size="small" type="success"` 全部改。
4. 同屏 primary ≤ 2 个。

### 6.2 输入与筛选

| 项 | 规格 |
| --- | --- |
| 高度 | 36（默认）/ 32（small） |
| 圆角 | 8 |
| 边框 | 1px `gray-200`；聚焦 1px `--color-primary` + `0 0 0 2px rgba(37,99,235,0.12)` |
| 占位符 | `gray-400` 13px |
| 筛选栏 | 现有 `.tool-row`（`ai-admin.css:42`）保留：flex + gap 8/12，右侧查询 primary + 重置 default |

### 6.3 卡片

| 变体 | 规格 | 落地位置 |
| --- | --- | --- |
| 数据卡 | 白底，圆角 12，`--shadow-card`，padding 16；图标 36×36（圆角 10，`primary-light-9` 底）+ 标签 12px `gray-500` + 数值 20px/600 `gray-950` | 平台 `stats`、商家 `stats`（现有 `el-statistic` 卡需替换结构） |
| 内容卡 | 白底，圆角 12，padding 20，标题 16/600 + 右侧操作 | 图表、表单容器（替代 `el-card` 默认） |
| 商品卡 | 见 6.3.1 | 商城 2 处 |
| 订单卡 | 白底，圆角 12，padding 16；头行（店铺/单号/状态）+ 内容行（图 80×80、件数、金额、时间）+ 操作行右对齐 | 现有 `.order-card`（`OrderList.vue:15`）保留结构，只调样式 |
| 列表卡 | 用于售后/咨询行 | `AfterSaleList`、`ComplaintList` |

#### 6.3.1 商品卡（新建 `NovaProductCard`，替代 `el-card` 默认）

| 层 | 规格 | 修正点 |
| --- | --- | --- |
| 图区 | 高 200px，底 `linear-gradient(180deg,#FFFFFF,#EEF4FD)`，图片 `object-fit: contain` + 居中 | 修 D8：cover 改 contain 防裁切；`Home.vue:44` 160px → 200px |
| 角标 | 左上 12px，高 20，胶囊，12px：新品=`primary`，热卖=`price`，均白字 | 新增；**无字段则不显示**（见 P0-3） |
| 收藏 | 右上 28px 圆形白底 + `shadow-card` | 现有无收藏接口，不实现 |
| 信息 | padding 12；名称 14/500 单行省略；副标题 12px `gray-400` 单行省略 | 现有一致，有字段才显示副标题 |
| 价格行 | `¥` 12px + 数值 18px/700 `--color-price`；右侧 28px 圆形加购按钮 | 现为 `#DC2626` 纯文字，补尺寸与按钮 |

### 6.4 表格（覆盖 D6、D7）

| 项 | 规格 |
| --- | --- |
| 表头 | 高 44，底 `gray-50`，13px/500 `gray-500`，无竖线 |
| 数据行 | 高 52，白底，**去 stripe**，hover `#F5F8FF`，行线 1px `gray-100` |
| 首列 | 缩略图 48×48 圆角 6 + 主名 14/500 + 副名 12px `gray-400`（现有 `.prod-cell` 保留，尺寸统一） |
| 状态列 | 标签（6.5），不输出纯文字 |
| 操作列 | `link` 按钮，间距 12，固定右侧 |
| 空态 | `el-empty` 统一文案（6.6） |
| 分页 | 右对齐，距表 16px，保留 `background`，加「共 N 条」 |

> 影响：`AdminDashboard.vue`（6 张表）、`MerchantCenter.vue`（5 张表）、`AfterSaleList.vue`、`ComplaintList.vue`。

### 6.5 状态标签

| 类型 | 规格 | 落地 |
| --- | --- | --- |
| 状态标签 | 高 22，圆角 6，padding 0 8，12px；浅底 + 语义色字，**无边框**（现有 `el-tag` 带边框，需覆盖） | 全部订单/商品/审核/售后状态 |
| 计数徽标 | 高 18，胶囊，11px，红底白字 | 菜单未读数（可选） |
| 分类标签 | 高 22，圆角 6，`gray-100` 底 `gray-600` 字 | 商品分类、SKU |

> 现有 `el-tag` 的 `type="success"/"danger"/"warning"/"info"` 映射到 4.1.4 即可，**只改外观不改判定逻辑**。

### 6.6 空态与加载（覆盖 D9）

| 状态 | 规格 |
| --- | --- |
| 空态 | `el-empty` + 用户语言 + 可选主按钮；`image-size` 统一 96 |
| 禁止文案 | 「后端开发完成后展示」「演示」「测试」等开发者措辞 |
| 加载 | 表格 `v-loading`（现有已用，保留）；卡片区 `el-skeleton` |
| 按钮加载 | `:loading`（现有已用，保留） |

**必须替换的文案**：

| 位置 | 现有 | 改为 |
| --- | --- | --- |
| `Home.vue:20` | 暂无热门商品（后端开发完成后展示） | 暂无推荐商品，换个分类看看 |
| `ProductList.vue:51` | 暂无商品（后端商品接口开发完成后展示） | 没有找到符合条件的商品 |
| `Checkout.vue:60` | 模拟支付：下单后订单列表「去支付」 | 下单后请前往订单列表完成支付 |

### 6.7 步骤条

**本项目现状无步骤条**：`Cart.vue`、`Checkout.vue` 均无；也没有「支付完成」页（支付后跳回订单详情）。

| 决策 | 说明 |
| --- | --- |
| 本期不新增 | 属信息结构新增，非样式改动 |
| 若后续新增 | 24px 节点、2px 连接线、主色已完成段；列为 P2-1 |

### 6.8 AI 导购对话（`ChatView.vue`，两栏）

**现状**：单卡片内两栏——左会话列表 + 右对话区（消息流 + 快捷问题 + 输入框）。**不改为设计稿的三栏**（右侧「选购条件」面板无对应数据）。

| 元素 | 规格 | 现有类名 |
| --- | --- | --- |
| 会话项 | 高 40，圆角 8，13px；选中 `primary-light-9` 底 + `primary` 字 + 左侧 2px 竖线 | `.session-item.active` |
| 用户气泡 | `--color-primary` 底白字，圆角 12 / 右下 4，最大宽 78%，13px/1.7 | `.msg.user .bubble` |
| AI 气泡 | `gray-100` 底 `gray-700` 字，圆角 12 / 左下 4 | `.msg.assistant .bubble` |
| 意图标签 | 12px 胶囊，`gray-100` 底 `gray-500` 字 | `.intent-tag` |
| 推荐商品卡 | 白底 + 1px `gray-200` + 圆角 8，宽 160；名称 13px 两行省略 + 价格 14/600 `--color-price` | `.mini-card` |
| 快捷问题 | 胶囊 `el-tag`，`gray-100` 底，hover 转 `primary-light-9` | `.quick-tag` |
| 输入区 | 输入框 40px + primary 按钮 40px，间距 8 | `.input-area` |
| 思考中 | 「正在为你筛选…」+ 3 点动效（120ms） | `.bubble` 占位 |

> `ai-admin.css:69-75` 的 `.chat-bubble` 属管理端抽屉，商城对话另有一套 `.bubble`。两处**不合并选择器**，只统一取值。

### 6.9 图表（ECharts，已装 `echarts@6`）

| 项 | 规格 |
| --- | --- |
| 线图 | 2px `--color-primary`；区域渐变 `rgba(37,99,235,0.18) → 透明` |
| 环形 | 主色 + `accent-cyan` + warning + success + info；中心数值 20/600 |
| 坐标轴 | 轴线 `gray-200`，刻度 11px `gray-400`，网格虚线 `gray-100` |
| 图例 | 右侧竖排 12px，色块 8×8 |

---

## 7. Element Plus 映射策略

**本次改造最高杠杆的一步**：现有 0 处 EP 变量覆盖，补上即可消除 D1，且不影响任何页面逻辑。

### 7.1 第一层：全局变量（覆盖即生效）

| EP 变量 | 目标值 | 解决 |
| --- | --- | --- |
| `--el-color-primary` | `#2563EB` | D1 |
| `--el-color-primary-light-3` | `#6B96F0` | 禁用 |
| `--el-color-primary-light-5` | `#92B4F4` | 浅悬停 |
| `--el-color-primary-light-7` | `#C7D9FA` | 边框 |
| `--el-color-primary-light-8` | `#DBE6FC` | 浅分割 |
| `--el-color-primary-light-9` | `#EEF4FF` | 选中底 |
| `--el-color-primary-dark-2` | `#1E40AF` | 按下 |
| `--el-color-success` / `-light-9` | `#16A34A` / `#DCFCE7` | 状态 |
| `--el-color-warning` / `-light-9` | `#D97706` / `#FEF3C7` | 状态 |
| `--el-color-danger` / `-light-9` | `#DC2626` / `#FEE2E2` | 与价格同源 |
| `--el-color-error` | `#DC2626` | 与 danger 对齐 |
| `--el-color-info` / `-light-9` | `#64748B` / `#F1F5F9` | 中性 |
| `--el-text-color-primary` | `#0F172A` | 标题 |
| `--el-text-color-regular` | `#475569` | 正文 |
| `--el-text-color-secondary` | `#64748B` | 次要 |
| `--el-text-color-placeholder` | `#94A3B8` | 占位 |
| `--el-text-color-disabled` | `#CBD5E1` | 禁用 |
| `--el-border-color` | `#E2E8F0` | 边框 |
| `--el-border-color-light` | `#EEF2F7` | 浅边框 |
| `--el-border-color-lighter` | `#F1F5F9` | 行线 |
| `--el-border-color-extra-light` | `#F8FAFC` | 极浅 |
| `--el-fill-color-blank` | `#FFFFFF` | 容器 |
| `--el-fill-color-light` | `#F8FAFC` | 表头、hover |
| `--el-fill-color-lighter` | `#F5F7FA` | 页面底 |
| `--el-bg-color-page` | `#F5F7FA` | D5 |
| `--el-border-radius-base` | `8px` | 按钮/输入 |
| `--el-border-radius-small` | `6px` | 小控件/标签 |
| `--el-font-size-base` | `14px` | 基准 |
| `--el-font-family` | 4.2 字体栈 | 统一 |
| `--el-menu-bg-color` | `transparent` | 让侧栏深色透出 |
| `--el-menu-text-color` | `#CBD5E1` | 深色侧栏 |
| `--el-menu-active-color` | `#FFFFFF` | 选中文字 |
| `--el-menu-hover-bg-color` | `#334155` | 悬停 |
| `--el-menu-item-height` | `40px` | 菜单项 |
| `--el-card-border-radius` | `12px` | 卡片 |
| `--el-box-shadow-light` | `--shadow-card` 同值 | 卡片阴影 |
| `--el-table-row-hover-bg-color` | `#F5F8FF` | 表格 hover |
| `--el-table-header-bg-color` | `#F8FAFC` | 表头 |

### 7.2 第二层：组件级覆盖（必须写选择器）

| 组件 | 覆盖点 | 影响页面 |
| --- | --- | --- |
| `el-menu` | 深色侧栏选中态改实心圆角块；去 EP 默认边框 | `AdminLayout`、`MerchantLayout` |
| `el-table` | 行高 52、去斑马纹、表头 13px | 6 张表 |
| `el-tag` | 去边框、浅底实心、圆角 6、高 22 | 全部状态列 |
| `el-pagination` | 当前页实心主色，右对齐 | 全部列表页 |
| `el-card` | 圆角 12、阴影、header padding 16px 20px | 全部页面 |
| `el-input` / `el-select` | 高度 36、聚焦双环 | 全部筛选与表单 |
| `el-dialog` | 圆角 16、header 分隔线 | 地址弹窗、商品弹窗、找回密码 |
| `el-statistic` | 数值 20/600、标题 12px `gray-500` | 平台/商家统计区 |
| `el-descriptions` | 边框 `gray-200`、label 底 `gray-50` | `MerchantCenter` 店铺信息 |
| `el-tabs` | 激活项主色 + 2px 下划线 | `OrderList`、`Login` |

### 7.3 需新建的业务组件

| 组件 | 替代对象 | 复用页面数 |
| --- | --- | --- |
| `NovaProductCard` | `Home`/`ProductList` 的 `el-card` | 2 |
| `NovaStatCard` | `el-statistic` 卡 | 2（平台 stats、商家 stats） |
| `NovaPageHeader` | 各页手写标题（`ai-head` 等） | ≥ 20 |
| `NovaStatusTag` | 各处 `el-tag` 状态判定 | ≥ 12 |
| `NovaFilterBar` | `.tool-row` 的重复实现 | ≥ 10 |

> 组件内**禁止内联十六进制色值**，取值必须来自 token。

### 7.4 文件组织（实施时创建，本规范不提供代码）

| 文件 | 职责 | 批次 |
| --- | --- | --- |
| `src/styles/tokens.css` | 4.1–4.8 全部变量 | B0 |
| `src/styles/element-override.css` | 7.1 + 7.2 | B0 |
| `src/styles/base.css` | reset 归并（`App.vue:9` 全局样式迁入）、滚动条、工具类 | B0 |
| `src/components/nova/*.vue` | 7.3 五个组件 | B1 |

引入顺序：`element-plus/dist/index.css` → `tokens.css` → `element-override.css` → `ai-admin.css`。现有 `main.js:5-6` 只有 EP 与 ai-admin，需插入两项。

---

## 8. 页面级规范

> 「参考」指向 `docs/design-refs/` 的设计稿，**只借视觉语言，不改页面结构**。
> 「不采用」明确列出设计稿有、本项目不实现的内容，防止实施时误加功能。

### 8.1 商城端（11 路由 + 登录）

| 页面 | 文件 | 参考 | 现有结构（保留） | 视觉改造点 | 不采用 |
| --- | --- | --- | --- | --- | --- |
| 首页 | `Home.vue` | `mall-01` | 单 `el-card` 横幅 + 「热门商品」标题 + 4 列商品栅格 + 空态 | 横幅改深蓝渐变（`#1E40AF→#2563EB`）+ 白字 + 双按钮；标题 24/700；商品卡换 `NovaProductCard`；空态改文案（D9） | Hero 产品摄影、服务保障条、分类宫格（无数据） |
| 商品列表 | `ProductList.vue` | `mall-02` | 单行 `el-form inline` 筛选（关键词/分类/品牌/价格/排序）+ 4 列栅格 + 分页 | 筛选栏装进白底圆角 12 卡片（padding 16）；栅格列距 16；排序改 `el-radio-group` 按钮组 | 左侧多维筛选面板、每页条数、面包屑 |
| 商品详情 | `ProductDetail.vue` | `mall-03` | 左图区（主图 380 + 缩略图）+ 右信息（标题/简介/价格块/SKU/数量/按钮）+ 描述·参数·评价 tab | 主按钮「立即购买」primary、「加入购物车」default；缩略图 72→64；tab 激活主色；价格块底色见 P1-2 | 倒计时条、配送地址行、服务承诺四图标、猜你喜欢（无数据） |
| AI 智能导购 | `ChatView.vue` | `mall-04` | 两栏：会话列表 + 对话区（消息流/快捷问题/输入框） | 按 6.8 统一气泡、会话项、推荐卡；输入区 40px | 三栏布局、右侧选购条件面板、匹配度百分比 |
| 购物车 | `Cart.vue` | `mall-05` | 单卡片：自定义表头行 + 商品行（勾选/图/单价/数量/小计/删除）+ 底部结算栏 | 表头 `gray-50` 底 44 高；行高 88；**「去结算」danger → primary（D2）**；合计 20/700 `--color-price` | 步骤条、右侧摘要、优惠券行、搭配购买 |
| 确认订单 | `Checkout.vue` | `mall-06` | 地址网格卡（新增/设默认）+ 商品清单卡 + 备注与提交卡 | 地址卡选中态主色描边 + `primary-light-9` 底；**「提交订单」danger → primary（D2）**；卡片间距 16 | 步骤条、支付方式、费用明细、优惠券、协议勾选 |
| 我的订单 | `OrderList.vue` | `mall-07` | `el-tabs` 6 状态 + 订单卡（店铺/单号/倒计时/状态/商品/金额/操作）+ 分页 | 状态改 `NovaStatusTag`；去 🏪（D10）；倒计时 `tabular-nums`；操作按钮统一 small | 个人中心侧边导航、搜索框、状态计数 |
| 订单详情 | `OrderDetail.vue` | `mall-07` | 状态头（状态 + 行动提示 + 支付倒计时）+ 订单号/下单时间 + 两栏（左：商品清单、金额台账、售后记录；右：收货信息、物流跟踪、支付信息）+ 操作（支付/取消/确认收货/评价） | 状态头浅底 `gray-50` + `NovaStatusTag` + 一句「该状态该做什么」，强色只给倒计时（左侧 3px 色条，`tabular-nums`）；金额台账式右对齐、两位小数、20/600 `--color-price`；商品行「单价 × 数量」+ 小计右对齐；售后记录两行结构；容器 `--content-max-mall` | 全宽主色实心状态条（改为浅底 + 语义标签）；无数据时的物流时间轴（整卡不渲染） |
| 我的售后 | `AfterSaleList.vue` | `merchant-05` | 卡片头（状态筛选 + 刷新）+ `el-table`（单号/商品/类型/状态/操作） | 表格按 6.4；状态标签；操作改 link | 统计卡、右侧流程图、满意度环形 |
| 我的咨询 | `ComplaintList.vue` | — | 列表 + 提交咨询 | 与售后同规格 | — |
| 商家入驻 | `MerchantApply.vue` | `platform-03` | 入驻表单 + 状态回显 | label 宽度统一 100；提交 primary；审核状态用标签 | 资质上传九宫格、审核流程条 |
| 登录 | `Login.vue` | — | 居中卡片 + 登录/注册 tab + 找回密码弹窗 | 标题「数码商城」（5.1）；卡片宽 420 圆角 16（`--radius-xl`）；背景深蓝渐变（与首页横幅同一套蓝），不做纯色底；tab 激活主色 | 左侧品牌插画区 |

### 8.2 平台后台（`AdminDashboard.vue`，9 tab）

> **保持单页 tab 架构**（`route.query.tab` 驱动，`menuConfig.js` 已注册），不拆路由。可选重构见 P1-1。

| tab | 菜单名 | 参考 | 现有结构（保留） | 视觉改造点 | 不采用 |
| --- | --- | --- | --- | --- | --- |
| `stats` | 数据总览 | `platform-01` | 4 列 `el-statistic` 卡 + 交易趋势卡（近 7/30 日 radio） | 统计卡换 `NovaStatCard`；图表按 6.9；卡片间距 12 | 订单分布环形、待办事项、热销品类排行（无接口） |
| `users` | 用户管理 | `platform-02` | `.tool-row`（关键词/角色/状态 + 搜索）+ 表格（ID/账号/昵称/手机/角色/状态/店铺/注册时间/操作）+ 分页 | 表格按 6.4；角色与状态改标签；操作「禁用/启用」改 link + danger；「改角色」保留下拉 | 3 统计卡、导出按钮 |
| `applies` | 入驻审核 | `platform-03` | 筛选（审核状态）+ 表格 + 审核操作 | 通过=primary link，拒绝=danger link；首列店铺名 + 申请编号双行 | 4 统计卡、双栏详情、资质缩略图 |
| `products` | 商品管理 | `platform-04` | 筛选 + 表格 + 分页 | 首列商品图 48 + 名称双行；状态标签；操作 link | 风险检测列、展开审核面板、审核意见输入 |
| `orders` | 订单管理 | `platform-06` | 筛选 + 表格 + 分页 | 单号等宽；金额 `--color-price`；状态标签 | 4 统计卡、异常提醒浮层、异常行高亮 |
| `aftersales` | 售后管理 | `merchant-05` | 筛选 + 表格 + 处理 | 同 `AfterSaleList` | 流程时间轴、时效卡 |
| `notices` | 公告管理 | `platform-07` | 公告列表 + 新增/编辑 | 卡片化：标题 15/600 + 时间 12px `gray-400` + 正文 13px | Banner 管理、推荐位配置（无接口） |
| `comments` | 评价审核 | — | 评价列表 + 审核操作 | 商品缩略图 + 内容 + 星级 | — |
| `logs` | 操作日志 | `platform-08`（仅参考表格密度） | 日志表格 | 单号/时间等宽；低饱和文字 | 权限矩阵、角色列表、数据范围单选（无对应功能） |

### 8.3 平台 AI（15 个独立路由）

| 分组 | 页面 | 共用规范 |
| --- | --- | --- |
| 知识库（3） | 商品知识库、知识切片、Embedding 检索 | `ai-admin.css` 已有 `.ai-page`/`.ai-head`/`.stat-row` 结构，**保留类名**，仅把裸色值换 token：`.ai-head h3` 17/600 `gray-950`；`.stat-box` 圆角 10→12、边框 `gray-200`；`.chunk-card` 圆角 8、类型文字 `primary`；`.chat-bubble.user` `#2563EB` → `--color-primary` |
| 导购运营（7） | 任务、Run、Step、推荐、问答、评价分析、增长报告 | 同上；`.qa-item` 分割线 `gray-100`；`.preview-cell` 两行省略 |
| 基础配置（5） | 模型、Prompt、Tool、两个调试页 | 同上；表单 label 宽度统一；`.mono` 等宽保留 |

> 这 15 页已有统一的 `ai-admin.css` 体系，是**本项目视觉最规范的部分**。正确做法是把它扩展成全站基础，而非推翻重写。

### 8.4 商家后台（`MerchantCenter.vue`，6 tab）

| tab | 菜单名 | 参考 | 现有结构（保留） | 视觉改造点 | 不采用 |
| --- | --- | --- | --- | --- | --- |
| `shop` | 店铺信息 | `merchant-08` | `el-descriptions` 只读 + 分割线 + 编辑表单（名称/Logo URL/横幅 URL/简介） | descriptions 边框 `gray-200`、label 底 `gray-50`；表单区卡片化；保存 primary | 左侧设置子导航、Logo 上传组件、营业状态开关、认证条 |
| `products` | 商品管理 | `merchant-02` | `el-radio-group` 状态筛选（全部/草稿/已上架/已下架）+ 表格 + 发布编辑弹窗 | 状态筛选改按钮组样式；首列 48 图 + 名称；状态标签；操作 link | 状态计数徽标、库存统计 4 卡、发布商品独立页（**保留弹窗**） |
| `orders` | 订单发货 | `merchant-04` | 表格 + 发货操作 | 单号等宽；金额 `--color-price`；发货 primary small | 状态 Tab 计数、时间区间、批量发货 |
| `aftersales` | 售后处理 | `merchant-05` | 表格 + 处理 | 同 `AfterSaleList` | 4 统计卡、类型 Tab、右侧流程 |
| `complaints` | 客户咨询 | — | 咨询列表 + 回复（`.cp-*` 类已有） | `.cp-quote` 底 `gray-50` 圆角 6（已有，换 token）；回复 primary | — |
| `stats` | 经营统计 | `merchant-07` | 图表 + 统计 | 图表按 6.9；统计卡换 `NovaStatCard` | 双轴趋势、流量环形、商品排行、用户画像（需接口） |

### 8.5 跨页通用要求

1. 每页有页头：主标题 `--fs-h1` + 副标题 13px `gray-500`；`ai-head` 已是此结构，其余页面补齐。
2. 页面内边距统一（商城 24 / 后台 20·24）。
3. 首屏可见核心操作，不被卡片高度推到折叠线下。
4. 加载态不得白屏（现有 `v-loading` 已覆盖表格）。
5. 移除全部开发者话术（6.6 表）。

---

## 9. 落地顺序与验收

### 9.1 批次

| 批次 | 范围 | 文件 | 风险 | 回归 |
| --- | --- | --- | --- | --- |
| **B0 基础层** | token + EP 覆盖 + base 归并 | 新增 `tokens.css`、`element-override.css`、`base.css`；`main.js` 引序 | 低（纯新增） | 三端各开 1 页，检查弹窗/下拉/表格是否错位；重点看 `el-tag`、`el-pagination` |
| **B1 外壳与品牌** | 四处 Logo 统一、侧栏深色化、顶栏高度、页面底色 | `MainLayout`、`AdminLayout`、`MerchantLayout`、`Login`、`App.vue` | 中（外壳影响内部 padding） | 三端首页 + 一表格页 + 一表单页 |
| **B2 商城高频** | 首页、列表、详情、AI 导购 | `Home`、`ProductList`、`ProductDetail`、`ChatView` + `NovaProductCard` | 中（模板大改） | 4/3/2 列响应式、空态、图片比例、气泡对齐 |
| **B3 交易链路** | 购物车、结算、订单、售后、咨询 | `Cart`、`Checkout`、`OrderList`、`OrderDetail`、`AfterSaleList`、`ComplaintList` | 高（**含 D2 按钮语义修正**，须验证不误触） | 走通下单全流程；核对金额；确认无 danger 主按钮 |
| **B4 后台双端** | 平台 9 tab + 商家 6 tab | `AdminDashboard`、`MerchantCenter` + `NovaStatCard`、`NovaFilterBar`、`NovaStatusTag` | 高（两个 800+ 行单文件） | 每 tab 逐一截图比对；表格列宽与分页 |
| **B5 收尾** | 15 个 AI 页 token 化、图表配色、空态文案、焦点态 | `ai-admin.css` 与 15 个 AI 页 | 低 | 逐页取色比对；键盘 Tab 走查 |

### 9.2 每批验收（缺一不可）

1. DevTools 全局搜索 `#409EFF` 结果 = 0。
2. 该批改动文件内 `grep "#[0-9a-fA-F]\{6\}"` 仅命中 token 文件。
3. 1440×900 与 1920×1080 下无横向滚动条。
4. 空态/加载/错误三态可见。
5. 与对应设计稿并排比对，差异逐条记录；允许的差异需在提交说明写明原因。
6. `git diff` 中 `<script>` 段变更 = 0 行（P6）。

### 9.3 禁止事项

- 页面组件内新增硬编码色值（含 rgb/rgba）。
- 为「对齐设计稿」而新增路由、菜单项、字段、接口调用、表单校验。
- 未完成 B0 直接改 B2/B3（会重复劳动）。
- 引入新 UI 库或图标库（统一用 `@element-plus/icons-vue`，已全局注册）。

---

## 10. 待确认项

### P0（阻塞，需先定）

| 编号 | 问题 | 影响 | 建议 |
| --- | --- | --- | --- |
| P0-1 | 商城顶栏是否加搜索框（设计稿有，现无；搜索能力在 `ProductList` 筛选栏） | 若加，需 `getProductPage(keyword)` 支持全局跳转，属功能改动 | 建议**不加输入框**；如需入口，放一个跳转 `/products` 的搜索图标 |
| P0-2 | 平台后台侧栏是否确认改深色（`#1E293B`） | 影响 `AdminLayout` 整体，约 40 行样式 | 建议改：商家端已深色，不改则三端身份混乱 |
| P0-3 | 商品卡是否加角标（新品/热卖） | 需确认 `product` 接口是否返回可用标识（`isNew` / `sales` 阈值） | 无字段则不显示，不新增字段 |

### P1（可并行）

| 编号 | 问题 | 建议 |
| --- | --- | --- |
| P1-1 | `AdminDashboard.vue`（822 行）/ `MerchantCenter.vue`（804 行）是否按 tab 抽子组件 | 建议 B4 顺带抽取（每 tab 一组件，`v-show` 逻辑不动）；不做则维护成本持续上升 |
| P1-2 | `ProductDetail` 价格块底色（现状 `#fff1f2` 粉红） | 建议改 `#FFF1F0`（配合价格红语义）或 `primary-light-9`，二选一 |
| P1-3 | 「去结算」「提交订单」改 primary 后是否保留红色强调 | 建议不保留，避免与 danger 混淆 |
| P1-4 | 表格是否全部去斑马纹（D7） | 建议去，6 张表统一白底 + hover |
| P1-5 | 9 个运营 tab 与 15 个 AI 页是否统一 `NovaPageHeader` | 建议统一，`ai-head` 结构已接近，替换成本低 |

### P2（细节）

| 编号 | 问题 |
| --- | --- |
| P2-1 | 购物车/结算是否新增三步进度条（现无，属结构新增） |
| P2-2 | 商城首页横幅是否使用设计稿产品图（需图源；现为渐变 + 文字即可） |
| P2-3 | 是否需要暗色模式（本规范仅覆盖浅色） |
| P2-4 | 移动端是否在本次范围（已给断点，但现有页面未做移动适配） |

---

## 附录 A：设计稿 → 现有页面映射

| 设计稿 | 参考页面 | 采用程度 |
| --- | --- | --- |
| `mall-01-商城首页` | `/home` `Home.vue` | 部分：渐变横幅、标题层级、4 列栅格、卡片结构；**不采用**服务保障条、分类宫格 |
| `mall-02-商品分类` | `/products` `ProductList.vue` | 部分：筛选栏卡片化、排序按钮组、卡片结构；**不采用**左侧筛选面板 |
| `mall-03-商品详情` | `/products/:id` `ProductDetail.vue` | 部分：两栏比例、价格块、SKU 选中态、按钮层级；**不采用**倒计时、服务承诺行、猜你喜欢 |
| `mall-04-AI智能导购` | `/chat` `ChatView.vue` | 部分：会话项、气泡、推荐卡、快捷问题；**不采用**三栏与右侧条件面板 |
| `mall-05-购物车` | `/cart` `Cart.vue` | 部分：表头/行结构、结算栏；**不采用**步骤条、右侧摘要、搭配购买 |
| `mall-06-确认订单` | `/checkout` `Checkout.vue` | 部分：地址卡选中态、卡片间距；**不采用**支付方式、费用明细、优惠券、协议 |
| `mall-07-我的订单` | `/orders` `OrderList.vue` | 部分：订单卡结构、状态标签；**不采用**侧边导航、搜索框 |
| `mall-08-个人中心` | 无对应页 | **不实现**（无路由）。订单入口由 `/orders` 承担，个人信息在顶栏下拉 |
| `platform-01-数据看板` | `/admin?tab=stats` | 部分：统计卡结构、图表配色；**不采用**订单分布、待办、品类排行 |
| `platform-02-用户管理` | `/admin?tab=users` | 部分：筛选栏、表格密度、状态标签；**不采用**顶部统计卡与导出 |
| `platform-03-商家入驻审核` | `/admin?tab=applies` | 部分：表格与审核按钮层级；**不采用**双栏详情、资质缩略图 |
| `platform-04-商品审核` | `/admin?tab=products` | 部分：首列结构、状态标签；**不采用**展开审核面板、风险列 |
| `platform-05-分类与品牌` | 无对应页 | **不实现**（`menuConfig.js` 无此项，无接口） |
| `platform-06-订单监控` | `/admin?tab=orders` | 部分：筛选栏、表格、状态标签；**不采用**统计卡、异常浮层 |
| `platform-07-内容运营` | `/admin?tab=notices`（公告管理） | 部分：公告卡片样式；**不采用** Banner 管理、推荐位配置 |
| `platform-08-权限与系统设置` | `/admin?tab=logs`（仅表格密度） | 极少：仅借表格与标签表达；**不实现**权限矩阵 |
| `merchant-01-数据工作台` | `/merchant?tab=stats` / `shop` | 部分：统计卡、图表；**不采用**待办、热销榜（无接口） |
| `merchant-02-商品管理` | `/merchant?tab=products` | 部分：筛选、表格、状态标签；**不采用**状态计数、库存统计卡 |
| `merchant-03-发布商品` | `MerchantCenter` 内弹窗 | **不采用**独立四步页面（现为弹窗，保留） |
| `merchant-04-订单管理` | `/merchant?tab=orders` | 部分：表格、发货按钮；**不采用**状态 Tab 计数、批量发货 |
| `merchant-05-售后管理` | `/merchant?tab=aftersales` | 部分：卡片/表格结构、状态与操作；**不采用**右侧流程图、时效卡 |
| `merchant-06-营销中心` | 无对应页 | **不实现**（无菜单项、无接口） |
| `merchant-07-数据统计` | `/merchant?tab=stats` | 部分：统计卡、线图；**不采用**双轴、流量环形、用户画像 |
| `merchant-08-店铺设置` | `/merchant?tab=shop` | 部分：信息分区与表单样式；**不采用**左侧子导航、Logo 上传组件 |

**统计**：24 张设计稿中，19 张有对应页面可部分采用，5 张（`mall-08`、`platform-05`、`platform-07` 的 Banner 部分、`merchant-03` 独立页、`merchant-06`）在本项目无对应实现。

## 附录 B：可安全执行的 5 个动作

若只做五件事，按此顺序：

1. 建 `tokens.css` + `element-override.css`（消除 D1 双蓝，零逻辑风险）。
2. 四处 Logo 统一为「数码商城」（消除 D3）。
3. `Cart.vue:46`、`Checkout.vue:46` 的 `danger` 改 `primary`（消除 D2，交易链路语义修正）。
4. 三端页面底色统一 `#F5F7FA`，平台侧栏转深色（消除 D4、D5）。
5. 替换两条开发者文案 + 去掉 `🏪`（消除 D9、D10）。

以上五项均不涉及路由、接口、字段，可在一天内完成并独立验收。

---

*v2.0 依据实际代码基线（`router/index.js`、`menuConfig.js`、4 个 layout、12 个页面模板、`ai-admin.css`）重写。规范中的每一个色值、尺寸、页面均在现有代码中有对应落点；设计稿仅作视觉语言参考，采用与不采用逐项列于附录 A。*
