package com.example.project_web_cinema.repository;

import com.example.project_web_cinema.entity.tickets.Tickets;
import com.example.project_web_cinema.dto.BookingHistoryProjection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TicketRepository extends JpaRepository<Tickets, Integer> {
    // Số ghế (trong danh sách) đã có người đặt ở suất chiếu này (bỏ qua đơn đã hủy)
    @Query(value = "SELECT COUNT(*) FROM VE v JOIN DATVE dv ON v.MaDatVe = dv.MaDatVe " +
            "WHERE v.MaSuatChieu = :showtimeId AND v.MaGhe IN :seatIds AND dv.TrangThai <> 'Huy'", nativeQuery = true)
    Long countBookedSeats(@Param("showtimeId") Integer showtimeId, @Param("seatIds") List<Integer> seatIds);

    // Lịch sử đặt vé của đúng tài khoản đang đăng nhập (lọc theo email), gồm cả đơn đã hủy/hoàn tiền
    // Phần chung của truy vấn chi tiết đơn: dùng cho lịch sử của khách và trang soát vé
    String BOOKING_DETAIL = "SELECT dv.MaDatVe AS maDatVe, DATE_FORMAT(dv.NgayDat, '%d/%m/%Y %H:%i') AS ngayDat, "
            + "DATE_FORMAT(dv.NgayDat, '%Y-%m-%dT%H:%i') AS ngayDatIso, dv.TongTien AS tongTien, dv.TrangThai AS trangThai, dv.GhiChu AS ghiChu, "
            + "p.MaPhim AS maPhim, p.TenPhim AS tenPhim, p.Poster AS poster, p.ThoiLuong AS thoiLuong, p.DoTuoi AS doTuoi, "
            + "rp.TenRap AS tenRap, rp.DiaChi AS diaChiRap, pc.TenPhong AS tenPhong, "
            + "TIME_FORMAT(sc.GioBatDau, '%H:%i') AS gioBatDau, DATE_FORMAT(sc.NgayChieu, '%d/%m/%Y') AS ngayChieu, "
            + "CONCAT(DATE_FORMAT(sc.NgayChieu, '%Y-%m-%d'), 'T', TIME_FORMAT(sc.GioBatDau, '%H:%i')) AS suatChieuIso, "
            + "(SELECT GROUP_CONCAT(g.SoGhe ORDER BY g.SoGhe SEPARATOR ', ') FROM VE v2 JOIN GHE g ON v2.MaGhe = g.MaGhe WHERE v2.MaDatVe = dv.MaDatVe) AS danhSachGhe, "
            + "(SELECT COUNT(*) FROM VE v3 WHERE v3.MaDatVe = dv.MaDatVe) AS soVe, "
            + "km.TenKhuyenMai AS tenKhuyenMai, km.PhanTramGiam AS phanTramGiam, "
            + "(SELECT tt.MaThanhToan FROM THANHTOAN tt WHERE tt.MaDatVe = dv.MaDatVe ORDER BY tt.MaThanhToan DESC LIMIT 1) AS maThanhToan, "
            + "(SELECT tt.PhuongThuc FROM THANHTOAN tt WHERE tt.MaDatVe = dv.MaDatVe ORDER BY tt.MaThanhToan DESC LIMIT 1) AS phuongThuc, "
            + "(SELECT tt.TrangThai FROM THANHTOAN tt WHERE tt.MaDatVe = dv.MaDatVe ORDER BY tt.MaThanhToan DESC LIMIT 1) AS trangThaiThanhToan, "
            + "(SELECT DATE_FORMAT(tt.NgayThanhToan, '%d/%m/%Y %H:%i') FROM THANHTOAN tt WHERE tt.MaDatVe = dv.MaDatVe ORDER BY tt.MaThanhToan DESC LIMIT 1) AS ngayThanhToan, "
            + "DATE_FORMAT(dv.NgayCheckIn, '%d/%m/%Y %H:%i') AS ngayCheckIn, tk.HoTen AS hoTen, tk.Email AS email "
            + "FROM DATVE dv "
            + "JOIN TAIKHOAN tk ON dv.MaTaiKhoan = tk.MaTaiKhoan "
            // Suất chiếu lấy từ VE; đơn đã hoàn tiền không còn VE nên đọc mã suất trong ghi chú hệ thống "(suất #N)"
            + "LEFT JOIN SUATCHIEU sc ON sc.MaSuatChieu = COALESCE("
            + "(SELECT MIN(v.MaSuatChieu) FROM VE v WHERE v.MaDatVe = dv.MaDatVe), "
            + "CASE WHEN dv.GhiChu LIKE '%(suất #%' THEN CAST(SUBSTRING_INDEX(SUBSTRING_INDEX(dv.GhiChu, '(suất #', -1), ')', 1) AS UNSIGNED) END) "
            + "LEFT JOIN PHIM p ON sc.MaPhim = p.MaPhim "
            + "LEFT JOIN PHONGCHIEU pc ON sc.MaPhong = pc.MaPhong "
            + "LEFT JOIN RAPPHIM rp ON pc.MaRap = rp.MaRap "
            + "LEFT JOIN KHUYENMAI km ON dv.MaKhuyenMai = km.MaKhuyenMai ";

    @Query(value = BOOKING_DETAIL + "WHERE tk.Email = :email ORDER BY dv.NgayDat DESC", nativeQuery = true)
    List<BookingHistoryProjection> findTicketHistoryByEmail(@Param("email") String email);

    @Query(value = BOOKING_DETAIL + "WHERE dv.MaDatVe = :id", nativeQuery = true)
    java.util.Optional<BookingHistoryProjection> findBookingDetailById(@Param("id") Integer id);

    // Soát vé một lần: chỉ đơn đã thanh toán và chưa vào rạp; trả về số dòng cập nhật (0 hoặc 1)
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional
    @Query(value = "UPDATE DATVE SET NgayCheckIn = NOW() WHERE MaDatVe = :id AND NgayCheckIn IS NULL AND TrangThai = 'DaThanhToan'", nativeQuery = true)
    int checkIn(@Param("id") Integer id);

    // Đếm tổng số vé đã thanh toán thành công của 1 tài khoản
    @Query("SELECT COUNT(t) FROM Tickets t JOIN t.bookTickets b WHERE b.account.maTaiKhoan = :accountId AND b.trangThaiDatVe = com.example.project_web_cinema.entity.booktickets.TrangThaiDatVe.DaThanhToan")
    Integer countPurchasedTicketsByAccountId(@Param("accountId") Integer accountId);

    @Modifying
    @Query(value = "INSERT INTO VE (MaDatVe, MaSuatChieu, MaGhe) VALUES (:maDatVe, :maSuatChieu, :maGhe)", nativeQuery = true)
    void insertTicket(@Param("maDatVe") Integer maDatVe, @Param("maSuatChieu") Integer maSuatChieu,
            @Param("maGhe") Integer maGhe);
}
