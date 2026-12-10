package com.example.project_web_cinema.controller.user;

import com.example.project_web_cinema.repository.PromotionRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller("userPromotionController")
public class PromotionController {

    // Tiêm Repository vào để lấy dữ liệu
    private final PromotionRepository promotionRepository;

    public PromotionController(PromotionRepository promotionRepository) {
        this.promotionRepository = promotionRepository;
    }

    @GetMapping("/khuyen-mai")
    public String viewPromotions(Model model) {
        // Lấy danh sách khuyến mãi từ CSDL truyền xuống View
        // Khuyến mãi có mã nhập tay là khuyến mãi riêng, không liệt kê công khai
        java.util.List<com.example.project_web_cinema.entity.promotion.Promotion> list = promotionRepository.findAll().stream()
                .filter(p -> p.getMaCode() == null || p.getMaCode().isBlank())
                .collect(java.util.stream.Collectors.toList());
        model.addAttribute("khuyenMai", list);

        // Chia theo trạng thái thực tế hôm nay để không hiện ưu đãi đã hết như đang chạy
        java.time.LocalDate today = java.time.LocalDate.now();
        java.util.List<Object> dangApDung = new java.util.ArrayList<>();
        java.util.List<Object> sapDienRa = new java.util.ArrayList<>();
        java.util.List<Object> daKetThuc = new java.util.ArrayList<>();
        for (var p : list) {
            var st = p.getTrangThaiKhuyenMai();
            boolean over = st == com.example.project_web_cinema.entity.promotion.TrangThaiKhuyenMai.NgungHoatDong
                    || st == com.example.project_web_cinema.entity.promotion.TrangThaiKhuyenMai.HetHan
                    || (p.getNgayKetThuc() != null && p.getNgayKetThuc().isBefore(today))
                    || (p.getSoLuong() != null && p.getSoLuong() <= 0);
            boolean soon = st == com.example.project_web_cinema.entity.promotion.TrangThaiKhuyenMai.SapHoatDong
                    || (p.getNgayBatDau() != null && p.getNgayBatDau().isAfter(today));
            if (over) daKetThuc.add(p);
            else if (soon) sapDienRa.add(p);
            else dangApDung.add(p);
        }
        // Ưu đãi giảm nhiều nhất đang chạy được đưa lên băng chiến dịch đầu trang; phần còn lại hiện dạng vé
        var noiBat = dangApDung.stream()
                .map(o -> (com.example.project_web_cinema.entity.promotion.Promotion) o)
                .filter(p -> p.getPhanTramGiam() != null)
                .max(java.util.Comparator.comparing(com.example.project_web_cinema.entity.promotion.Promotion::getPhanTramGiam))
                .orElse(null);
        if (noiBat != null) dangApDung.remove(noiBat);
        model.addAttribute("noiBat", noiBat);
        model.addAttribute("dangApDung", dangApDung);
        model.addAttribute("sapDienRa", sapDienRa);
        model.addAttribute("daKetThuc", daKetThuc);

        return "user/promotions";
    }
}