package com.example.project_web_cinema.entity.watch;

import com.example.project_web_cinema.entity.account.Account;
import com.example.project_web_cinema.entity.movie.Movie;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Lần cuối một tài khoản mở xem một phim online (dùng để xác định đã xem phim, cho phép đánh giá). */
@Entity
@Table(name = "LICHSUXEM", uniqueConstraints = @UniqueConstraint(name = "uk_lichsuxem", columnNames = {"MaTaiKhoan", "MaPhim"}))
@Getter
@Setter
@NoArgsConstructor
public class WatchHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "MaLichSu")
    private Integer maLichSu;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "MaTaiKhoan", nullable = false)
    private Account account;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "MaPhim", nullable = false)
    private Movie movie;

    @Column(name = "NgayXem", nullable = false)
    private LocalDateTime ngayXem;

    // Vị trí đang xem và độ dài video (giây), để xem tiếp
    @Column(name = "ViTriGiay")
    private Integer viTriGiay;

    @Column(name = "ThoiLuongGiay")
    private Integer thoiLuongGiay;
}
