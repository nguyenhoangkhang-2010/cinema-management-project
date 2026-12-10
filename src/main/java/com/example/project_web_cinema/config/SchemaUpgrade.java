package com.example.project_web_cinema.config;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Nâng cấp schema mà Hibernate (ddl-auto=update) không tự làm được:
 * mở rộng cột ENUM VaiTro của TAIKHOAN để có vai trò NhanVien (nhân viên soát vé).
 * Chỉ thêm giá trị, giữ nguyên dữ liệu, NULL/NOT NULL và giá trị mặc định của cột.
 */
@Component
@Order(0)
public class SchemaUpgrade implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaUpgrade.class);

    @PersistenceContext
    private EntityManager em;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<?> rows = em.createNativeQuery("SELECT COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT FROM information_schema.COLUMNS "
                + "WHERE TABLE_SCHEMA = DATABASE() AND LOWER(TABLE_NAME) = 'taikhoan' AND COLUMN_NAME = 'VaiTro'").getResultList();
        if (rows.isEmpty()) return;
        Object[] r = (Object[]) rows.get(0);
        String type = String.valueOf(r[0]);
        if (!type.toLowerCase().startsWith("enum(") || type.contains("'NhanVien'")) return;
        String nullable = "YES".equals(String.valueOf(r[1])) ? "NULL" : "NOT NULL";
        String def = r[2] == null ? "" : " DEFAULT '" + String.valueOf(r[2]).replace("'", "") + "'";
        String newType = type.substring(0, type.length() - 1) + ",'NhanVien')";
        em.createNativeQuery("ALTER TABLE TAIKHOAN MODIFY VaiTro " + newType + " " + nullable + def).executeUpdate();
        log.info("SCHEMA: Cột TAIKHOAN.VaiTro mở rộng thành {}", newType);
    }
}
