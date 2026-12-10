package com.example.project_web_cinema.service;

import com.example.project_web_cinema.dto.user.BookingDTOs;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class CinemaBookingServiceImpl implements CinemaBookingService {

    @PersistenceContext
    private EntityManager entityManager;

    // Bộ nhớ đệm giữ ghế (Key: showtimeId_seatId, Value: Timestamp hết hạn)
    private static final Map<String, Long> seatLocks = new ConcurrentHashMap<>();
    private static final long LOCK_TIME_MS = 5 * 60 * 1000; // 5 phút

    @Override
    public List<BookingDTOs.SeatResDTO> getSeats(Integer roomId, Integer showtimeId) {
        String sql = "SELECT g.MaGhe, g.SoGhe, lg.TenLoaiGhe, lg.GiaPhuThu, " +
                "(SELECT COUNT(*) FROM VE v JOIN DATVE dv ON v.MaDatVe = dv.MaDatVe WHERE v.MaGhe = g.MaGhe AND v.MaSuatChieu = ? AND dv.TrangThai != 'Huy') as DaDat, COALESCE(g.TrangThai,'HoatDong') "
                +
                "FROM GHE g JOIN LOAIGHE lg ON g.MaLoaiGhe = lg.MaLoaiGhe WHERE g.MaPhong = ?";

        List<Object[]> rows = entityManager.createNativeQuery(sql).setParameter(1, showtimeId).setParameter(2, roomId)
                .getResultList();
        List<BookingDTOs.SeatResDTO> seats = new ArrayList<>();
        long now = System.currentTimeMillis();

        for (Object[] r : rows) {
            Integer maGhe = (Integer) r[0];
            boolean isBroken = "Hong".equals(r[5]);
            // Ghế hỏng hiện như ghế đã có người, khách không chọn được
            boolean isBooked = ((Number) r[4]).intValue() > 0 || isBroken;

            // Kiểm tra ghế có đang bị ai đó giữ trong RAM không
            String lockKey = showtimeId + "_" + maGhe;
            Long lockExpiry = seatLocks.get(lockKey);
            boolean isLocked = (!isBooked && lockExpiry != null && lockExpiry > now);

            BookingDTOs.SeatResDTO dto = new BookingDTOs.SeatResDTO();
            dto.setMaGhe(maGhe);
            dto.setSoGhe((String) r[1]);
            dto.setLoaiGhe((String) r[2]);
            dto.setGiaPhuThu(((Number) r[3]).doubleValue());
            dto.setIsBooked(isBooked);
            dto.setIsLocked(isLocked);
            dto.setIsUnavailable(isBroken);
            seats.add(dto);
        }
        return seats;
    }

}