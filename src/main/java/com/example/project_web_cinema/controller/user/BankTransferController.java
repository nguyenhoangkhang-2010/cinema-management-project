package com.example.project_web_cinema.controller.user;

import com.example.project_web_cinema.dto.PendingPaymentView;
import com.example.project_web_cinema.repository.BookingRepository;
import com.example.project_web_cinema.service.BankTransferService;
import com.example.project_web_cinema.service.UserPaymentService;
import com.example.project_web_cinema.service.admin.AdminPaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Map;
import java.util.Optional;

/**
 * Thanh toán chuyển khoản bằng mã VietQR. Mọi đường dẫn chỉ phục vụ chủ đơn.
 * Trang tự hỏi trạng thái mỗi vài giây; khi nhân viên xác nhận đã nhận tiền thì chuyển sang vé.
 */
@Controller
@RequiredArgsConstructor
public class BankTransferController {

    private final BookingRepository bookingRepository;
    private final BankTransferService bankTransferService;
    private final UserPaymentService userPaymentService;
    private final AdminPaymentService adminPaymentService;

    private Optional<PendingPaymentView> ownState(Integer id, Authentication auth) {
        if (id == null || auth == null) return Optional.empty();
        return bookingRepository.findPaymentState(id, bankTransferService.getHoldMinutes(),
                        bankTransferService.getCounterCutoffMinutes())
                .filter(s -> auth.getName().equalsIgnoreCase(s.getEmail()));
    }

    @GetMapping("/payment/transfer/{id}")
    public String transfer(@PathVariable Integer id, Authentication auth, Model model) {
        PendingPaymentView s = ownState(id, auth).orElse(null);
        if (s == null) return "redirect:/?error=OrderNotFound";
        if ("DaThanhToan".equals(s.getTrangThai())) return "redirect:/payment/success?orderId=" + id;
        if (!"ChuyenKhoan".equals(s.getPhuongThuc())) return "redirect:/payment/success?orderId=" + id;

        model.addAttribute("state", s);
        model.addAttribute("booking", userPaymentService.getOwnBooking(id, auth.getName()).orElse(null));
        model.addAttribute("bank", bankTransferService);
        String note = bankTransferService.transferNote(id);
        model.addAttribute("note", note);
        long amount = Math.round(s.getTongTien() == null ? 0 : s.getTongTien());
        model.addAttribute("amount", amount);
        if ("ChoThanhToan".equals(s.getTrangThai()) && bankTransferService.isEnabled()) {
            model.addAttribute("qrPayload", bankTransferService.vietQrPayload(amount, note));
        }
        return "user/transfer";
    }

    @GetMapping("/payment/status/{id}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> status(@PathVariable Integer id, Authentication auth) {
        return ownState(id, auth)
                .map(s -> ResponseEntity.ok(Map.<String, Object>of(
                        "status", s.getTrangThai(),
                        "secondsLeft", s.getGiayConLai() == null ? 0L : s.getGiayConLai())))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/payment/cancel/{id}")
    public String cancel(@PathVariable Integer id, Authentication auth, RedirectAttributes ra) {
        PendingPaymentView s = ownState(id, auth).orElse(null);
        if (s == null) return "redirect:/?error=OrderNotFound";
        if (adminPaymentService.cancelPending(id, "Khách hủy đơn chưa thanh toán")) {
            ra.addFlashAttribute("success", "Đã hủy đơn #" + id + ". Ghế đã được mở bán lại.");
        } else {
            ra.addFlashAttribute("error", "Đơn #" + id + " không còn chờ thanh toán nên không hủy được.");
        }
        return "redirect:/user/history";
    }
}
