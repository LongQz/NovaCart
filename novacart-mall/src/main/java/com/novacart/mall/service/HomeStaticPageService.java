package com.novacart.mall.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.novacart.mall.entity.Product;
import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 使用 FreeMarker 预生成商城首页静态快照。
 *
 * <p>首页、商城/外卖切换和热销榜只读取生成后的 HTML 文件；商品关键词搜索仍使用
 * 实时接口。快照在应用启动时生成，并按低频定时任务刷新，避免每次页面访问都查库。</p>
 */
@Service
public class HomeStaticPageService {
    private static final Logger LOGGER = LoggerFactory.getLogger(HomeStaticPageService.class);
    private static final int HOT_LIMIT = 6;

    private final ProductService productService;
    private final Configuration freeMarkerConfiguration;
    private final ObjectMapper objectMapper;
    private final Path outputFile;
    private final int cacheSeconds;
    private final boolean enabled;
    private final AtomicLong generationCount = new AtomicLong();
    private final Object generationMonitor = new Object();

    private volatile Instant lastGeneratedAt;

    public HomeStaticPageService(
            ProductService productService,
            Configuration freeMarkerConfiguration,
            ObjectMapper objectMapper,
            @Value("${novacart.home-static.enabled:true}") boolean enabled,
            @Value("${novacart.home-static.path:data/static/home-snapshot.html}") String outputPath,
            @Value("${novacart.home-static.cache-seconds:60}") int cacheSeconds
    ) {
        this.productService = productService;
        this.freeMarkerConfiguration = freeMarkerConfiguration;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.outputFile = Path.of(outputPath).toAbsolutePath().normalize();
        this.cacheSeconds = Math.max(0, cacheSeconds);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void generateOnStartup() {
        if (enabled) {
            rebuild();
        }
    }

    @Scheduled(
            initialDelayString = "${novacart.home-static.refresh-ms:300000}",
            fixedDelayString = "${novacart.home-static.refresh-ms:300000}"
    )
    public void refreshPeriodically() {
        if (enabled) {
            rebuild();
        }
    }

    /**
     * 从数据库读取一次完整商品目录，生成同时包含商城与外卖的静态 HTML。
     */
    public synchronized void rebuild() {
        if (!enabled) {
            return;
        }
        synchronized (generationMonitor) {
            try {
                List<Product> activeProducts = productService.listAllActive();
                List<Product> mallProducts = productsOfType(activeProducts, "MALL");
                List<Product> deliveryProducts = productsOfType(activeProducts, "DELIVERY");
                List<Product> mallHot = hotProducts(mallProducts);
                List<Product> deliveryHot = hotProducts(deliveryProducts);

                Map<String, Object> catalogs = new LinkedHashMap<>();
                catalogs.put("MALL", Map.of("products", mallProducts, "hot", mallHot));
                catalogs.put("DELIVERY", Map.of("products", deliveryProducts, "hot", deliveryHot));

                String snapshotBase64 = Base64.getEncoder().encodeToString(
                        objectMapper.writeValueAsBytes(catalogs)
                );
                Template template = freeMarkerConfiguration.getTemplate("home-snapshot.ftlh");
                Map<String, Object> model = new LinkedHashMap<>();
                model.put("mallProducts", mallProducts);
                model.put("deliveryProducts", deliveryProducts);
                model.put("mallHot", mallHot);
                model.put("deliveryHot", deliveryHot);
                model.put("snapshotBase64", snapshotBase64);
                model.put("generatedAt", Instant.now().toString());

                StringWriter writer = new StringWriter();
                template.process(model, writer);
                writeAtomically(writer.toString());
                lastGeneratedAt = Instant.now();
                long count = generationCount.incrementAndGet();
                LOGGER.info(
                        "home_snapshot_generated path={} products={} generation={}",
                        outputFile,
                        activeProducts.size(),
                        count
                );
            } catch (IOException | TemplateException | RuntimeException exception) {
                LOGGER.error("home_snapshot_generation_failed path={}", outputFile, exception);
                throw new IllegalStateException("首页静态快照生成失败", exception);
            }
        }
    }

    /**
     * 读取静态文件。文件缺失时只触发一次重建，正常访问不会进入商品查询。
     */
    public SnapshotFile readSnapshot() {
        if (!Files.isRegularFile(outputFile)) {
            rebuild();
        }
        try {
            return new SnapshotFile(
                    Files.readAllBytes(outputFile),
                    generationCount.get(),
                    lastGeneratedAt
            );
        } catch (IOException exception) {
            throw new IllegalStateException("读取首页静态快照失败", exception);
        }
    }

    public SnapshotStatus status() {
        return new SnapshotStatus(
                enabled,
                Files.isRegularFile(outputFile),
                outputFile.toString(),
                generationCount.get(),
                lastGeneratedAt,
                cacheSeconds
        );
    }

    public int cacheSeconds() {
        return cacheSeconds;
    }

    private List<Product> productsOfType(List<Product> products, String type) {
        return products.stream()
                .filter(product -> type.equals(product.getBizType()))
                .sorted(Comparator.comparing(Product::getId).reversed())
                .toList();
    }

    private List<Product> hotProducts(List<Product> products) {
        return products.stream()
                .sorted(Comparator.comparing(
                        Product::getSales,
                        Comparator.nullsLast(Comparator.reverseOrder())
                ))
                .limit(HOT_LIMIT)
                .toList();
    }

    private void writeAtomically(String html) throws IOException {
        Path parent = outputFile.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path temporary = outputFile.resolveSibling(outputFile.getFileName() + ".tmp");
        Files.writeString(
                temporary,
                html,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE
        );
        try {
            Files.move(
                    temporary,
                    outputFile,
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE
            );
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(temporary, outputFile, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public record SnapshotFile(byte[] content, long generation, Instant generatedAt) {
    }

    public record SnapshotStatus(
            boolean enabled,
            boolean available,
            String path,
            long generation,
            Instant generatedAt,
            int cacheSeconds
    ) {
    }
}
