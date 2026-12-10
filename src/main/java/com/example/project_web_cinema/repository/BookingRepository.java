package com.example.project_web_cinema.repository;

import com.example.project_web_cinema.entity.booktickets.BookTickets;
import com.example.project_web_cinema.entity.booktickets.TrangThaiDatVe;
import com.example.project_web_cinema.entity.pay.TrangThaiThanhToan;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface BookingRepository extends JpaRepository<BookTickets, Integer> {

        @Query("SELECT DISTINCT b FROM BookTickets b " +
                        "LEFT JOIN b.account a " +
                        "LEFT JOIN b.dsVe v " +
                        "LEFT JOIN v.movieScreening ms " +
                        "LEFT JOIN ms.movie m " +
                        "LEFT JOIN b.dsThanhToan p " +
                        "WHERE (:search IS NULL OR CAST(b.maDatVe AS string) LIKE %:search% OR a.hoTen LIKE %:search% OR a.email LIKE %:search% OR m.tenPhim LIKE %:search%) "
                        +
                        "AND (:statusOrder IS NULL OR b.trangThaiDatVe = :statusOrder) " +
                        "AND (:statusPayment IS NULL OR p.trangThai = :statusPayment)")
        Page<BookTickets> findBookingsWithFilters(
                        @Param("search") String search,
                        @Param("statusOrder") TrangThaiDatVe statusOrder,
                        @Param("statusPayment") TrangThaiThanhToan statusPayment,
                        Pageable pageable);

        @Modifying
        @Query(value = "INSERT INTO DATVE (MaTaiKhoan, NgayDat, TrangThai, TongTien, MaKhuyenMai) VALUES (:maTaiKhoan, NOW(), :trangThai, :tongTien, :maKhuyenMai)", nativeQuery = true)
        void insertBooking(@Param("maTaiKhoan") Integer maTaiKhoan, @Param("trangThai") String trangThai,
                        @Param("tongTien") Double tongTien, @Param("maKhuyenMai") Integer maKhuyenMai);

        @Query(value = "SELECT LAST_INSERT_ID()", nativeQuery = true)
        Integer getLastInsertId();

        // Hạn thanh toán: chuyển khoản giữ ghế :hold phút kể từ lúc đặt; trả tại quầy giữ đến :cutoff phút trước giờ chiếu.
        // Mọi mốc thời gian đều tính bằng NOW() của MySQL, cùng nguồn với NgayDat.
        String PAY_DEADLINE = "(CASE WHEN tt.PhuongThuc = 'ChuyenKhoan' THEN dv.NgayDat + INTERVAL :hold MINUTE "
                        + "ELSE TIMESTAMP(sc.NgayChieu, sc.GioBatDau) - INTERVAL :cutoff MINUTE END)";
        String PAY_FROM = "FROM DATVE dv JOIN TAIKHOAN tk ON tk.MaTaiKhoan = dv.MaTaiKhoan "
                        + "LEFT JOIN THANHTOAN tt ON tt.MaThanhToan = (SELECT MAX(t2.MaThanhToan) FROM THANHTOAN t2 WHERE t2.MaDatVe = dv.MaDatVe) "
                        + "LEFT JOIN SUATCHIEU sc ON sc.MaSuatChieu = (SELECT MIN(v.MaSuatChieu) FROM VE v WHERE v.MaDatVe = dv.MaDatVe) ";

        @Query(value = "SELECT dv.MaDatVe AS maDatVe, tk.Email AS email, dv.TongTien AS tongTien, dv.TrangThai AS trangThai, "
                        + "tt.MaThanhToan AS maThanhToan, tt.PhuongThuc AS phuongThuc, tt.TrangThai AS trangThaiThanhToan, "
                        + "CASE WHEN dv.TrangThai = 'ChoThanhToan' THEN TIMESTAMPDIFF(SECOND, NOW(), " + PAY_DEADLINE + ") END AS giayConLai, "
                        + "CASE WHEN dv.TrangThai = 'ChoThanhToan' THEN DATE_FORMAT(" + PAY_DEADLINE + ", '%H:%i %d/%m/%Y') END AS hanThanhToan "
                        + PAY_FROM + "WHERE dv.MaDatVe = :id", nativeQuery = true)
        java.util.Optional<com.example.project_web_cinema.dto.PendingPaymentView> findPaymentState(
                        @Param("id") Integer id, @Param("hold") int hold, @Param("cutoff") int cutoff);

        // Đơn chưa trả tiền đã quá hạn (chỉ đơn có giao dịch đang chờ, không đụng dữ liệu cũ)
        @Query(value = "SELECT dv.MaDatVe " + PAY_FROM
                        + "WHERE dv.TrangThai = 'ChoThanhToan' AND tt.TrangThai = 'DangXuLy' AND " + PAY_DEADLINE + " <= NOW()", nativeQuery = true)
        java.util.List<Integer> findExpiredPending(@Param("hold") int hold, @Param("cutoff") int cutoff);

        // Số giây từ bây giờ tới giờ chiếu (âm: đã chiếu)
        @Query(value = "SELECT TIMESTAMPDIFF(SECOND, NOW(), TIMESTAMP(NgayChieu, GioBatDau)) FROM SUATCHIEU WHERE MaSuatChieu = :id", nativeQuery = true)
        Long secondsUntilShowtime(@Param("id") Integer showtimeId);

        // Trạng thái phim của suất chiếu: chỉ DangChieu/SapChieu mới bán vé
        @Query(value = "SELECT p.TrangThai FROM SUATCHIEU sc JOIN PHIM p ON p.MaPhim = sc.MaPhim WHERE sc.MaSuatChieu = :id", nativeQuery = true)
        String movieStatusOfShowtime(@Param("id") Integer showtimeId);
}
