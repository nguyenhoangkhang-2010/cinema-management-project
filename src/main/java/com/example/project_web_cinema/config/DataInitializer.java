package com.example.project_web_cinema.config;

import com.example.project_web_cinema.entity.account.Account;
import com.example.project_web_cinema.entity.account.LoaiTaiKhoan;
import com.example.project_web_cinema.entity.account.TrangThaiTaiKhoan;
import com.example.project_web_cinema.entity.account.VaiTro;
import com.example.project_web_cinema.repository.AccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * Khởi tạo tài khoản admin gốc.
 * Cấu hình trong application.properties (không commit file này):
 *   app.admin.email=admin@gmail.com
 *   app.admin.password=...   (bỏ trống thì hệ thống tự sinh mật khẩu ngẫu nhiên khi tạo mới)
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.email:admin@gmail.com}")
    private String adminEmail;

    @Value("${app.admin.password:}")
    private String adminPassword;

    public DataInitializer(AccountRepository accountRepository, PasswordEncoder passwordEncoder) {
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        accountRepository.findByEmail(adminEmail).ifPresentOrElse(
                admin -> {
                    // Mật khẩu đang lưu dạng chữ thường (chưa băm BCrypt) -> băm lại để không lưu plaintext
                    String stored = admin.getMatKhau();
                    if (stored != null && !stored.startsWith("$2")) {
                        String raw = !adminPassword.isBlank() ? adminPassword : stored;
                        admin.setMatKhau(passwordEncoder.encode(raw));
                        admin.setVaiTro(VaiTro.Admin);
                        admin.setTrangThai(TrangThaiTaiKhoan.HoatDong);
                        accountRepository.save(admin);
                        log.info("DATA INITIALIZER: Đã băm BCrypt mật khẩu của tài khoản admin {}", adminEmail);
                    }
                },
                () -> {
                    boolean generated = adminPassword.isBlank();
                    String raw = generated ? randomPassword() : adminPassword;

                    Account newAdmin = Account.builder()
                            .hoTen("Tổng Quản Trị Hệ Thống")
                            .ngaySinh(java.time.LocalDate.of(2005, 5, 15))
                            .email(adminEmail)
                            .matKhau(passwordEncoder.encode(raw))
                            .capDo(3)
                            .vaiTro(VaiTro.Admin)
                            .loaiTaiKhoan(LoaiTaiKhoan.VIP_Pro)
                            .trangThai(TrangThaiTaiKhoan.HoatDong)
                            .build();
                    accountRepository.save(newAdmin);

                    if (generated) {
                        log.warn("====== ĐÃ TẠO TÀI KHOẢN ADMIN {} VỚI MẬT KHẨU TẠM: {} ======", adminEmail, raw);
                        log.warn("Hãy đổi mật khẩu này, hoặc đặt app.admin.password trong application.properties.");
                    } else {
                        log.info("====== ĐÃ TẠO TÀI KHOẢN ADMIN {} (mật khẩu lấy từ app.admin.password) ======", adminEmail);
                    }
                });
    }

    private static String randomPassword() {
        byte[] bytes = new byte[12];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
