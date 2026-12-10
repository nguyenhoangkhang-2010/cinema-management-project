package com.example.project_web_cinema.controller;

import com.example.project_web_cinema.service.UserPaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
@RequiredArgsConstructor
public class UserPaymentController {

    private final UserPaymentService userPaymentService;
    private final com.example.project_web_cinema.service.BankTransferService bankTransferService;

    @PostMapping("/payment/process")
    public String processPayment(@RequestParam Integer showtimeId, @RequestParam List<Integer> seats,
            Authentication authentication) {
        try {
            // Tổng tiền được tính lại ở server, không nhận từ client
            Integer orderId = userPaymentService.processBooking(authentication.getName(), showtimeId, seats);
            return "redirect:/payment/success?orderId=" + orderId;
        } catch (Exception e) {
            return "redirect:/?error=PaymentFailed";
        }
    }

    @GetMapping("/payment/success")
    public String paymentSuccess(@RequestParam Integer orderId, Authentication authentication, Model model) {
        // Chỉ chủ đơn mới xem được trang này (trang có QR vé): đổi số trên URL không xem được đơn của người khác
        var booking = userPaymentService.getOwnBooking(orderId, authentication != null ? authentication.getName() : null);
        if (booking.isEmpty()) {
            return "redirect:/?error=OrderNotFound";
        }
        var t = booking.get();
        // Đơn chuyển khoản chưa trả: quay lại trang mã VietQR
        if ("ChoThanhToan".equals(t.getTrangThai()) && "ChuyenKhoan".equals(t.getPhuongThuc())) {
            return "redirect:/payment/transfer/" + orderId;
        }
        model.addAttribute("orderId", orderId);
        model.addAttribute("booking", t);
        model.addAttribute("cutoffMinutes", bankTransferService.getCounterCutoffMinutes());
        return "user/payment-success";
    }

    @GetMapping("/user/history")
    public String bookingHistory(Authentication authentication, Model model) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return "redirect:/login"; // Bắt buộc đăng nhập
        }
        try {
            model.addAttribute("history", userPaymentService.getHistory(authentication.getName()));
        } catch (Exception e) {
            // Không nuốt lỗi thành "chưa có đơn": trang hiện thông báo lỗi tải dữ liệu riêng
            model.addAttribute("history", java.util.Collections.emptyList());
            model.addAttribute("historyError", true);
        }
        return "user/history";
    }
}