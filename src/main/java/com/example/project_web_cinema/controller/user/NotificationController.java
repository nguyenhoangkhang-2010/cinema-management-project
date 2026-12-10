package com.example.project_web_cinema.controller.user;

import com.example.project_web_cinema.entity.notification.Notification;
import com.example.project_web_cinema.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Thông báo trong tài khoản: chuông trên thanh điều hướng và trang danh sách. Chỉ đọc được thông báo của chính mình. */
@Controller
@RequiredArgsConstructor
public class NotificationController {

    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    private final NotificationService notificationService;

    // Biểu tượng theo loại thông báo (dùng chung cho trang danh sách và chuông)
    private static final Map<String, String> ICONS = Map.of(
            "DatVe", "bi-ticket-perforated", "ThanhToan", "bi-check2-circle", "Huy", "bi-x-circle",
            "HoanTien", "bi-arrow-counterclockwise", "SoatVe", "bi-door-open",
            "HangThanhVien", "bi-award", "NhacLich", "bi-alarm");

    @GetMapping("/notifications")
    public String page(@RequestParam(defaultValue = "1") int page, Authentication auth, Model model) {
        Page<Notification> list = notificationService.list(auth.getName(), page - 1, 20);
        model.addAttribute("items", list.getContent().stream().map(NotificationController::toView).toList());
        model.addAttribute("page", list);
        model.addAttribute("unread", notificationService.countUnread(auth.getName()));
        return "user/notifications";
    }

    /** Dữ liệu cho chuông: số chưa đọc và vài thông báo mới nhất. */
    @GetMapping("/api/notifications")
    @ResponseBody
    public Map<String, Object> latest(Authentication auth) {
        List<Map<String, Object>> items = notificationService.list(auth.getName(), 0, 6)
                .getContent().stream().map(NotificationController::toView).toList();
        return Map.of("unread", notificationService.countUnread(auth.getName()), "items", items);
    }

    /** Mở một thông báo: đánh dấu đã đọc rồi chuyển tới trang liên quan. */
    @GetMapping("/notifications/{id}/open")
    public String open(@PathVariable Integer id, Authentication auth) {
        String link = notificationService.open(id, auth.getName());
        // Chỉ chuyển tới đường dẫn nội bộ
        return "redirect:" + (link != null && link.startsWith("/") && !link.startsWith("//") ? link : "/notifications");
    }

    @PostMapping("/notifications/read-all")
    public String readAll(Authentication auth) {
        notificationService.markAllRead(auth.getName());
        return "redirect:/notifications";
    }

    private static Map<String, Object> toView(Notification n) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", n.getMaThongBao());
        m.put("type", n.getLoai());
        m.put("icon", ICONS.getOrDefault(n.getLoai(), "bi-bell"));
        m.put("title", n.getTieuDe());
        m.put("body", n.getNoiDung());
        m.put("read", n.isDaDoc());
        m.put("ago", ago(n.getNgayTao()));
        m.put("time", n.getNgayTao().format(FULL));
        m.put("iso", n.getNgayTao().toString());
        return m;
    }

    private static String ago(LocalDateTime t) {
        long min = Duration.between(t, LocalDateTime.now()).toMinutes();
        if (min < 1) return "Vừa xong";
        if (min < 60) return min + " phút trước";
        if (min < 24 * 60) return (min / 60) + " giờ trước";
        if (min < 7 * 24 * 60) return (min / 1440) + " ngày trước";
        return t.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }
}
