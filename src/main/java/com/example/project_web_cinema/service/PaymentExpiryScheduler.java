package com.example.project_web_cinema.service;

import com.example.project_web_cinema.repository.BookingRepository;
import com.example.project_web_cinema.service.admin.AdminPaymentService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Mỗi phút hủy các đơn chưa trả tiền đã quá hạn để mở bán lại ghế:
 * chuyển khoản quá thời gian giữ ghế, hoặc đơn trả tại quầy khi sắp tới giờ chiếu.
 */
@Component
@RequiredArgsConstructor
public class PaymentExpiryScheduler {

    private static final Logger log = LoggerFactory.getLogger(PaymentExpiryScheduler.class);

    private final BookingRepository bookingRepository;
    private final AdminPaymentService adminPaymentService;
    private final BankTransferService bankTransferService;

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    public void cancelExpired() {
        for (Integer id : bookingRepository.findExpiredPending(
                bankTransferService.getHoldMinutes(), bankTransferService.getCounterCutoffMinutes())) {
            try {
                if (adminPaymentService.cancelPending(id, "Tự hủy vì quá hạn thanh toán")) {
                    log.info("PAYMENT: Đã hủy đơn #{} quá hạn thanh toán, ghế được mở bán lại", id);
                }
            } catch (Exception e) {
                log.warn("PAYMENT: Không hủy được đơn #{}: {}", id, e.getMessage());
            }
        }
    }
}
