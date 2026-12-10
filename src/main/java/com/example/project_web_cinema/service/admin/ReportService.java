package com.example.project_web_cinema.service.admin;

import com.example.project_web_cinema.util.XlsxWriter;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Báo cáo doanh thu trong một khoảng ngày.
 * Doanh thu: đơn đã thanh toán, tính theo ngày rạp nhận tiền (giao dịch thành công).
 * Lấp đầy ghế: các suất có ngày chiếu trong khoảng, vé của đơn chưa hủy trên tổng số ghế của phòng.
 */
@Service
public class ReportService {

    @PersistenceContext
    private EntityManager em;

    // Đơn đã thanh toán có giao dịch thành công trong khoảng ngày (EXISTS để không nhân đôi khi có nhiều giao dịch)
    private static final String PAID = "dv.TrangThai = 'DaThanhToan' AND EXISTS (SELECT 1 FROM THANHTOAN tt WHERE tt.MaDatVe = dv.MaDatVe "
            + "AND tt.TrangThai = 'ThanhCong' AND DATE(tt.NgayThanhToan) BETWEEN ?1 AND ?2)";
    private static final String TICKETS = "(SELECT COUNT(*) FROM VE v WHERE v.MaDatVe = dv.MaDatVe)";
    private static final String SHOWTIME = "SUATCHIEU sc ON sc.MaSuatChieu = (SELECT MIN(v.MaSuatChieu) FROM VE v WHERE v.MaDatVe = dv.MaDatVe)";

    public Map<String, Object> summary(LocalDate from, LocalDate to) {
        Object[] r = (Object[]) em.createNativeQuery("SELECT COUNT(*), COALESCE(SUM(dv.TongTien), 0), COALESCE(SUM(" + TICKETS + "), 0) "
                + "FROM DATVE dv WHERE " + PAID).setParameter(1, from).setParameter(2, to).getSingleResult();
        Object[] f = (Object[]) em.createNativeQuery("SELECT COUNT(*), COALESCE(SUM(SoTien), 0) FROM THANHTOAN "
                + "WHERE TrangThai = 'HoanTien' AND DATE(NgayThanhToan) BETWEEN ?1 AND ?2")
                .setParameter(1, from).setParameter(2, to).getSingleResult();
        Map<String, Object> m = new LinkedHashMap<>();
        long orders = num(r[0]), revenue = num(r[1]), tickets = num(r[2]);
        m.put("orders", orders);
        m.put("revenue", revenue);
        m.put("tickets", tickets);
        m.put("avgOrder", orders == 0 ? 0 : revenue / orders);
        m.put("refunds", num(f[0]));
        m.put("refundAmount", num(f[1]));
        return m;
    }

    /** Doanh thu theo phim: tên, số đơn, số vé, doanh thu. */
    public List<Object[]> byMovie(LocalDate from, LocalDate to) {
        return rows("SELECT p.TenPhim, COUNT(*), SUM(" + TICKETS + "), SUM(dv.TongTien) FROM DATVE dv JOIN " + SHOWTIME
                + " JOIN PHIM p ON p.MaPhim = sc.MaPhim WHERE " + PAID + " GROUP BY p.MaPhim, p.TenPhim ORDER BY SUM(dv.TongTien) DESC", from, to);
    }

    /** Doanh thu theo rạp: tên rạp, số đơn, số vé, doanh thu. */
    public List<Object[]> byCinema(LocalDate from, LocalDate to) {
        return rows("SELECT r.TenRap, COUNT(*), SUM(" + TICKETS + "), SUM(dv.TongTien) FROM DATVE dv JOIN " + SHOWTIME
                + " JOIN PHONGCHIEU pc ON pc.MaPhong = sc.MaPhong JOIN RAPPHIM r ON r.MaRap = pc.MaRap WHERE " + PAID
                + " GROUP BY r.MaRap, r.TenRap ORDER BY SUM(dv.TongTien) DESC", from, to);
    }

