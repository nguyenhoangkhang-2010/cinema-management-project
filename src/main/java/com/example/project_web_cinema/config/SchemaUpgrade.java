package com.example.project_web_cinema.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Nâng cấp dữ liệu cũ cho các cột mới (chạy mỗi lần khởi động, an toàn khi chạy lại):
 * - Cột TrangThai của THANHTOAN nếu đang là kiểu ENUM của MySQL thì đổi sang VARCHAR
 *   để nhận thêm trạng thái HoanTien.
 * - Gán giá trị mặc định cho các cột trạng thái mới trên dữ liệu đã có.
 */
@Component
@Order(0)
public class SchemaUpgrade implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaUpgrade.class);
    private final JdbcTemplate jdbc;

    public SchemaUpgrade(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(String... args) {
        try {
            String type = jdbc.queryForObject(
                    "SELECT DATA_TYPE FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() "
                            + "AND TABLE_NAME = 'THANHTOAN' AND COLUMN_NAME = 'TrangThai'", String.class);
            if ("enum".equalsIgnoreCase(type)) {
                jdbc.execute("ALTER TABLE THANHTOAN MODIFY TrangThai VARCHAR(20) DEFAULT 'DangXuLy'");
                log.info("SCHEMA: Đã đổi THANHTOAN.TrangThai sang VARCHAR(20)");
            }
        } catch (Exception e) {
            log.warn("SCHEMA: Không kiểm tra được THANHTOAN.TrangThai: {}", e.getMessage());
        }
        // TrangThai của DATVE: ENUM cũ có thể thiếu giá trị 'Huy' dùng khi hoàn tiền
        try {
            String colType = jdbc.queryForObject(
                    "SELECT COLUMN_TYPE FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() "
                            + "AND TABLE_NAME = 'DATVE' AND COLUMN_NAME = 'TrangThai'", String.class);
            if (colType != null && colType.toLowerCase().startsWith("enum")) {
                jdbc.execute("ALTER TABLE DATVE MODIFY TrangThai VARCHAR(20) DEFAULT 'ChoThanhToan'");
                log.info("SCHEMA: Đã đổi DATVE.TrangThai từ {} sang VARCHAR(20)", colType);
            }
        } catch (Exception e) {
            log.warn("SCHEMA: Không kiểm tra được DATVE.TrangThai: {}", e.getMessage());
        }
        // GhiChu của DATVE phải cho phép NULL: các luồng đặt vé chèn đơn mà không có ghi chú
        try {
            String nullable = jdbc.queryForObject(
                    "SELECT IS_NULLABLE FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() "
                            + "AND TABLE_NAME = 'DATVE' AND COLUMN_NAME = 'GhiChu'", String.class);
            if ("NO".equalsIgnoreCase(nullable)) {
                jdbc.execute("ALTER TABLE DATVE MODIFY GhiChu TEXT NULL");
                log.info("SCHEMA: Đã cho phép DATVE.GhiChu nhận NULL");
            }
        } catch (Exception e) {
            log.warn("SCHEMA: Không kiểm tra được DATVE.GhiChu: {}", e.getMessage());
        }
        backfill("UPDATE RAPPHIM SET TrangThai = 'HoatDong' WHERE TrangThai IS NULL");
        backfill("UPDATE PHONGCHIEU SET TrangThai = 'HoatDong' WHERE TrangThai IS NULL");
        backfill("UPDATE PHONGCHIEU SET LoaiPhong = '2D' WHERE LoaiPhong IS NULL");
        backfill("UPDATE GHE SET TrangThai = 'HoatDong' WHERE TrangThai IS NULL");
    }

    private void backfill(String sql) {
        try {
            int n = jdbc.update(sql);
            if (n > 0) log.info("SCHEMA: {} dòng ({})", n, sql);
        } catch (Exception e) {
            log.warn("SCHEMA: Bỏ qua '{}': {}", sql, e.getMessage());
        }
    }
}
