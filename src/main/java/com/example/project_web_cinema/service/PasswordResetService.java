package com.example.project_web_cinema.service;

import com.example.project_web_cinema.entity.account.Account;
import com.example.project_web_cinema.entity.account.PasswordResetToken;
import com.example.project_web_cinema.repository.AccountRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

/**
 * Quên mật khẩu: gửi đường dẫn có mã ngẫu nhiên qua email, hiệu lực 30 phút, dùng một lần.
 * Không tiết lộ email có tồn tại hay không; mỗi tài khoản chỉ được yêu cầu lại sau 2 phút.
 */
@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final int VALID_MINUTES = 30;
    private static final int RESEND_SECONDS = 120;
    public static final int MIN_LENGTH = 6;

    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final MailService mailService;
    private final SecureRandom random = new SecureRandom();

    @PersistenceContext
    private EntityManager em;

    public boolean isAvailable() {
        return mailService.isEnabled();
    }

    @Transactional
    public void request(String email) {
        if (!mailService.isEnabled() || email == null) return;
        Account acc = accountRepository.findByEmail(email.trim()).orElse(null);
        if (acc == null) return;
        Object recent = em.createNativeQuery("SELECT COUNT(*) FROM DATLAIMATKHAU WHERE MaTaiKhoan = ? AND NgayTao > NOW() - INTERVAL "
                        + RESEND_SECONDS + " SECOND").setParameter(1, acc.getMaTaiKhoan()).getSingleResult();
        if (((Number) recent).intValue() > 0) return;

        byte[] raw = new byte[32];
        random.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);

        PasswordResetToken t = new PasswordResetToken();
        t.setAccount(acc);
        t.setMaBam(hash(token));
        t.setNgayTao(LocalDateTime.now());
        t.setHetHan(LocalDateTime.now().plusMinutes(VALID_MINUTES));
        em.persist(t);

        String link = mailService.getBaseUrl() + "/reset-password?token=" + token;
        mailService.sendAsync(acc.getEmail(), "Đặt lại mật khẩu Cinema All Star",
                mailService.layout("Đặt lại mật khẩu",
                        "<p>Chào " + MailService.esc(acc.getHoTen()) + ", bạn (hoặc ai đó) vừa yêu cầu đặt lại mật khẩu.</p>"
                                + "<p>Đường dẫn có hiệu lực trong " + VALID_MINUTES + " phút và chỉ dùng được một lần. "
                                + "Nếu không phải bạn yêu cầu, hãy bỏ qua thư này, mật khẩu vẫn giữ nguyên.</p>",
                        "Đặt mật khẩu mới", link));
    }

    /** Mã còn hiệu lực hay không. */
    public boolean isValid(String token) {
        return find(token) != null;
    }

    @Transactional
    public void reset(String token, String newPassword) {
        PasswordResetToken t = find(token);
        if (t == null) throw new RuntimeException("Đường dẫn đã hết hạn hoặc đã được dùng. Hãy yêu cầu đặt lại mật khẩu lần nữa.");
        if (newPassword == null || newPassword.length() < MIN_LENGTH)
            throw new RuntimeException("Mật khẩu mới cần ít nhất " + MIN_LENGTH + " ký tự.");
        Account acc = t.getAccount();
        acc.setMatKhau(passwordEncoder.encode(newPassword));
        accountRepository.save(acc);
        // Vô hiệu hoá mọi mã còn lại của tài khoản này
        em.createNativeQuery("UPDATE DATLAIMATKHAU SET NgaySuDung = NOW() WHERE MaTaiKhoan = ? AND NgaySuDung IS NULL")
                .setParameter(1, acc.getMaTaiKhoan()).executeUpdate();
    }

    private PasswordResetToken find(String token) {
        if (token == null || token.length() < 20 || token.length() > 100) return null;
        List<PasswordResetToken> rows = em.createQuery(
                        "SELECT t FROM PasswordResetToken t JOIN FETCH t.account WHERE t.maBam = :h AND t.ngaySuDung IS NULL AND t.hetHan > :now",
                        PasswordResetToken.class)
                .setParameter("h", hash(token)).setParameter("now", LocalDateTime.now()).getResultList();
        return rows.isEmpty() ? null : rows.get(0);
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
