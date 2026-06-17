package com.monitorx.server.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * 监控上报 JPA 实体，对应表 {@code monitor_report}。
 * 存储单次前端/SDK 上报的扁平字段及 ext、breadcrumbs、完整 payload 的 JSON 列。
 */
@Getter
@Setter
@Entity
@Table(name = "monitor_report", indexes = {
        @Index(name = "idx_apikey_type_ts", columnList = "apikey,type,ts"),
        @Index(name = "idx_ts", columnList = "ts")
})
public class MonitorReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 128)
    private String apikey;

    @Column(nullable = false, length = 64)
    private String type;

    @Column(length = 128)
    private String category;

    @Column(length = 64)
    private String status;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String message;

    @Lob
    @Column(columnDefinition = "MEDIUMTEXT")
    private String stack;

    @Column(name = "file_name", length = 512)
    private String fileName;

    @Column(name = "line_num")
    private Integer lineNum;

    @Column(name = "column_num")
    private Integer columnNum;

    @Column(length = 2048)
    private String url;

    @Column(name = "user_agent", length = 1024)
    private String userAgent;

    @Column(name = "user_id", length = 128)
    private String userId;

    @Column(name = "page_url", length = 2048)
    private String pageUrl;

    @Column(name = "record_screen_id", length = 128)
    private String recordScreenId;

    @Column(name = "error_uid", length = 128)
    private String errorUid;

    @Column(name = "ext_json", columnDefinition = "json")
    private String extJson;

    @Column(name = "breadcrumbs_json", columnDefinition = "json")
    private String breadcrumbsJson;

    @Column(name = "data_json", nullable = false, columnDefinition = "LONGTEXT")
    private String dataJson;

    /** 客户端上报时间戳（毫秒） */
    @Column(name = "ts", nullable = false)
    private Long ts;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** 首次入库：填充 createdAt/updatedAt，缺省 ts 用当前时间 */
    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
        if (ts == null) ts = System.currentTimeMillis();
    }

    /** 更新时刷新 updatedAt */
    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }
}
