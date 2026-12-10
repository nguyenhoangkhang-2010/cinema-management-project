package com.example.project_web_cinema.entity.movietheater;

import com.example.project_web_cinema.entity.cinema.Cinema;
import com.example.project_web_cinema.entity.moviescreening.MovieScreening;
import jakarta.persistence.*;
import lombok.*;

import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "PHONGCHIEU")
public class Room {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "MaPhong")
    private Integer maPhong;
    @Column(name = "TenPhong", nullable = false, length = 50)
    private String tenPhong;
    @Column(name = "SoLuongGhe", nullable = false)
    private Integer soLuongGhe;
    // 2D | 3D | IMAX | 4DX
    @Column(name = "LoaiPhong", length = 20)
    @Builder.Default
    private String loaiPhong = "2D";
    // HoatDong | TamNgung. Phòng tạm ngưng không nhận suất chiếu mới và không nhận đặt vé.
    @Column(name = "TrangThai", length = 20)
    @Builder.Default
    private String trangThai = "HoatDong";
    @ManyToOne
    @JoinColumn(name = "MaRap", nullable = false)
    private Cinema cinema;
    @OneToMany(mappedBy = "room")
    private List<MovieScreening> dsSuatChieu;
}
