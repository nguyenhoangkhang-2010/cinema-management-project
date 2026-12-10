package com.example.project_web_cinema.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Gửi email qua SMTP bằng thư viện chuẩn của Java (không cần thêm dependency).
 * Hỗ trợ SSL ngầm định (cổng 465, ví dụ Gmail) và STARTTLS (cổng 587).
 * Chỉ bật khi đã cấu hình app.mail.host, app.mail.username, app.mail.password.
 * Thư được gửi ở luồng nền để không làm chậm thao tác của người dùng.
 */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final String host;
    private final int port;
    private final String username;
    private final String password;
    private final String from;
    private final String fromName;
    private final String baseUrl;
    private final ExecutorService sender = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "mail-sender");
        t.setDaemon(true);
        return t;
    });

    public MailService(@Value("${app.mail.host:}") String host,
            @Value("${app.mail.port:465}") int port,
            @Value("${app.mail.username:}") String username,
            @Value("${app.mail.password:}") String password,
            @Value("${app.mail.from:}") String from,
            @Value("${app.mail.from-name:Cinema All Star}") String fromName,
            @Value("${app.base-url:http://localhost:8083}") String baseUrl) {
        this.host = host == null ? "" : host.trim();
        this.port = port;
        this.username = username == null ? "" : username.trim();
        this.password = password == null ? "" : password;
        this.from = from == null || from.isBlank() ? this.username : from.trim();
        this.fromName = fromName;
        this.baseUrl = baseUrl == null ? "" : baseUrl.replaceAll("/+$", "");
    }

    public boolean isEnabled() {
        return !host.isEmpty() && !username.isEmpty() && !password.isEmpty() && from.contains("@");
    }

    /** Địa chỉ gốc của web, dùng để dựng đường dẫn trong thư. */
    public String getBaseUrl() {
        return baseUrl;
    }

    /** Gửi thư HTML ở luồng nền. Không làm gì nếu chưa cấu hình. */
    public void sendAsync(String to, String subject, String html) {
        if (!isEnabled() || to == null || !to.contains("@")) return;
        sender.submit(() -> {
            try {
                send(to, subject, html);
                log.info("MAIL: Đã gửi \"{}\"", subject);
            } catch (Exception e) {
                log.warn("MAIL: Gửi thư \"{}\" thất bại: {}", subject, e.getMessage());
            }
        });
    }

    private void send(String to, String subject, String html) throws IOException {
        Socket socket = port == 465
                ? SSLSocketFactory.getDefault().createSocket()
                : new Socket();
        socket.connect(new InetSocketAddress(host, port), 15_000);
        socket.setSoTimeout(20_000);
        try {
            Session s = new Session(socket);
            s.expect(220);
            s.cmd("EHLO cinema-all-star", 250);
            if (port != 465) {
                s.cmd("STARTTLS", 220);
                SSLSocket tls = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault())
                        .createSocket(socket, host, port, true);
                tls.startHandshake();
                socket = tls;
                s = new Session(tls);
                s.cmd("EHLO cinema-all-star", 250);
            }
            s.cmd("AUTH LOGIN", 334);
            s.cmd(b64(username), 334);
            s.cmd(b64(password), 235);
            s.cmd("MAIL FROM:<" + from + ">", 250);
            s.cmd("RCPT TO:<" + to + ">", 250);
            s.cmd("DATA", 354);
            s.raw(message(to, subject, html));
            s.cmd(".", 250);
            s.cmd("QUIT", 221);
        } finally {
            socket.close();
        }
    }

    private String message(String to, String subject, String html) {
        String body = Base64.getMimeEncoder(76, "\r\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(html.getBytes(StandardCharsets.UTF_8));
        return "From: " + encodeWord(fromName) + " <" + from + ">\r\n"
                + "To: <" + to + ">\r\n"
                + "Subject: " + encodeWord(subject) + "\r\n"
                + "Date: " + ZonedDateTime.now().format(DateTimeFormatter.RFC_1123_DATE_TIME) + "\r\n"
                + "Message-ID: <" + UUID.randomUUID() + "@" + from.substring(from.indexOf('@') + 1) + ">\r\n"
                + "MIME-Version: 1.0\r\n"
                + "Content-Type: text/html; charset=UTF-8\r\n"
                + "Content-Transfer-Encoding: base64\r\n\r\n"
                + body + "\r\n";
    }

    private static String encodeWord(String s) {
        return "=?UTF-8?B?" + b64(s) + "?=";
    }

    private static String b64(String s) {
        return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }

    /** Thoát ký tự HTML cho nội dung chèn vào thư. */
    public static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    /** Khung thư chung: tiêu đề, các đoạn nội dung (đã thoát HTML) và một nút. */
    public String layout(String heading, String bodyHtml, String buttonText, String buttonUrl) {
        return "<div style=\"font-family:Arial,sans-serif;max-width:560px;margin:0 auto;color:#1d1d1f\">"
                + "<p style=\"font-weight:bold;font-size:18px;margin:24px 0 8px\">Cinema All Star</p>"
                + "<h1 style=\"font-size:22px;margin:0 0 16px\">" + esc(heading) + "</h1>"
                + bodyHtml
                + (buttonUrl == null ? "" : "<p style=\"margin:24px 0\"><a href=\"" + esc(buttonUrl)
                        + "\" style=\"background:#c8323f;color:#fff;padding:12px 20px;border-radius:999px;text-decoration:none;font-weight:bold\">"
                        + esc(buttonText) + "</a></p>")
                + "<p style=\"color:#6e6e73;font-size:12px;margin-top:32px\">Thư tự động từ hệ thống đặt vé Cinema All Star. Vui lòng không trả lời thư này.</p>"
                + "</div>";
    }

    /** Một phiên SMTP: gửi lệnh và đọc phản hồi nhiều dòng. */
    private static final class Session {
        private final BufferedReader in;
        private final OutputStream out;

        Session(Socket socket) throws IOException {
            this.in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
            this.out = socket.getOutputStream();
        }

        void cmd(String line, int expected) throws IOException {
            raw(line + "\r\n");
            expect(expected);
        }

        void raw(String data) throws IOException {
            // Dòng bắt đầu bằng "." phải nhân đôi dấu chấm (SMTP dot-stuffing); base64 không có dấu chấm đầu dòng
            out.write(data.getBytes(StandardCharsets.UTF_8));
            out.flush();
        }

        void expect(int code) throws IOException {
            String line;
            do {
                line = in.readLine();
                if (line == null) throw new IOException("Máy chủ mail đóng kết nối");
            } while (line.length() > 3 && line.charAt(3) == '-');
            if (!line.startsWith(String.valueOf(code))) {
                // Không ghi lại nội dung lệnh (có thể là mật khẩu), chỉ ghi phản hồi của máy chủ
                throw new IOException("SMTP trả về: " + line);
            }
        }
    }
}
