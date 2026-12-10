package com.example.project_web_cinema.service;

import com.example.project_web_cinema.dto.TicketDTO;
import com.example.project_web_cinema.dto.UserDTO;
import com.example.project_web_cinema.entity.account.Account;
import com.example.project_web_cinema.repository.AccountRepository;
import com.example.project_web_cinema.repository.TicketRepository;
import com.example.project_web_cinema.dto.BookingHistoryProjection;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.ArrayList;
import java.util.List;

@Service
public class UserService implements UserDetailsService {
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.project_web_cinema.service.AuditService audit;

    private final AccountRepository accountRepository;
    private final TicketRepository ticketRepository;

    @PersistenceContext
    private EntityManager entityManager;

    public UserService(AccountRepository accountRepository, TicketRepository ticketRepository) {
        this.accountRepository = accountRepository;
        this.ticketRepository = ticketRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        Account account = accountRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("Không tìm thấy tài khoản: " + email));

        String vaiTro = account.getVaiTro() != null ? account.getVaiTro().toString() : "User";
        if (!vaiTro.startsWith("ROLE_")) {
            vaiTro = "ROLE_" + vaiTro;
        }

        boolean isEnabled = account.getTrangThai() != null && account.getTrangThai().name().equals("HoatDong");

        return User.builder()
                .username(account.getEmail())
                .password(account.getMatKhau())
                .authorities(vaiTro)
                .disabled(!isEnabled)
                .build();
    }

    public UserDTO getProfileByEmail(String email) {
        Account account = accountRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("Không tìm thấy email: " + email));

        List<BookingHistoryProjection> rawTickets = ticketRepository.findTicketHistoryByEmail(email);
        List<TicketDTO> listVe = new ArrayList<>();

        if (rawTickets != null) {
            for (BookingHistoryProjection row : rawTickets) {
                TicketDTO ve = TicketDTO.builder()
                        .id(row.getMaDatVe())
                        .tenPhim(row.getTenPhim())
                        .tenPhong(row.getTenPhong())
                        .tenRap(row.getTenRap())
                        .suatChieu(row.getNgayChieu() + " " + row.getGioBatDau())
                        .danhSachGhe(row.getDanhSachGhe())
                        .trangThai(row.getTrangThai())
                        .build();
                listVe.add(ve);
            }
        }
        return UserDTO.builder()
                .hoTen(account.getHoTen())
                .ngaySinh(account.getNgaySinh())
                .email(account.getEmail())
                .soDienThoai(account.getSoDienThoai())
                .ngayTao(account.getNgayTao())
                .capDo(account.getCapDo() != null ? account.getCapDo() : 1)
                .vaiTro(account.getVaiTro() != null ? account.getVaiTro().toString() : "User")
                .loaiTaiKhoan(account.getLoaiTaiKhoan() != null ? account.getLoaiTaiKhoan().toString() : "Thuong")
                .trangThai(account.getTrangThai() != null ? account.getTrangThai().toString() : "HoatDong")
                .danhSachVe(listVe)
                .build();
    }

    // Đổi vai trò: Admin, User hoặc NhanVien (nhân viên soát vé); không tự đổi vai trò của chính mình
    @Transactional
    public void changeUserRole(String email, String role, String currentEmail) {
        com.example.project_web_cinema.entity.account.VaiTro vaiTro;
        try {
            vaiTro = com.example.project_web_cinema.entity.account.VaiTro.valueOf(role);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new RuntimeException("Vai trò không hợp lệ: " + role);
        }
        if (email != null && email.equalsIgnoreCase(currentEmail)) {
            throw new RuntimeException("Không thể tự đổi vai trò của chính mình.");
        }
        Account account = accountRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy tài khoản " + email));
        String before = String.valueOf(account.getVaiTro());
        account.setVaiTro(vaiTro);
        accountRepository.save(account);
        audit.log("DOI_VAI_TRO", email, before + " -> " + vaiTro);
    }

    // Khóa hoặc mở khóa; trả về trạng thái mới. Không tự khóa chính mình.
    @Transactional
    public com.example.project_web_cinema.entity.account.TrangThaiTaiKhoan toggleLock(String email, String currentEmail) {
        if (email != null && email.equalsIgnoreCase(currentEmail)) {
            throw new RuntimeException("Không thể tự khóa tài khoản đang đăng nhập.");
        }
        Account account = accountRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy tài khoản " + email));
        var next = account.getTrangThai() == com.example.project_web_cinema.entity.account.TrangThaiTaiKhoan.Khoa
                ? com.example.project_web_cinema.entity.account.TrangThaiTaiKhoan.HoatDong
                : com.example.project_web_cinema.entity.account.TrangThaiTaiKhoan.Khoa;
        account.setTrangThai(next);
        accountRepository.save(account);
        audit.log(next == com.example.project_web_cinema.entity.account.TrangThaiTaiKhoan.Khoa ? "KHOA_TAI_KHOAN" : "MO_KHOA_TAI_KHOAN", email, null);
        return next;
    }

    // Đổi mật khẩu: phải đúng mật khẩu hiện tại, hai ô mới phải khớp
    @Transactional
    public void changePassword(String email, String current, String next, String confirm,
            org.springframework.security.crypto.password.PasswordEncoder encoder) {
        Account account = accountRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy tài khoản"));
        if (current == null || !encoder.matches(current, account.getMatKhau())) {
            throw new RuntimeException("Mật khẩu hiện tại không đúng.");
        }
        if (next == null || next.isBlank()) {
            throw new RuntimeException("Mật khẩu mới không được để trống.");
        }
        if (!next.equals(confirm)) {
            throw new RuntimeException("Hai ô mật khẩu mới chưa khớp.");
        }
        if (encoder.matches(next, account.getMatKhau())) {
            throw new RuntimeException("Mật khẩu mới phải khác mật khẩu hiện tại.");
        }
        account.setMatKhau(encoder.encode(next));
        accountRepository.save(account);
    }
}