package com.example.project_web_cinema.entity.notification;

import com.example.project_web_cinema.entity.account.Account;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Thông báo gửi tới một tài khoản (đơn đặt vé, thanh toán, soát vé...). */
@Entity
@Table(name = "THONGBAO", indexes = @Index(name = "idx_thongbao_tk", columnList = "MaTaiKhoan, NgayTao"))
@Getter
@Setter
@NoArgsConstructor
public class Notification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "MaThongBao")
    private Integer maThongBao;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "MaTaiKhoan", nullable = false)
    private Account account;

    // Nhóm thông báo, quyết định biểu tượng: DatVe, ThanhToan, Huy, HoanTien, SoatVe
    @Column(name = "Loai", nullable = false, length = 20)
    private String loai;

    @Column(name = "TieuDe", nullable = false, length = 150)
    private String tieuDe;

    @Column(name = "NoiDung", length = 500)
    private String noiDung;

    // Đường dẫn nội bộ (bắt đầu bằng "/") mở ra khi bấm vào thông báo
    @Column(name = "DuongDan", length = 255)
    private String duongDan;

    @Column(name = "NgayTao", nullable = false)
    private LocalDateTime ngayTao;

    @Column(name = "DaDoc", nullable = false)
    private boolean daDoc;
}
