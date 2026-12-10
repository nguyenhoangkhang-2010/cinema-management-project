package com.example.project_web_cinema.controller.admin;

import com.example.project_web_cinema.dto.BookingHistoryProjection;
import com.example.project_web_cinema.repository.TicketRepository;
import com.example.project_web_cinema.util.TicketToken;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;

/**
 * Soát vé tại rạp: nhân viên quét QR trên vé (QR mở đúng trang này) hoặc nhập mã vé.
 * Mã được kiểm tra chữ ký; vé chỉ được cho vào một lần và chỉ khi đơn đã thanh toán.
 */
@Controller
@RequestMapping("/admin/tickets")
@RequiredArgsConstructor
public class AdminTicketController {

    private final TicketToken ticketToken;
    private final TicketRepository ticketRepository;
    private final com.example.project_web_cinema.service.admin.AdminPaymentService adminPaymentService;
    private final com.example.project_web_cinema.service.NotificationService notificationService;
    private final com.example.project_web_cinema.service.AuditService audit;

    @GetMapping("/verify")
    public String verify(@RequestParam(name = "t", required = false) String token, Model model) {
        model.addAttribute("token", token);
        if (token == null || token.isBlank()) {
            return "admin/ticket-verify";
        }
        Integer id = ticketToken.verify(token);
        if (id == null) {
            model.addAttribute("result", "invalid");
            return "admin/ticket-verify";
        }
        BookingHistoryProjection b = ticketRepository.findBookingDetailById(id).orElse(null);
        if (b == null) {
            model.addAttribute("result", "missing");
            return "admin/ticket-verify";
        }
        model.addAttribute("b", b);
        String st = b.getTrangThai();
        if ("Huy".equals(st)) model.addAttribute("result", "cancelled");
        else if (b.getNgayCheckIn() != null) model.addAttribute("result", "used");
        else if ("DaThanhToan".equals(st)) model.addAttribute("result", "ok");
        else model.addAttribute("result", "unpaid");
        return "admin/ticket-verify";
    }

    @PostMapping("/confirm-paid")
    public String confirmPaid(@RequestParam("t") String token, java.security.Principal principal, RedirectAttributes ra) {
        Integer id = ticketToken.verify(token);
        if (id == null) {
            ra.addFlashAttribute("error", "Mã vé không hợp lệ.");
        } else {
            try {
                adminPaymentService.confirmByBooking(id, principal != null ? principal.getName() : "admin");
                ra.addFlashAttribute("success", "Đã xác nhận thu tiền đơn #" + id + ". Có thể cho khách vào rạp.");
            } catch (Exception e) {
                ra.addFlashAttribute("error", e.getMessage());
            }
        }
        return "redirect:/admin/tickets/verify?t=" + UriUtils.encodeQueryParam(token.trim(), StandardCharsets.UTF_8);
    }

    @PostMapping("/checkin")
    public String checkIn(@RequestParam("t") String token, RedirectAttributes ra) {
        Integer id = ticketToken.verify(token);
        if (id == null) {
            ra.addFlashAttribute("error", "Mã vé không hợp lệ.");
        } else if (ticketRepository.checkIn(id) == 1) {
            ra.addFlashAttribute("success", "Đã soát vé đơn #" + id + ". Mời khách vào phòng chiếu.");
            audit.log("SOAT_VE", "Đơn #" + id, null);
            notificationService.notifyBookingOwner(id, "SoatVe", "Đã soát vé đơn #" + id,
                    "Vé đã được dùng để vào phòng chiếu. Chúc bạn xem phim vui vẻ.", "/user/history");
        } else {
            ra.addFlashAttribute("error", "Không soát được vé: đơn chưa thanh toán, đã hủy hoặc đã vào rạp trước đó.");
        }
        return "redirect:/admin/tickets/verify?t=" + UriUtils.encodeQueryParam(token.trim(), StandardCharsets.UTF_8);
    }
}
