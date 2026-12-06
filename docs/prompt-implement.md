# UI 改造实施提示词（新对话框用）

> 用途：开新对话时，把「一」整段贴进去即可。之后每批用「二」换批次号，「三」是纠偏话术。
> 设计依据：`docs/design.md`（v2.0，709 行）。设计稿：`docs/design-refs/`（24 张，仅视觉参考）。

---

## 一、开新对话的第一段（整段复制）

你是前端工程师，接手「数码商城」项目的 UI 改造。**设计规范已定稿，你的职责是按规范实施，不是重新设计。**

### 开工前必读（新对话没有上文，这三步不能跳）

1. 读 `docs/design.md` 全文。这是唯一设计依据，尤其第 4 章 Token、第 7 章 Element Plus 映射、第 9 章批次与验收、附录 A 设计稿采用范围。
2. 浏览 `docs/design-refs/` 下 24 张设计稿，但**只能按附录 A 的「采用程度」列执行**，标「不采用」的一律不做。
3. 技术栈：Vue 3.4 + Element Plus 2.7 + Vite 5 + ECharts 6，代码根目录 `code/frontend/`。

### 本轮范围：只做 B0 基础层

新增 `src/styles/tokens.css`、`src/styles/element-override.css`、`src/styles/base.css`，并调整 `src/main.js` 的引入顺序。**本批不改任何页面文件。**

### 硬约束（优先级高于一切）

- 品牌名统一「数码商城」，全文禁止出现 NOVA。
- 规范里的取值必须来自代码中**已有**的值：主色 `#2563EB`、深色侧栏 `#1E293B`、页面底色 `#F5F7FA`、价格与危险红 `#DC2626`。不得引入新色值。
- 不新增路由、菜单项、字段、接口调用、表单校验。
- 不引入新 UI 库、图标库、字体；图标统一用已全局注册的 `@element-plus/icons-vue`。
- 不改任何 `<script>` 逻辑（`git diff` 中 script 段必须 0 行），只动样式与引入顺序。
- 页面组件内禁止新增硬编码色值（含 rgb/rgba），一律走 CSS 变量。
- 规范与现有代码冲突时**停下来报告冲突点**，不要自行假设后继续。

### 已定的待确认项（照此执行，不要重新问）

- P0-1：商城顶栏**不加**搜索输入框。
- P0-2：平台后台侧栏改深色 `#1E293B`（属 B1，本批不动）。
- P0-3：商品卡**不加**角标。
- P1-2：商品详情价格块底色改 `#FFF1F0`。
- P1-3：去结算/提交订单改 primary，不保留红色强调。

### 执行方式

**先只做方案，不写文件。** 回述三点等我确认：

1. B0 要建哪几个文件，每个文件里放哪些内容（按 design.md 的章节号引用）。
2. `main.js` 的引入顺序怎么排，为什么。
3. 你认为 B0 会牵动哪些现有样式（如 `ai-admin.css` 里的变量是否需要归并），有无覆盖失效风险。

确认后再写文件。完成后执行验收并贴结果：

- `grep -r "#409EFF" src/` 结果 = 0
- `grep -rn "#[0-9a-fA-F]\{6\}" src/styles/tokens.css | wc -l` 有值，其余样式文件不带硬编码
- `git status --short` 贴给我，确认只有 B0 相关文件
- 逐条说明 `el-tag`、`el-pagination`、`el-dialog`、`el-select` 下拉在覆盖后是否正常（这三类最容易错位）
- `npm run dev` 启动后三端各开一页自查

---

## 二、后续每批的开场话术（换批次号即可）

> 继续按 `docs/design.md` 实施 **B1 外壳与品牌**。本批只改 `MainLayout.vue`、`AdminLayout.vue`、`MerchantLayout.vue`、`Login.vue`、`App.vue`。
> 不改路由结构、不改 `<script>`、不改 `menuConfig.js` 的菜单项本身。
> 先列出每个文件要改的具体行段与对应规范章节，等我确认后再动手。
> 完成后按 9.2 六条验收逐项贴结果，并附 `git status --short`。

批次对照（详见 design.md 9.1）：

| 批次 | 范围 | 主要文件 |
| --- | --- | --- |
| B0 | token + EP 覆盖 | 新增 `tokens.css`、`element-override.css`、`base.css`；`main.js` |
| B1 | 外壳与品牌 | 三套 Layout、`Login`、`App.vue` |
| B2 | 商城高频 | `Home`、`ProductList`、`ProductDetail`、`ChatView`、`NovaProductCard` |
| B3 | 交易链路 | `Cart`、`Checkout`、`OrderList`、`OrderDetail`、`AfterSaleList`、`ComplaintList`（含 D2 按钮语义修正） |
| B4 | 后台双端 | `AdminDashboard`、`MerchantCenter`（两个 800+ 行单文件，可顺带按 tab 抽组件） |
| B5 | 收尾 | `ai-admin.css` + 15 个 AI 页 |

---

## 三、跑偏时的纠偏话术（三句，按需挑）

- 范围扩大时：
  > 停。你改了规范范围外的文件。回滚这些改动，只保留 B{n} 列出的文件，然后说明为什么会越界。
- 开始「优化」逻辑时：
  > 不要动 `<script>`。本次只做视觉层，逻辑改动一律不在范围内。把已改的逻辑回滚。
- 开始新增功能/页面时：
  > 该功能在现有代码中不存在，附录 A 已标注不实现。不要新增路由、菜单、字段或接口，只做样式。

---

## 四、验收自检清单（每批都过一遍）

1. DevTools 全局搜 `#409EFF` = 0。
2. 该批改动文件内 `grep "#[0-9a-fA-F]\{6\}"` 仅命中 `tokens.css`。
3. 1440×900 与 1920×1080 下无横向滚动条。
4. 空态 / 加载 / 错误三态可见。
5. 与对应设计稿并排比对，差异逐条记录。
6. `git diff` 中 `<script>` 段 = 0 行。
