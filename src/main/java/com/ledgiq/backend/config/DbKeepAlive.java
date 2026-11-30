/*
 * Copyright (c) 2026 IANEL Technologies. All rights reserved.
 * Designed and developed by IANEL Technologies.
 */
package com.ledgiq.backend.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Two background jobs that keep the app and its database awake:
 * <ul>
 *   <li>a plain "SELECT 1" every few minutes (default 5) so the pooled database connections stay open;</li>
 *   <li>a call to the app's own public health address (default every 10 minutes) so a host that puts idle apps to
 *   sleep (Render's free plan sleeps after 15 minutes without incoming requests) sees traffic and keeps it running.
 *   The address is app.keep-awake.url, by default Render's RENDER_EXTERNAL_URL; empty = this job does nothing.</li>
 * </ul>
 * Each run is logged at INFO so it can be seen in the logs. Turn both off with app.db.keep-alive.enabled=false.
 */
@Slf4j
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.db.keep-alive.enabled", havingValue = "true", matchIfMissing = true)
public class DbKeepAlive {

    private final JdbcTemplate jdbc;
    private final String selfUrl;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public DbKeepAlive(JdbcTemplate jdbc, @Value("${app.keep-awake.url:}") String baseUrl) {
        this.jdbc = jdbc;
        String base = baseUrl == null ? "" : baseUrl.trim().replaceAll("/+$", "");
        this.selfUrl = base.isEmpty() ? null : base + "/actuator/health";
        if (selfUrl == null) log.info("Keep-awake: no public address (app.keep-awake.url / RENDER_EXTERNAL_URL), only the database is pinged");
        else log.info("Keep-awake: pinging {} on a schedule", selfUrl);
    }

    @Scheduled(fixedDelayString = "${app.db.keep-alive.interval:PT5M}", initialDelayString = "${app.db.keep-alive.initial-delay:PT1M}")
    public void ping() {
        long start = System.nanoTime();
        try {
            jdbc.queryForObject("SELECT 1", Integer.class);
            log.info("DB keep-alive ok in {} ms", (System.nanoTime() - start) / 1_000_000);
        } catch (Exception e) {
            log.warn("DB keep-alive failed: {}", e.getMessage());
        }
    }

    @Scheduled(fixedDelayString = "${app.keep-awake.interval:PT10M}", initialDelayString = "${app.db.keep-alive.initial-delay:PT1M}")
    public void keepAwake() {
        if (selfUrl == null) return;
        long start = System.nanoTime();
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(selfUrl)).timeout(Duration.ofSeconds(30)).GET().build();
            int status = http.send(req, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status < 400) log.info("Keep-awake ping {} in {} ms", status, (System.nanoTime() - start) / 1_000_000);
            else log.warn("Keep-awake ping answered {}", status);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.warn("Keep-awake ping failed: {}", e.getMessage());
        }
    }
}
