package com.example.project_web_cinema.dto.user;

import lombok.Data;

@Data
public class TicketHistoryDTO {
    private Integer maDatVe;
    private String ngayDat;
    private String ngayDatIso;
    private Double tongTien;
    private String trangThai;
    private String ghiChu;
    private Integer maPhim;
    private String tenPhim;
    private String poster;
    private Integer thoiLuong;
    private String doTuoi;
    private String tenRap;
    private String diaChiRap;
    private String tenPhong;
    private String gioBatDau;
    private String ngayChieu;
    private String suatChieuIso;
    private String danhSachGhe;
    private Integer soVe;
    private String tenKhuyenMai;
    private Double phanTramGiam;
    private Integer maThanhToan;
    private String phuongThuc;
    private String trangThaiThanhToan;
    private String ngayThanhToan;
    // Thời điểm soát vé tại rạp (null: chưa vào rạp)
    private String ngayCheckIn;
    // Mã vé đã ký, in trong QR
    private String qrToken;
    private String qrUrl;
}
