package com.example.project_web_cinema.controller.admin;

import com.example.project_web_cinema.service.admin.AdminPaymentService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/admin/payments")
public class AdminPaymentController {
    private final AdminPaymentService paymentService;
    private final com.example.project_web_cinema.service.admin.AdminService adminService;

    public AdminPaymentController(AdminPaymentService paymentService,
            com.example.project_web_cinema.service.admin.AdminService adminService) {
        this.paymentService = paymentService;
        this.adminService = adminService;
    }

    @GetMapping
    public String listPayments(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page, Model model) {
        model.addAttribute("payments", paymentService.getPayments(status,
                PageRequest.of(page - 1, 10, Sort.by(Sort.Direction.DESC, "ngayThanhToan"))));
        model.addAttribute("status", status);
        model.addAttribute("paymentSummary", adminService.getPaymentSummary());
        return "admin/payments";
    }

    @org.springframework.web.bind.annotation.PostMapping("/confirm/{id}")
    public String confirm(@org.springframework.web.bind.annotation.PathVariable Integer id,
            java.security.Principal principal,
            org.springframework.web.servlet.mvc.support.RedirectAttributes ra) {
        try {
            paymentService.confirm(id, principal != null ? principal.getName() : "admin");
            ra.addFlashAttribute("success", "Đã xác nhận nhận tiền giao dịch #" + id + ". Vé của khách đã có hiệu lực.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/payments?status=DangXuLy";
    }

    @org.springframework.web.bind.annotation.PostMapping("/cancel/{id}")
    public String cancel(@org.springframework.web.bind.annotation.PathVariable Integer id,
            java.security.Principal principal,
            org.springframework.web.servlet.mvc.support.RedirectAttributes ra) {
        var pay = paymentService.findPayment(id);
        if (pay != null && pay.getBookTickets() != null && "DangXuLy".equals(String.valueOf(pay.getTrangThai()))
                && paymentService.cancelPending(pay.getBookTickets().getMaDatVe(),
                        "Nhân viên " + (principal != null ? principal.getName() : "admin") + " hủy đơn chưa thanh toán")) {
            ra.addFlashAttribute("success", "Đã hủy đơn #" + pay.getBookTickets().getMaDatVe() + ", ghế đã mở bán lại.");
        } else {
            ra.addFlashAttribute("error", "Giao dịch #" + id + " không còn chờ xác nhận.");
        }
        return "redirect:/admin/payments?status=DangXuLy";
    }

    @org.springframework.web.bind.annotation.PostMapping("/refund/{id}")
    public String refund(@org.springframework.web.bind.annotation.PathVariable Integer id,
            java.security.Principal principal,
            org.springframework.web.servlet.mvc.support.RedirectAttributes ra) {
        try {
            paymentService.refund(id, principal != null ? principal.getName() : "admin");
            ra.addFlashAttribute("success", "Đã hoàn tiền giao dịch #" + id + ". Đơn đã hủy và ghế đã mở bán lại.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/payments";
    }
}