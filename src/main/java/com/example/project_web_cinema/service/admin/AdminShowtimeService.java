package com.example.project_web_cinema.service.admin;

import com.example.project_web_cinema.dto.admin.ShowtimeRequestDTO;
import com.example.project_web_cinema.dto.admin.ShowtimeResponseDTO;
import com.example.project_web_cinema.entity.moviescreening.MovieScreening;
import com.example.project_web_cinema.entity.movie.Movie;
import com.example.project_web_cinema.entity.movietheater.Room;
import com.example.project_web_cinema.repository.MovieScreeningRepository;
import com.example.project_web_cinema.repository.MovieRepository;
import com.example.project_web_cinema.repository.RoomRepository;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
public class AdminShowtimeService {
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.project_web_cinema.service.AuditService audit;

    private final MovieScreeningRepository movieScreeningRepository;
    private final MovieRepository movieRepository;
    private final RoomRepository roomRepository;
    private final EntityManager em;

    public AdminShowtimeService(MovieScreeningRepository movieScreeningRepository, MovieRepository movieRepository,
            RoomRepository roomRepository, EntityManager em) {
        this.movieScreeningRepository = movieScreeningRepository;
        this.movieRepository = movieRepository;
        this.roomRepository = roomRepository;
        this.em = em;
    }

    public Page<ShowtimeResponseDTO> searchShowtimes(String search, LocalDate ngayChieu, Pageable pageable) {
        return movieScreeningRepository.findShowtimesWithFilters(search, ngayChieu, pageable)
                .map(this::convertToDTO);
    }

    public void addShowtime(ShowtimeRequestDTO dto) {
        validateShowtime(dto, null);
        Movie movie = movieRepository.findById(dto.getMaPhim())
                .orElseThrow(() -> new RuntimeException("Phim không tồn tại"));
        Room room = roomRepository.findById(dto.getMaPhong())
                .orElseThrow(() -> new RuntimeException("Phòng không tồn tại"));

        MovieScreening screening = MovieScreening.builder()
                .movie(movie)
                .room(room)
                .ngayChieu(dto.getNgayChieu())
                .gioBatDau(dto.getGioBatDau())
                .gioKetThuc(dto.getGioKetThuc())
                .giaVe(dto.getGiaVe())
                .build();
        movieScreeningRepository.save(screening);
        audit.log("THEM_SUAT", "Suất #" + screening.getMaSuatChieu(), describe(dto, movie.getTenPhim()));
    }

    private static String describe(ShowtimeRequestDTO dto, String film) {
        return film + ", phòng #" + dto.getMaPhong() + ", " + dto.getGioBatDau() + "-" + dto.getGioKetThuc() + " " + dto.getNgayChieu()
                + ", " + dto.getGiaVe() + " đ";
    }

    /**
     * Tạo nhiều suất một lúc: cùng phim, cùng phòng, mỗi ngày trong khoảng [from, to] tại các giờ bắt đầu cho trước.
     * Giờ kết thúc = giờ bắt đầu + thời lượng phim + thời gian dọn phòng, làm tròn lên 5 phút.
     * Từng suất được kiểm tra như khi thêm lẻ; suất không hợp lệ bị bỏ qua và được liệt kê lại.
     */
    public java.util.List<String> addBulk(Integer maPhim, Integer maPhong, java.time.LocalDate from, java.time.LocalDate to,
            java.util.List<java.time.LocalTime> starts, java.math.BigDecimal giaVe, int bufferMinutes) {
        if (from == null || to == null || to.isBefore(from))
            throw new RuntimeException("Khoảng ngày không hợp lệ");
        if (java.time.temporal.ChronoUnit.DAYS.between(from, to) > 30)
            throw new RuntimeException("Mỗi lần tạo tối đa 31 ngày");
        if (starts == null || starts.isEmpty() || starts.size() > 12)
            throw new RuntimeException("Nhập từ 1 đến 12 giờ bắt đầu");
        if (giaVe == null || giaVe.signum() <= 0)
            throw new RuntimeException("Giá vé phải lớn hơn 0");
        Movie movie = movieRepository.findById(maPhim).orElseThrow(() -> new RuntimeException("Phim không tồn tại"));
        if (movie.getThoiLuong() == null || movie.getThoiLuong() <= 0)
            throw new RuntimeException("Phim chưa có thời lượng, không tính được giờ kết thúc");
        int length = movie.getThoiLuong() + Math.max(0, Math.min(bufferMinutes, 60));
        java.util.List<String> skipped = new java.util.ArrayList<>();
        java.time.format.DateTimeFormatter f = java.time.format.DateTimeFormatter.ofPattern("HH:mm dd/MM");
        for (java.time.LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            for (java.time.LocalTime t : starts.stream().sorted().distinct().toList()) {
                java.time.LocalTime end = t.plusMinutes(length);
                int rem = end.getMinute() % 5;
                if (rem != 0) end = end.plusMinutes(5 - rem);
                ShowtimeRequestDTO dto = new ShowtimeRequestDTO();
                dto.setMaPhim(maPhim);
                dto.setMaPhong(maPhong);
                dto.setNgayChieu(d);
                dto.setGioBatDau(t);
                dto.setGioKetThuc(end.withSecond(0).withNano(0));
                dto.setGiaVe(giaVe);
                try {
                    addShowtime(dto);
                } catch (RuntimeException e) {
                    skipped.add(d.atTime(t).format(f) + ": " + e.getMessage());
                }
            }
        }
        return skipped;
    }

