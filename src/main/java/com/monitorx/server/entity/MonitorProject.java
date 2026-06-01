package com.monitorx.server.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * 监控项目 JPA 实体，对应表 {@code monitor_project}。
 * 按 apikey 汇总项目名称、上报条数与最后上报时间。
 */
@Getter
@Setter
@Entity
@Table(name = "monitor_project")
public class MonitorProject {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 128)
    private String apikey;

    @Column(length = 255)
    private String name;

    @Column(name = "report_count", nullable = false)
    private Long reportCount = 0L;

    @Column(name = "last_report_at")
    private Instant lastReportAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** 首次入库时设置 createdAt、updatedAt */
    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }

    /** 更新时刷新 updatedAt */
    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }
}
