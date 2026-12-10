package com.example.project_web_cinema.entity.audit;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Một thao tác quản trị: ai làm, làm gì, trên đối tượng nào, lúc nào. */
@Entity
@Table(name = "NHATKY", indexes = @Index(name = "idx_nhatky_time", columnList = "ThoiGian"))
@Getter
@Setter
@NoArgsConstructor
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "MaNhatKy")
    private Long maNhatKy;

    @Column(name = "ThoiGian", nullable = false)
    private LocalDateTime thoiGian;

    // Email người thực hiện, hoặc "Hệ thống" / "Webhook ngân hàng"
    @Column(name = "NguoiThucHien", nullable = false, length = 100)
    private String nguoiThucHien;

    @Column(name = "HanhDong", nullable = false, length = 40)
    private String hanhDong;

    @Column(name = "DoiTuong", length = 100)
    private String doiTuong;

    @Column(name = "ChiTiet", length = 500)
    private String chiTiet;
}