    public void updateShowtime(Integer id, ShowtimeRequestDTO dto) {
        validateShowtime(dto, id);
        MovieScreening screening = movieScreeningRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Suất chiếu không tồn tại"));
        screening.setMovie(movieRepository.findById(dto.getMaPhim()).orElseThrow());
        screening.setRoom(roomRepository.findById(dto.getMaPhong()).orElseThrow());
        screening.setNgayChieu(dto.getNgayChieu());
        screening.setGioBatDau(dto.getGioBatDau());
        screening.setGioKetThuc(dto.getGioKetThuc());
        screening.setGiaVe(dto.getGiaVe());
        movieScreeningRepository.save(screening);
        audit.log("SUA_SUAT", "Suất #" + id, describe(dto, screening.getMovie().getTenPhim()));
    }

    public void deleteShowtime(Integer id) {
        // Kiểm tra xem đã có vé đặt cho suất chiếu này chưa
        Long ticketCount = em
                .createQuery("SELECT COUNT(t) FROM Tickets t WHERE t.movieScreening.maSuatChieu = :id", Long.class)
                .setParameter("id", id).getSingleResult();
        if (ticketCount > 0) {
            throw new RuntimeException("Không thể xóa suất chiếu đã có vé được đặt.");
        }
        movieScreeningRepository.deleteById(id);
        audit.log("XOA_SUAT", "Suất #" + id, null);
    }

    public ShowtimeRequestDTO getShowtimeRequestDTO(Integer id) {
        MovieScreening s = movieScreeningRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy"));
        ShowtimeRequestDTO dto = new ShowtimeRequestDTO();
        dto.setMaPhim(s.getMovie().getMaPhim());
        dto.setMaPhong(s.getRoom().getMaPhong());
        dto.setNgayChieu(s.getNgayChieu());
        dto.setGioBatDau(s.getGioBatDau());
        dto.setGioKetThuc(s.getGioKetThuc());
        dto.setGiaVe(s.getGiaVe());
        return dto;
    }

