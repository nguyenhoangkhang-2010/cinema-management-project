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