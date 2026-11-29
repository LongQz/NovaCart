# Changelog

## v2.0.0 - 2026-11-28

### Added

- Redis Lua 多商品库存预扣、数据库乐观锁和唯一约束兜底。
- RabbitMQ 延迟关单、支付回调幂等和库存回补。
- Spring AI `AiSafetyGuard`：Prompt Injection、跨用户访问、限流、脱敏和审计。
- AI 工具参数边界、服务端 `ToolContext` 用户身份和不可信 RAG 内容过滤。
- 可拖动智能选购面板，打开位置跟随小活物当前位置。
- AI 失效 Token 自动清理前端登录状态并提示重新登录。
- FreeMarker 预生成商城与外卖首页静态快照，首页读取文件而不访问商品数据库。

### Changed

- AI 模块异常与商城异常处理器分离，稳定返回 400/401/403/429。
- README 增加并发测试、AI 安全和版本演进说明。

## v1.0.0

- 完成商城、闪购外卖、购物车、订单、支付、配送、评价和客服业务。
- 独立 mall/delivery/admin 模块，引入 Spring AI、商品 RAG 和工具调用。
