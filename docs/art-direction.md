# Cinema All Star: kế hoạch art direction

Một thương hiệu, nhiều ngôn ngữ trình bày. Mỗi trang chọn cách trình bày theo việc người xem đến đó để làm.

## Nền tảng dùng chung (không đổi giữa các trang)

| Nền tảng | Quy ước |
|---|---|
| Chữ | Barlow Condensed cho tiêu đề và con số lớn; Be Vietnam Pro cho nội dung; Newsreader (serif) chỉ dùng cho trang biên tập: Giới thiệu, Sự kiện |
| Màu | Đen rạp `--s-ink-*`, chữ ngà `--s-text`, đỏ rèm `--s-red` là màu hành động duy nhất, giấy `--s-paper` cho vé và trang biên tập sáng |
| Khoảng cách | Thang 4px `--s-space-1…9`, khung nội dung tối đa 1240px |
| Nút | Một kiểu nút chính (đỏ, bo tròn hết), một kiểu phụ (viền), một kiểu trên nền giấy |
| Trạng thái | Mọi control có hover, active (scale .96), focus-visible tức thì, disabled |
| Chuyển động | Chỉ `transform` và `opacity`; nhanh 140ms, vừa 240ms; tắt khi `prefers-reduced-motion` |
| Breakpoint | 560 (điện thoại), 820 (máy tính bảng dọc), 980 (menu thu gọn), 1080 |
| Biểu tượng | Bootstrap Icons, một bộ duy nhất |

Dữ liệu ảnh: phim chỉ có poster dọc. Ảnh ngang lấy từ khung hình trailer YouTube của chính phim đó (trường `trailer`). Phim không có trailer dùng poster làm nền mờ.

## Từng trang

| Trang | Mục tiêu người xem | Ngôn ngữ | Bố cục chính | Tương tác | Responsive |
|---|---|---|---|---|---|
| Trang chủ | Chọn phim và đặt vé nhanh | B hero, A rails, E đặt vé nhanh, C sự kiện | Hero tràn viền ảnh ngang có chuyển cảnh; dải "Top phim bán chạy" số thứ tự khổng lồ (theo vé đã bán thật); rail đang chiếu; lịch sắp chiếu dạng dòng thời gian; ưu đãi dạng vé giấy; sự kiện dạng biên tập | Chuyển slide, hover phóng thẻ và hiện thông tin, cuộn ngang có nút | Rail chuyển sang vuốt, hero xếp dọc |
| Phim online | Chọn phim để xem ngay | A hero và thẻ ngang, D danh mục | Hero tràn viền "Phát / Thông tin"; danh mục thẻ ngang 16:9 nở ra khi hover; lọc thể loại và tìm kiếm | Hover mở rộng thẻ, chip thể loại | Thẻ ngang 2 cột rồi 1 cột |
| Xem phim | Xem phim | A rạp tối | Trình phát chiếm trọn, thông tin phim gọn bên dưới, "Xem tiếp" dạng thẻ ngang | Điều khiển trình phát, phím tắt | Trình phát full width |
| Phim đang chiếu | Tìm phim có suất | D khám phá | Bộ lọc dạng thanh, chip thể loại, lưới poster có thông tin rõ | Chip lọc, hover thẻ | 2 cột trên điện thoại |
| Phim sắp chiếu | Biết phim nào sắp ra | C/D dòng thời gian | Danh sách theo ngày khởi chiếu: ngày lớn bên trái, poster, tóm tắt, trailer | Mở trailer | Ngày lên trên poster |
| Chi tiết phim | Quyết định xem và chọn suất | B trình bày, E lịch chiếu | Backdrop ảnh ngang tràn viền, tiêu đề lớn, ít chrome; lịch chiếu chọn rạp, ngày rồi suất | Pill chọn, tab, hộp thoại đánh giá | Backdrop thấp lại, poster nhỏ |
| Sự kiện | Biết rạp đang có chương trình gì | C biên tập | Nền giấy sáng, sự kiện chính kiểu bìa tạp chí, lưới bất đối xứng, chữ serif | Chip lọc nhãn | Một cột |
| Giới thiệu | Hiểu rạp là ai, ở đâu | C biên tập | Nền giấy, tiêu đề serif lớn, ảnh lệch cột, tiện ích dạng mục lục | Tĩnh | Một cột |
| Khuyến mãi | Biết ưu đãi nào dùng được, dùng thế nào | Chiến dịch + E | Ưu đãi tốt nhất đang chạy thành băng chiến dịch với % khổng lồ; các ưu đãi khác dạng vé giấy; hướng dẫn dùng | Tìm kiếm, mở điều kiện | Băng xếp dọc |
| Lịch sử đặt vé | Tìm và xem lại vé | E vé điện tử | Ví vé giấy, hộp thoại vé chi tiết, in vé | Lọc, tìm, sắp xếp | Một cột |
| Quản trị | Quản lý dữ liệu | F dữ liệu | Giữ nguyên `cms.css`: bảng phẳng, ít viền, mật độ cao | | |

## Không làm (vì hệ thống chưa hỗ trợ)

- "Xem tiếp" (Continue Watching): không có dữ liệu tiến độ xem.
- Tự phát video xem trước khi hover: chỉ có trailer YouTube, tự phát sẽ tải nặng và không hợp lệ trên di động.
- Xếp hạng theo lượt xem online: không có dữ liệu lượt xem; Top chỉ tính theo vé đã bán.
