package com.example.promptengineering.service;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;

@Slf4j
@Service
public class JsBundleService {

    public record BundleSnapshot(byte[] bundle, String version) {}

    private final ResourcePatternResolver resourceLoader;

    @Getter
    private final boolean cacheEnabled;

    private volatile BundleSnapshot cachedSnapshot;

    public JsBundleService(
            ResourcePatternResolver resourceLoader,
            @Value("${spring.freemarker.cache:true}") boolean cacheEnabled)
            throws IOException, NoSuchAlgorithmException {
        this.resourceLoader = resourceLoader;
        this.cacheEnabled = cacheEnabled;
        this.cachedSnapshot = buildBundle();

        log.info("JS bundle initialized: {} bytes, version={}, cacheEnabled={}",
                cachedSnapshot.bundle().length, cachedSnapshot.version(), cacheEnabled);
    }

    public BundleSnapshot getSnapshot() {
        if (cacheEnabled) {
            return cachedSnapshot;
        }
        try {
            BundleSnapshot fresh = buildBundle();
            BundleSnapshot prev = this.cachedSnapshot;
            if (prev == null || !fresh.version().equals(prev.version())) {
                log.info("JS bundle reloaded: {} bytes, version={}",
                        fresh.bundle().length, fresh.version());
            }
            this.cachedSnapshot = fresh;
            return fresh;
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to reload JS bundle", e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    public byte[] getBundle() {
        return getSnapshot().bundle();
    }

    public String getVersion() {
        return getSnapshot().version();
    }

    public String url() {
        return "/js/bundle-" + getSnapshot().version() + ".js";
    }

    private BundleSnapshot buildBundle() throws IOException, NoSuchAlgorithmException {
        Resource[] resources = resourceLoader.getResources(resolvePattern());
        Arrays.sort(resources, Comparator.comparing(r -> {
            try { return r.getURL().toString(); } catch (IOException e) { return ""; }
        }));

        var out = new ByteArrayOutputStream();
        for (Resource r : resources) {
            try (InputStream in = r.getInputStream()) {
                in.transferTo(out);
            }
            out.write("\n;\n".getBytes(StandardCharsets.UTF_8));
        }
        byte[] bytes = out.toByteArray();

        MessageDigest md = MessageDigest.getInstance("SHA-256");
        String hash = HexFormat.of().formatHex(md.digest(bytes)).substring(0, 12);

        return new BundleSnapshot(bytes, hash);
    }

    private String resolvePattern() {
        if (!cacheEnabled) {
            Path devDir = Path.of("src/main/resources/static/js").toAbsolutePath();
            if (Files.isDirectory(devDir)) {
                return devDir.toUri() + "**/*.js";
            }
        }
        return "classpath:static/js/**/*.js";
    }
}