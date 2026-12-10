package com.example.project_web_cinema.dto;

// Một dòng lịch sử đặt vé (truy vấn native trong TicketRepository)
public interface BookingHistoryProjection {
    Integer getMaDatVe();

    String getNgayDat();

    String getNgayDatIso();

    Double getTongTien();

    String getTrangThai();

    String getGhiChu();

    Integer getMaPhim();

    String getTenPhim();

    String getPoster();

    Integer getThoiLuong();

    String getDoTuoi();

    String getTenRap();

    String getDiaChiRap();

    String getTenPhong();

    String getGioBatDau();

    String getNgayChieu();

    String getSuatChieuIso();

    String getDanhSachGhe();

    Integer getSoVe();

    String getTenKhuyenMai();

    Double getPhanTramGiam();

    Integer getMaThanhToan();

    String getPhuongThuc();

    String getTrangThaiThanhToan();

    String getNgayThanhToan();

    String getNgayCheckIn();

    String getHoTen();

    String getEmail();
}
