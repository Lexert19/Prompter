package com.example.promptengineering.controller;

import com.example.promptengineering.service.JsBundleService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Controller
@RequiredArgsConstructor
public class JsBundleController {

    private final JsBundleService bundleService;

    @GetMapping("/js/bundle-{version}.js")
    public ResponseEntity<byte[]> bundle(@PathVariable String version) {
        JsBundleService.BundleSnapshot snapshot = bundleService.getSnapshot();
        if (!version.equals(snapshot.version())) {
            return ResponseEntity.notFound().build();
        }

        ResponseEntity.BodyBuilder response = ResponseEntity.ok()
                .contentType(new MediaType("text", "javascript", StandardCharsets.UTF_8));

        if (bundleService.isCacheEnabled()) {
            response
                    .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                    .eTag("\"" + snapshot.version() + "\"");
        } else {
            response.cacheControl(CacheControl.noStore());
        }

        return response.body(snapshot.bundle());
    }
}