package com.example.project_web_cinema.entity.account;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Mã đặt lại mật khẩu gửi qua email. Chỉ lưu bản băm SHA-256 của mã, dùng một lần, có hạn. */
@Entity
@Table(name = "DATLAIMATKHAU", indexes = @Index(name = "idx_datlaimk_hash", columnList = "MaBam", unique = true))
@Getter
@Setter
@NoArgsConstructor
public class PasswordResetToken {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "MaYeuCau")
    private Integer maYeuCau;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "MaTaiKhoan", nullable = false)
    private Account account;

    @Column(name = "MaBam", nullable = false, length = 64)
    private String maBam;

    @Column(name = "NgayTao", nullable = false)
    private LocalDateTime ngayTao;

    @Column(name = "HetHan", nullable = false)
    private LocalDateTime hetHan;

    @Column(name = "NgaySuDung")
    private LocalDateTime ngaySuDung;
}