    /** Doanh thu theo ngày nhận tiền: ngày, số đơn, số vé, doanh thu. */
    public List<Object[]> byDay(LocalDate from, LocalDate to) {
        return rows("SELECT DATE_FORMAT(d.Ngay, '%d/%m/%Y'), COUNT(*), SUM(d.SoVe), SUM(d.TongTien) FROM ("
                + "SELECT (SELECT MAX(DATE(tt.NgayThanhToan)) FROM THANHTOAN tt WHERE tt.MaDatVe = dv.MaDatVe AND tt.TrangThai = 'ThanhCong') AS Ngay, "
                + TICKETS + " AS SoVe, dv.TongTien FROM DATVE dv WHERE " + PAID + ") d GROUP BY d.Ngay ORDER BY d.Ngay", from, to);
    }

    /** Lấp đầy ghế theo phim (suất có ngày chiếu trong khoảng): tên, số suất, số ghế, vé đã bán, tỉ lệ %. */
    public List<Object[]> occupancy(LocalDate from, LocalDate to) {
        List<Object[]> raw = rows("SELECT p.TenPhim, COUNT(*), "
                + "SUM((SELECT COUNT(*) FROM GHE g WHERE g.MaPhong = sc.MaPhong)), "
                + "SUM((SELECT COUNT(*) FROM VE v JOIN DATVE d ON d.MaDatVe = v.MaDatVe WHERE v.MaSuatChieu = sc.MaSuatChieu AND d.TrangThai <> 'Huy')) "
                + "FROM SUATCHIEU sc JOIN PHIM p ON p.MaPhim = sc.MaPhim WHERE sc.NgayChieu BETWEEN ?1 AND ?2 "
                + "GROUP BY p.MaPhim, p.TenPhim ORDER BY p.TenPhim", from, to);
        List<Object[]> out = new ArrayList<>();
        for (Object[] r : raw) {
            long seats = num(r[2]), sold = num(r[3]);
            out.add(new Object[] { r[0], num(r[1]), seats, sold, seats == 0 ? 0 : Math.round(sold * 1000.0 / seats) / 10.0 });
        }
        return out;
    }

    public void exportXlsx(LocalDate from, LocalDate to, OutputStream out) throws IOException {
        Map<String, Object> s = summary(from, to);
        List<List<Object>> sum = List.of(
                List.of("Khoảng ngày", from + " đến " + to),
                List.of("Số đơn đã thanh toán", s.get("orders")),
                List.of("Số vé", s.get("tickets")),
                List.of("Doanh thu (đ)", s.get("revenue")),
                List.of("Giá trị trung bình mỗi đơn (đ)", s.get("avgOrder")),
                List.of("Số đơn đã hoàn tiền", s.get("refunds")),
                List.of("Tiền đã hoàn (đ)", s.get("refundAmount")));
        new XlsxWriter()
                .sheet("Tổng quan", List.of("Chỉ số", "Giá trị"), sum)
                .sheet("Theo phim", List.of("Phim", "Số đơn", "Số vé", "Doanh thu (đ)"), toRows(byMovie(from, to)))
                .sheet("Theo rạp", List.of("Rạp", "Số đơn", "Số vé", "Doanh thu (đ)"), toRows(byCinema(from, to)))
                .sheet("Theo ngày", List.of("Ngày nhận tiền", "Số đơn", "Số vé", "Doanh thu (đ)"), toRows(byDay(from, to)))
                .sheet("Lấp đầy ghế", List.of("Phim", "Số suất", "Tổng ghế", "Vé đã bán", "Tỉ lệ lấp đầy (%)"), toRows(occupancy(from, to)))
                .write(out);
    }

    @SuppressWarnings("unchecked")
    private List<Object[]> rows(String sql, LocalDate from, LocalDate to) {
        List<Object[]> raw = em.createNativeQuery(sql).setParameter(1, from).setParameter(2, to).getResultList();
        List<Object[]> out = new ArrayList<>();
        for (Object[] r : raw) {
            Object[] x = new Object[r.length];
            for (int i = 0; i < r.length; i++) x[i] = r[i] instanceof Number n && !(r[i] instanceof Double) ? n.longValue() : r[i];
            out.add(x);
        }
        return out;
    }

    private static List<List<Object>> toRows(List<Object[]> rows) {
        List<List<Object>> out = new ArrayList<>();
        for (Object[] r : rows) out.add(java.util.Arrays.asList(r));
        return out;
    }

    private static long num(Object o) {
        return o == null ? 0 : Math.round(((Number) o).doubleValue());
    }
}