    private void validateShowtime(ShowtimeRequestDTO dto, Integer excludeId) {
        if (dto.getGioKetThuc().equals(dto.getGioBatDau()))
            throw new RuntimeException("Giờ kết thúc phải khác giờ bắt đầu");
        Movie film = movieRepository.findById(dto.getMaPhim())
                .orElseThrow(() -> new RuntimeException("Phim không tồn tại"));
        // Phim Online chỉ xem trên web, trang phim không có khung đặt vé: suất chiếu sẽ không ai đặt được
        if (film.getTrangThai() == com.example.project_web_cinema.entity.movie.TrangThaiPhim.Online)
            throw new RuntimeException("Phim \"" + film.getTenPhim() + "\" đang ở trạng thái Online nên khách không đặt vé được. "
                    + "Đổi trạng thái phim sang Đang chiếu hoặc Sắp chiếu (và lùi ngày kết thúc chiếu) trước khi xếp suất.");
        if (film.getTrangThai() == com.example.project_web_cinema.entity.movie.TrangThaiPhim.NgungChieu)
            throw new RuntimeException("Phim \"" + film.getTenPhim() + "\" đã ngừng chiếu, không xếp suất chiếu được.");
        // Suất phải nằm trong thời gian chiếu của phim; ngoài khoảng này phim sẽ bị tự chuyển trạng thái và khách không đặt được
        java.time.format.DateTimeFormatter vn = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
        if (film.getNgayKhoiChieu() != null && dto.getNgayChieu().isBefore(film.getNgayKhoiChieu()))
            throw new RuntimeException("Ngày chiếu phải từ ngày khởi chiếu của phim (" + film.getNgayKhoiChieu().format(vn) + ") trở đi.");
        if (film.getNgayKetThucChieu() != null && dto.getNgayChieu().isAfter(film.getNgayKetThucChieu()))
            throw new RuntimeException("Ngày chiếu vượt quá ngày kết thúc chiếu của phim (" + film.getNgayKetThucChieu().format(vn)
                    + "). Lùi ngày kết thúc chiếu trong trang Phim nếu muốn chiếu thêm.");
        if (excludeId == null && java.time.LocalDateTime.of(dto.getNgayChieu(), dto.getGioBatDau()).isBefore(java.time.LocalDateTime.now()))
            throw new RuntimeException("Không xếp suất chiếu vào thời điểm đã qua");
        Room venue = roomRepository.findById(dto.getMaPhong())
                .orElseThrow(() -> new RuntimeException("Phòng không tồn tại"));
        if ("TamNgung".equals(venue.getTrangThai()))
            throw new RuntimeException("Phòng " + venue.getTenPhong() + " đang tạm ngưng, không xếp suất chiếu được");
        if (venue.getCinema() != null && "TamNgung".equals(venue.getCinema().getTrangThai()))
            throw new RuntimeException("Rạp " + venue.getCinema().getTenRap() + " đang tạm ngưng, không xếp suất chiếu được");
        // Giờ kết thúc nhỏ hơn giờ bắt đầu: suất kết thúc sau nửa đêm (ngày hôm sau)
        java.time.LocalDateTime start = startOf(dto.getNgayChieu(), dto.getGioBatDau());
        java.time.LocalDateTime end = endOf(dto.getNgayChieu(), dto.getGioBatDau(), dto.getGioKetThuc());
        long minutes = java.time.Duration.between(start, end).toMinutes();
        if (film.getThoiLuong() != null && minutes < film.getThoiLuong())
            throw new RuntimeException("Suất chiếu dài " + minutes + " phút, ngắn hơn thời lượng phim (" + film.getThoiLuong() + " phút).");
        if (minutes > 6 * 60)
            throw new RuntimeException("Suất chiếu dài hơn 6 tiếng. Kiểm tra lại giờ bắt đầu và kết thúc.");
        for (MovieScreening other : movieScreeningRepository.findInRoomBetween(dto.getMaPhong(),
                dto.getNgayChieu().minusDays(1), dto.getNgayChieu().plusDays(1), excludeId)) {
            java.time.LocalDateTime os = startOf(other.getNgayChieu(), other.getGioBatDau());
            java.time.LocalDateTime oe = endOf(other.getNgayChieu(), other.getGioBatDau(), other.getGioKetThuc());
            if (os.isBefore(end) && oe.isAfter(start))
                throw new RuntimeException("Phòng chiếu đã có suất #" + other.getMaSuatChieu() + " ("
                        + os.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm dd/MM")) + " đến "
                        + oe.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm dd/MM")) + ") trùng khung giờ này");
        }
    }

    private static java.time.LocalDateTime startOf(java.time.LocalDate d, java.time.LocalTime s) {
        return d.atTime(s);
    }

    /** Giờ kết thúc không sau giờ bắt đầu nghĩa là suất kết thúc vào ngày hôm sau. */
    private static java.time.LocalDateTime endOf(java.time.LocalDate d, java.time.LocalTime s, java.time.LocalTime e) {
        return e.isAfter(s) ? d.atTime(e) : d.plusDays(1).atTime(e);
    }

    private ShowtimeResponseDTO convertToDTO(MovieScreening entity) {
        return ShowtimeResponseDTO.builder().maSuatChieu(entity.getMaSuatChieu())
                .tenPhim(entity.getMovie() != null ? entity.getMovie().getTenPhim() : "N/A")
                .tenPhong(entity.getRoom() != null ? entity.getRoom().getTenPhong() : "N/A")
                .ngayChieu(entity.getNgayChieu()).gioBatDau(entity.getGioBatDau()).gioKetThuc(entity.getGioKetThuc())
                .giaVe(entity.getGiaVe()).build();
    }
}