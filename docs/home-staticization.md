# NovaCart 首页 FreeMarker 静态化

## 改造前

浏览器每次进入首页或切换商城/外卖时都会请求：

```text
GET /api/products?type=MALL|DELIVERY
GET /api/hot?type=MALL|DELIVERY
```

虽然商品查询已有 Spring Cache，但首次访问、缓存失效和多个实例仍会重复访问 MySQL。

## 改造后

```text
应用启动 / 低频定时任务
→ 一次查询在售商品
→ FreeMarker 生成 MALL + DELIVERY 静态 HTML
→ 原子替换 data/static/home-snapshot.html

浏览器进入首页
→ GET /api/home-snapshot
→ 直接读取 HTML 文件
→ 不再访问商品数据库
```

快照同时包含：

- 商城商品和热门外卖式排行。
- 外卖菜品和外卖热销排行。
- 商品卡片、缺货状态、价格、销量和图片。
- Base64 编码的商品数据岛，供详情页、购物车和立即购买复用。

## 缓存与刷新

| 配置 | 默认值 | 说明 |
|---|---:|---|
| `NOVACART_HOME_STATIC_ENABLED` | `true` | 是否启用静态首页 |
| `NOVACART_HOME_STATIC_PATH` | `data/static/home-snapshot.html` | 快照文件路径 |
| `NOVACART_HOME_STATIC_CACHE_SECONDS` | `60` | 浏览器缓存秒数 |
| `NOVACART_HOME_STATIC_REFRESH_MS` | `300000` | 后台重建间隔 |

生成时先写 `.tmp` 文件，再使用 `ATOMIC_MOVE` 替换正式文件，避免浏览器读到半份 HTML。

## 动态降级

- 输入关键词搜索时仍查询实时商品接口。
- 快照接口异常时前端回退到原来的实时查询接口，并通过浏览器控制台记录降级原因。
- 商品下单、库存扣减和支付仍走实时校验，不信任静态页面中的库存数字。

## 验证

```powershell
mvn test
```

重点测试：

- FreeMarker 快照同时包含商城和外卖两个数据区。
- 一次生成后连续读取三次静态文件，商品查询只执行一次。
- `/api/home-snapshot/status` 可查看快照代次和生成时间。
