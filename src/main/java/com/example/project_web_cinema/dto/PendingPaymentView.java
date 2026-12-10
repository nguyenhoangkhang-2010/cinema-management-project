package com.example.project_web_cinema.dto;

// Tình trạng thanh toán của một đơn (truy vấn native trong BookingRepository)
public interface PendingPaymentView {
    Integer getMaDatVe();

    String getEmail();

    Double getTongTien();

    String getTrangThai();

    Integer getMaThanhToan();

    String getPhuongThuc();

    String getTrangThaiThanhToan();

    // Số giây còn lại trước khi đơn chưa trả tiền bị hủy (âm: đã quá hạn); null nếu không áp dụng
    Long getGiayConLai();

    String getHanThanhToan();
}
