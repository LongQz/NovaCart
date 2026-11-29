package com.novacart.mall.controller;

import com.novacart.mall.service.HomeStaticPageService;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/**
 * 只读取预生成文件的首页快照接口，不直接访问商品数据库。
 */
@RestController
@RequestMapping("/api/home-snapshot")
public class HomeSnapshotController {
    private final HomeStaticPageService homeStaticPageService;

    public HomeSnapshotController(HomeStaticPageService homeStaticPageService) {
        this.homeStaticPageService = homeStaticPageService;
    }

    @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<byte[]> snapshot() {
        HomeStaticPageService.SnapshotFile snapshot = homeStaticPageService.readSnapshot();
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(
                        Duration.ofSeconds(homeStaticPageService.cacheSeconds())
                ).cachePublic())
                .header("X-NovaCart-Snapshot-Generation", String.valueOf(snapshot.generation()))
                .contentType(new MediaType(MediaType.TEXT_HTML, java.nio.charset.StandardCharsets.UTF_8))
                .body(snapshot.content());
    }

    @GetMapping("/status")
    public HomeStaticPageService.SnapshotStatus status() {
        return homeStaticPageService.status();
    }
}
