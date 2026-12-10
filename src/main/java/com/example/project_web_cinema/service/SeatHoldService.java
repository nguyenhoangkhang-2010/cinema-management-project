package com.example.project_web_cinema.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Giữ ghế tạm trong lúc khách chọn ghế và thanh toán, để hai người không chọn trùng một ghế.
 * Lưu trong bộ nhớ của server (mất khi khởi động lại, không sao vì chỉ là giữ tạm);
 * ghế chỉ thật sự thuộc về khách khi đơn được tạo (bảng VE có ràng buộc duy nhất suất + ghế).
 */
@Service
public class SeatHoldService {

    private record Hold(String owner, long expiresAt) { }

    private final Map<String, Hold> holds = new ConcurrentHashMap<>();
    private final long pickMillis;
    private final long checkoutMillis;

    public SeatHoldService(@Value("${app.booking.seat-hold-minutes:10}") int pickMinutes,
            @Value("${app.booking.checkout-minutes:10}") int checkoutMinutes) {
        this.pickMillis = pickMinutes * 60_000L;
        this.checkoutMillis = checkoutMinutes * 60_000L;
    }

    public long getCheckoutSeconds() { return checkoutMillis / 1000; }

    private static String key(Integer showtimeId, Integer seatId) {
        return showtimeId + "_" + seatId;
    }

    private static boolean heldByOther(Hold h, String owner, long now) {
        return h != null && h.expiresAt() > now && !h.owner().equalsIgnoreCase(owner);
    }

    /** Mỗi tài khoản giữ tối đa bấy nhiêu ghế một suất (bằng giới hạn ghế mỗi đơn). */
    public static final int MAX_PER_OWNER = 8;

    /** Kết quả giữ ghế. */
    public enum Result { OK, TAKEN, LIMIT }

    /** Giữ một ghế khi khách bấm chọn. */
    public synchronized Result hold(Integer showtimeId, Integer seatId, String owner) {
        long now = System.currentTimeMillis();
        String k = key(showtimeId, seatId);
        if (heldByOther(holds.get(k), owner, now)) return Result.TAKEN;
        Hold mine = holds.get(k);
        boolean already = mine != null && mine.expiresAt() > now;
        if (!already && heldBy(showtimeId, owner).size() >= MAX_PER_OWNER) return Result.LIMIT;
        holds.put(k, new Hold(owner, now + pickMillis));
        return Result.OK;
    }

    /** Bỏ giữ một ghế (chỉ người đang giữ mới bỏ được). */
    public synchronized void release(Integer showtimeId, Integer seatId, String owner) {
        String k = key(showtimeId, seatId);
        Hold h = holds.get(k);
        if (h != null && h.owner().equalsIgnoreCase(owner)) holds.remove(k);
    }

    /** Khi sang bước thanh toán: giữ tất cả ghế đã chọn trong suốt phiên thanh toán. */
    public synchronized void holdForCheckout(Integer showtimeId, Collection<Integer> seatIds, String owner) {
        assertFree(showtimeId, seatIds, owner);
        long until = System.currentTimeMillis() + checkoutMillis;
        for (Integer s : seatIds) holds.put(key(showtimeId, s), new Hold(owner, until));
    }

    /** Báo lỗi nếu có ghế đang được người khác giữ. */
    public void assertFree(Integer showtimeId, Collection<Integer> seatIds, String owner) {
        long now = System.currentTimeMillis();
        for (Integer s : seatIds) {
            if (heldByOther(holds.get(key(showtimeId, s)), owner, now)) {
                throw new RuntimeException("Có ghế đang được khách khác giữ để thanh toán, vui lòng chọn ghế khác!");
            }
        }
    }

    /** Bỏ giữ sau khi đơn đã tạo (ghế giờ đã nằm trong bảng VE). */
    public synchronized void releaseAll(Integer showtimeId, Collection<Integer> seatIds, String owner) {
        for (Integer s : seatIds) release(showtimeId, s, owner);
    }

    /** Ghế của suất đang được người khác giữ (để tô xám trên sơ đồ). */
    public Set<Integer> heldByOthers(Integer showtimeId, String owner) {
        long now = System.currentTimeMillis();
        String prefix = showtimeId + "_";
        Set<Integer> out = new HashSet<>();
        holds.forEach((k, h) -> {
            if (k.startsWith(prefix) && heldByOther(h, owner, now)) {
                out.add(Integer.valueOf(k.substring(prefix.length())));
            }
        });
        return out;
    }

    /** Ghế của suất mà chính khách này đang giữ. */
    public List<Integer> heldBy(Integer showtimeId, String owner) {
        long now = System.currentTimeMillis();
        String prefix = showtimeId + "_";
        return holds.entrySet().stream()
                .filter(e -> e.getKey().startsWith(prefix) && e.getValue().expiresAt() > now
                        && e.getValue().owner().equalsIgnoreCase(owner))
                .map(e -> Integer.valueOf(e.getKey().substring(prefix.length())))
                .toList();
    }

    @Scheduled(fixedDelay = 60_000)
    public void purgeExpired() {
        long now = System.currentTimeMillis();
        holds.entrySet().removeIf(e -> e.getValue().expiresAt() <= now);
    }
}
