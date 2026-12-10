package com.example.project_web_cinema.service;

import com.example.project_web_cinema.entity.pay.PhuongThucThanhToan;
import com.example.project_web_cinema.repository.PayRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PayRepository payRepository;

    @Transactional
    public void createPayment(Integer maDatVe, String paymentMethod, Double totalAmount) {
        PhuongThucThanhToan method = PhuongThucThanhToan.TienMat;
        if (paymentMethod != null && !paymentMethod.trim().isEmpty()) {
            try {
                method = PhuongThucThanhToan.valueOf(paymentMethod.trim());
            } catch (IllegalArgumentException e) {
                throw new RuntimeException("Phương thức thanh toán không hợp lệ!");
            }
        }
        // Ví MoMo/ZaloPay chưa tích hợp cổng thanh toán: khách quét mã VietQR (phương thức ChuyenKhoan) bằng app ví
        if (method != PhuongThucThanhToan.TienMat && method != PhuongThucThanhToan.ChuyenKhoan) {
            throw new RuntimeException("Phương thức thanh toán này chưa được hỗ trợ.");
        }
        // Giao dịch chờ xác nhận: hệ thống không tự biết tiền đã về, nhân viên xác nhận trong trang quản trị
        payRepository.insertPayment(maDatVe, method.name(), totalAmount, "DangXuLy");
    }
}