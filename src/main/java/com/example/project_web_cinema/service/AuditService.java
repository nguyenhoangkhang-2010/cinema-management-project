package com.example.project_web_cinema.service;

import com.example.project_web_cinema.entity.audit.AuditLog;
import com.example.project_web_cinema.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;

/** Ghi nhật ký thao tác quản trị. Ghi cùng giao dịch với thao tác, nên thao tác lỗi thì không có dòng nhật ký. */
@Service
@RequiredArgsConstructor
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);
    public static final String SYSTEM = "Hệ thống";

    /** Tên hiển thị của từng mã hành động. */
    public static final Map<String, String> LABELS = Map.ofEntries(
            Map.entry("XAC_NHAN_TIEN", "Xác nhận nhận tiền"),
            Map.entry("HOAN_TIEN", "Hoàn tiền"),
            Map.entry("HUY_DON", "Hủy đơn chưa thanh toán"),
            Map.entry("SOAT_VE", "Soát vé"),
            Map.entry("DOI_VAI_TRO", "Đổi vai trò"),
            Map.entry("KHOA_TAI_KHOAN", "Khóa tài khoản"),
            Map.entry("MO_KHOA_TAI_KHOAN", "Mở khóa tài khoản"),
            Map.entry("THEM_SUAT", "Thêm suất chiếu"),
            Map.entry("SUA_SUAT", "Sửa suất chiếu"),
            Map.entry("XOA_SUAT", "Xóa suất chiếu"),
            Map.entry("THEM_SUAT_HANG_LOAT", "Tạo suất hàng loạt"));

    private final AuditLogRepository repository;

    /** Người thực hiện lấy từ phiên đăng nhập hiện tại (không có phiên: "Hệ thống"). */
    public void log(String action, String target, String detail) {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        String actor = a != null && a.isAuthenticated() && !"anonymousUser".equals(a.getName()) ? a.getName() : SYSTEM;
        logAs(actor, action, target, detail);
    }

    public void logAs(String actor, String action, String target, String detail) {
        try {
            AuditLog l = new AuditLog();
            l.setThoiGian(LocalDateTime.now());
            l.setNguoiThucHien(cut(actor == null ? SYSTEM : actor, 100));
            l.setHanhDong(action);
            l.setDoiTuong(cut(target, 100));
            l.setChiTiet(cut(detail, 500));
            repository.save(l);
        } catch (RuntimeException e) {
            // Không để lỗi ghi nhật ký chặn thao tác chính
            log.warn("AUDIT: Không ghi được nhật ký {} {}: {}", action, target, e.getMessage());
        }
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
