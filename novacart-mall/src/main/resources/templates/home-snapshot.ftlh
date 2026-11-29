<#ftl output_format="HTML">
<#macro productImage product>
    <#local image = product.imageUrl!"" />
    <#if !image?has_content>
        <#switch product.name>
            <#case "降噪蓝牙耳机 AirLite"><#local image = "https://images.unsplash.com/photo-1505740420928-5e560c06d30e?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "柔光阅读台灯"><#local image = "https://images.unsplash.com/photo-1507473885765-e6ed057f782c?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "山野香薰蜡烛"><#local image = "https://images.unsplash.com/photo-1603006905003-be475563bc59?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "城市通勤双肩包"><#local image = "https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "磁吸无线充电器"><#local image = "https://images.unsplash.com/photo-1587033411391-5d9e51cce126?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "宿舍迷你加湿器"><#local image = "https://images.unsplash.com/photo-1585771724684-38269d6639fd?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "轻量运动水杯"><#local image = "https://images.unsplash.com/photo-1602143407151-7111542de6e8?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "机械键盘 K67"><#local image = "https://images.unsplash.com/photo-1587829741301-dc798b83add3?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "桌面理线收纳盒"><#local image = "https://images.unsplash.com/photo-1494438639946-1ebd1d20bf85?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "城市雨伞"><#local image = "https://images.unsplash.com/photo-1535916707207-35f97e715e1c?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "轻薄移动电源"><#local image = "https://images.unsplash.com/photo-1583863788434-e58a36330cf0?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "舒适颈枕"><#local image = "https://images.unsplash.com/photo-1584100936595-c0654b55a2e2?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "招牌山城小面"><#local image = "https://images.unsplash.com/photo-1569718212165-3a8278d5f624?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "藤椒鸡腿饭"><#local image = "https://images.unsplash.com/photo-1547592180-85f173990554?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "清爽番茄肥牛汤"><#local image = "https://images.unsplash.com/photo-1547592166-23ac45744acd?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "酸辣土豆丝盖饭"><#local image = "https://images.unsplash.com/photo-1512058564366-18510be2db19?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "重庆毛血旺"><#local image = "https://images.unsplash.com/photo-1563245372-f21724e3856d?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "低温鸡胸沙拉"><#local image = "https://images.unsplash.com/photo-1540420773420-3366772f4999?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "牛油果鸡蛋卷"><#local image = "https://images.unsplash.com/photo-1626700051175-6818013e1d4f?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "南瓜浓汤"><#local image = "https://images.unsplash.com/photo-1476718406336-bb5a9690ee2a?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "桂花酒酿小圆子"><#local image = "https://images.unsplash.com/photo-1551024506-0bccd828d307?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "生椰拿铁"><#local image = "https://images.unsplash.com/photo-1461023058943-07fcbe16d735?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "轻乳酪蛋糕"><#local image = "https://images.unsplash.com/photo-1578985545062-69928b1d9587?auto=format&fit=crop&w=900&q=80"><#break>
            <#case "炭火烤鸡腿"><#local image = "https://images.unsplash.com/photo-1532550907401-a500c9a57435?auto=format&fit=crop&w=900&q=80"><#break>
            <#default><#local image = "https://images.unsplash.com/photo-1523275335684-37898b6baf30?auto=format&fit=crop&w=900&q=80">
        </#switch>
    </#if>
    <img src="${image}" alt="${product.name}" loading="lazy">
</#macro>

<#macro hotList products>
    <#list products as product>
        <article class="hot-item" data-product="${product.id}">
            <span class="hot-rank">${product?index + 1}</span>
            <div class="hot-art"><@productImage product=product /></div>
            <b>${product.name}</b>
            <small>月售 ${product.sales!0}</small>
        </article>
    </#list>
</#macro>

<#macro productCard product>
    <article class="product-card">
        <div class="product-art ${product.bizType!""}" data-product="${product.id}">
            <@productImage product=product />
        </div>
        <div class="product-body">
            <span class="product-category">${(product.category!"")}</span>
            <h3>${product.name}</h3>
            <p class="product-desc">${(product.description!"")}</p>
            <div class="product-bottom">
                <span class="price">¥${product.price?string("0.00")}</span>
                <span class="sales">月售 ${product.sales!0}</span>
            </div>
            <div class="product-actions">
                <#if (product.stock!0) <= 0>
                    <button class="sold-out" disabled>缺货中</button>
                <#elseif product.bizType == "DELIVERY">
                    <button class="buy-action" data-buy="${product.id}">立即购买</button>
                <#else>
                    <button class="cart-action" data-cart="${product.id}">加入购物车</button>
                    <button class="buy-action" data-buy="${product.id}">立即购买</button>
                </#if>
            </div>
        </div>
    </article>
</#macro>

<#macro catalogBlock type products hot>
    <section data-snapshot-type="${type}">
        <div data-snapshot-hot><@hotList products=hot /></div>
        <div data-snapshot-products><#list products as product><@productCard product=product /></#list></div>
    </section>
</#macro>

<!-- FreeMarker snapshot generated at ${generatedAt}; no database query is performed while serving this file. -->
<div id="homeSnapshotRoot" data-snapshot-base64="${snapshotBase64}">
    <@catalogBlock type="MALL" products=mallProducts hot=mallHot />
    <@catalogBlock type="DELIVERY" products=deliveryProducts hot=deliveryHot />
</div>
