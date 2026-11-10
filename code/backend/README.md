# Digital Mall 后端脚手架（Spring Boot 3 + MyBatis-Plus + Redis + JWT）

基于大模型导购的数码电商平台 · 后端工程

## 技术栈
- JDK 17+（本机 Java 20 已验证）· Spring Boot 3.2.5 · MyBatis-Plus 3.5.5
- MySQL（digital_mall 库，见《数码电商平台-数据库建表SQL.sql》）· Redis
- JWT（jjwt 0.12）· BCrypt 密码加密

## 目录结构
```
backend/
└── src/main/java/com/digitalmall/
    ├── DigitalMallApplication.java  启动类
    ├── common/     统一返回 Result、分页 PageResult、业务异常、全局异常处理
    ├── config/     Web配置（拦截器/CORS）、MyBatis-Plus分页插件
    ├── security/   JWT工具、登录拦截器、@RequireRole注解、用户上下文
    ├── controller/ 14 个 Controller（用户端 / 商家端 / 平台管理 / AI 管理端）
    ├── service/    业务接口与实现（含订单/支付/检索/评测/AI 配置与工具）
    ├── mapper/     MyBatis-Plus Mapper
    ├── entity/     实体（26 张表对应）
    ├── dto/ vo/    请求对象与返回对象
    └── task/       定时任务（目前为订单超时自动关单）
```

## 运行步骤
1. 启动 MySQL：执行建表脚本《数码电商平台-数据库建表SQL.sql》（注意替换管理员密码为 BCrypt 密文）
2. 启动 Redis
3. 修改 `src/main/resources/application.yml` 中的数据库账号密码
4. 启动：`mvn spring-boot:run`（或用 IDEA 打开运行）
5. 验证：`POST http://localhost:8080/api/auth/register` → `POST /api/auth/login` 获取 Token

## 模块完成情况
- ✅ 基础设施：统一返回、全局异常、JWT 登录鉴权、`@RequireRole` 角色权限、CORS、分页插件、操作日志
- ✅ 认证闭环：注册 / 登录 / 当前用户 / 改密，联通数据库与 Redis（Redis 不可用返回 503，不误判为未登录）
- ✅ 交易闭环：购物车 → 下单（原子扣库存防超卖）→ 支付（条件更新防重复支付）→ 发货 → 收货 → 评价 → 售后；**待付款超 30 分钟由定时任务自动关闭并回补库存**
- ✅ 商品、商家、平台管理端接口
- ✅ 大模型导购：意图识别（LLM + 本地兜底）、向量/本地双通路召回（品类与预算硬约束、无匹配即弃答）、SSE 流式生成、离线检索评测
- ✅ AI 管理端：知识库观测、运行记录、提示词与模型参数热更新、Function Tool 注册表与调试台
- ✅ 测试：27 个单测（不依赖 MySQL/Redis）+ 3 个需要 MySQL 的集成测试

> 早期版本的本文件把业务模块标为「待开发骨架」，实际早已填完，已按现状更正。

## 开发顺序建议
认证 → 商品 → 购物车 → 订单 → 支付 → 评价 → 售后 → 商家 → 管理员 → **大模型导购**（SSE 流式 + 向量检索）→ 检索评测 → 超时关单 —— 全部完成
