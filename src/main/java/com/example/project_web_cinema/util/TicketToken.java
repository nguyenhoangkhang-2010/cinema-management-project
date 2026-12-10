package com.example.project_web_cinema.util;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Mã vé in trong QR: "AS{maDatVe}.{chữ ký}". Chữ ký là HMAC-SHA256 của mã đơn với khóa bí mật
 * (app.ticket.secret), nên không thể tự tạo mã cho một đơn khác bằng cách đổi số.
 * QR chứa đường dẫn tới trang soát vé của nhân viên, nơi chữ ký được kiểm tra lại.
 */
@Component("ticketToken")
public class TicketToken {

    private static final Pattern FORMAT = Pattern.compile("^AS(\\d{1,10})\\.([0-9a-f]{20})$");
    private final byte[] key;

    public TicketToken(@Value("${app.ticket.secret:}") String secret) {
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException("Thiếu app.ticket.secret (ít nhất 32 ký tự) để ký mã QR trên vé");
        }
        this.key = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String sign(Integer maDatVe) {
        return "AS" + maDatVe + "." + signature(maDatVe);
    }

    /** Trả về mã đơn nếu mã vé đúng định dạng và đúng chữ ký, ngược lại null. */
    public Integer verify(String token) {
        if (token == null) return null;
        Matcher m = FORMAT.matcher(token.trim());
        if (!m.matches()) return null;
        int id;
        try { id = Integer.parseInt(m.group(1)); } catch (NumberFormatException e) { return null; }
        byte[] expected = signature(id).getBytes(StandardCharsets.US_ASCII);
        byte[] given = m.group(2).getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(expected, given) ? id : null;
    }

    /** Đường dẫn tuyệt đối tới trang soát vé, dùng làm nội dung QR. */
    public String verifyUrl(Integer maDatVe) {
        return ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/admin/tickets/verify").queryParam("t", sign(maDatVe)).toUriString();
    }

    private String signature(int maDatVe) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            byte[] h = mac.doFinal(("DATVE:" + maDatVe).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(h, 0, 10);
        } catch (Exception e) {
            throw new IllegalStateException("Không ký được mã vé", e);
        }
    }
}
