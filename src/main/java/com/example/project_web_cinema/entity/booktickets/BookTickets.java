package com.example.project_web_cinema.entity.booktickets;

import com.example.project_web_cinema.entity.account.Account;
import com.example.project_web_cinema.entity.pay.Pay;
import com.example.project_web_cinema.entity.promotion.Promotion;
import com.example.project_web_cinema.entity.tickets.Tickets;
import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "DATVE")
public class BookTickets {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "MaDatVe")
    private Integer maDatVe;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaTaiKhoan", nullable = false)
    private Account account;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaKhuyenMai")
    private Promotion promotion;
    @Builder.Default
    @Column(name = "NgayDat")
    private LocalDateTime ngayDat = LocalDateTime.now();
    // Ghi chú hệ thống, ví dụ lý do hủy và danh sách ghế khi hoàn tiền
    @Column(name = "GhiChu", columnDefinition = "TEXT", nullable = true)
    private String ghiChu;
    @NotNull
    @DecimalMin("0.00")
    @Column(name = "TongTien", nullable = false, precision = 10, scale = 2)
    private BigDecimal tongTien;
    @Enumerated(EnumType.STRING)
    @Builder.Default
    @Column(name = "TrangThai")
    private TrangThaiDatVe trangThaiDatVe = TrangThaiDatVe.ChoThanhToan;

    // Thời điểm nhân viên soát vé tại rạp (quét QR); null là chưa vào rạp
    @Column(name = "NgayCheckIn")
    private LocalDateTime ngayCheckIn;

    // Thời điểm đã gửi nhắc lịch chiếu (để không nhắc hai lần)
    @Column(name = "NgayNhacLich")
    private LocalDateTime ngayNhacLich;

    @OneToMany(mappedBy = "bookTickets", cascade = CascadeType.ALL)
    private List<Tickets> dsVe;

    @OneToMany(mappedBy = "bookTickets", cascade = CascadeType.ALL)
    private List<Pay> dsThanhToan;
}
