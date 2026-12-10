package com.example.project_web_cinema.controller.api;

import com.example.project_web_cinema.service.BankWebhookService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Nhận biến động số dư từ dịch vụ đọc giao dịch ngân hàng (định dạng của SePay).
 * Dịch vụ gửi header "Authorization: Apikey {khoá}". Chỉ bật khi đã cấu hình app.payment.webhook-key.
 */
@RestController
@RequiredArgsConstructor
public class BankWebhookController {

    private final BankWebhookService bankWebhookService;

    @PostMapping("/api/payments/bank-webhook")
    public ResponseEntity<Map<String, Object>> receive(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody(required = false) Map<String, Object> body) {
        if (!bankWebhookService.isEnabled()) return ResponseEntity.notFound().build();
        if (!bankWebhookService.authorized(authorization)) return ResponseEntity.status(401).body(Map.of("success", false));
        // Luôn trả 200 sau khi xác thực, để dịch vụ không gửi lại giao dịch đã xử lý hoặc không liên quan
        return ResponseEntity.ok(Map.of("success", true, "result", bankWebhookService.handle(body)));
    }
}
