package com.example.project_web_cinema.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Vị trí đang xem phim online của từng tài khoản (mục "Đang xem dở" và tự xem tiếp). */
@Service
public class WatchProgressService {

    /** Dưới mức này coi như chưa xem; còn ít hơn mức cuối coi như đã xem xong. */
    private static final int MIN_SECONDS = 30;
    private static final int END_MARGIN = 60;

    @PersistenceContext
    private EntityManager em;

    @Transactional
    public void save(String email, Integer movieId, int position, int duration) {
        if (position < 0 || duration <= 0 || position > duration + 5) return;
        em.createNativeQuery("INSERT INTO LICHSUXEM (MaTaiKhoan, MaPhim, NgayXem, ViTriGiay, ThoiLuongGiay) "
                        + "SELECT MaTaiKhoan, ?2, NOW(), ?3, ?4 FROM TAIKHOAN WHERE LOWER(Email) = LOWER(?1) "
                        + "ON DUPLICATE KEY UPDATE NgayXem = NOW(), ViTriGiay = ?3, ThoiLuongGiay = ?4")
                .setParameter(1, email).setParameter(2, movieId)
                .setParameter(3, position).setParameter(4, duration).executeUpdate();
    }

    /** Giây để xem tiếp, hoặc null nếu nên phát từ đầu. */
    public Integer resumeAt(String email, Integer movieId) {
        List<?> rows = em.createNativeQuery("SELECT ls.ViTriGiay, ls.ThoiLuongGiay FROM LICHSUXEM ls "
                        + "JOIN TAIKHOAN tk ON tk.MaTaiKhoan = ls.MaTaiKhoan WHERE LOWER(tk.Email) = LOWER(?1) AND ls.MaPhim = ?2")
                .setParameter(1, email).setParameter(2, movieId).getResultList();
        if (rows.isEmpty()) return null;
        Object[] r = (Object[]) rows.get(0);
        if (r[0] == null || r[1] == null) return null;
        int pos = ((Number) r[0]).intValue(), dur = ((Number) r[1]).intValue();
        return pos >= MIN_SECONDS && pos < dur - END_MARGIN ? pos : null;
    }

    /** Phim online đang xem dở, mới nhất trước. */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> inProgress(String email, int limit) {
        List<Object[]> rows = em.createNativeQuery("SELECT p.MaPhim, p.TenPhim, p.Poster, ls.ViTriGiay, ls.ThoiLuongGiay "
                        + "FROM LICHSUXEM ls JOIN TAIKHOAN tk ON tk.MaTaiKhoan = ls.MaTaiKhoan JOIN PHIM p ON p.MaPhim = ls.MaPhim "
                        + "WHERE LOWER(tk.Email) = LOWER(?1) AND p.TrangThai = 'Online' AND ls.ViTriGiay >= ?2 "
                        + "AND ls.ViTriGiay < ls.ThoiLuongGiay - ?3 ORDER BY ls.NgayXem DESC LIMIT ?4")
                .setParameter(1, email).setParameter(2, MIN_SECONDS).setParameter(3, END_MARGIN).setParameter(4, limit)
                .getResultList();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object[] r : rows) {
            int pos = ((Number) r[3]).intValue(), dur = ((Number) r[4]).intValue();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r[0]);
            m.put("title", r[1]);
            m.put("poster", r[2]);
            m.put("pct", Math.min(100, pos * 100 / Math.max(dur, 1)));
            m.put("left", Math.max(1, (dur - pos) / 60));
            out.add(m);
        }
        return out;
    }
}
