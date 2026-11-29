package com.novacart.mall.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.novacart.mall.entity.Product;
import freemarker.template.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HomeStaticPageServiceTest {
    @TempDir
    Path tempDirectory;

    @Test
    void generatesFreemarkerSnapshotOnceAndServesItWithoutAnotherDatabaseQuery() throws Exception {
        ProductService productService = mock(ProductService.class);
        when(productService.listAllActive()).thenReturn(List.of(
                product(1L, "测试商城商品", "MALL", 10),
                product(2L, "测试外卖菜品", "DELIVERY", 20)
        ));

        Configuration configuration = new Configuration(Configuration.VERSION_2_3_32);
        configuration.setClassLoaderForTemplateLoading(getClass().getClassLoader(), "templates");
        configuration.setDefaultEncoding(StandardCharsets.UTF_8.name());

        Path output = tempDirectory.resolve("home-snapshot.html");
        HomeStaticPageService service = new HomeStaticPageService(
                productService,
                configuration,
                new ObjectMapper().findAndRegisterModules(),
                true,
                output.toString(),
                60
        );

        service.rebuild();
        String html = new String(service.readSnapshot().content(), StandardCharsets.UTF_8);
        service.readSnapshot();
        service.readSnapshot();

        assertTrue(html.contains("data-snapshot-type=\"MALL\""));
        assertTrue(html.contains("data-snapshot-type=\"DELIVERY\""));
        assertTrue(html.contains("测试商城商品"));
        assertTrue(html.contains("测试外卖菜品"));
        verify(productService, times(1)).listAllActive();
    }

    private Product product(Long id, String name, String bizType, int sales) {
        Product product = new Product();
        product.setId(id);
        product.setName(name);
        product.setCategory("测试");
        product.setBizType(bizType);
        product.setPrice(new BigDecimal("9.90"));
        product.setStock(10);
        product.setSales(sales);
        product.setDescription("用于测试 FreeMarker 静态首页");
        product.setImageUrl("");
        return product;
    }
}
