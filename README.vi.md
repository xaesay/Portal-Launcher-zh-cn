# Portal Launcher

[简体中文](README.md) · [English](README.en.md) · **Tiếng Việt**

Màn hình chính gọn nhẹ cho PlayStation Portal chạy Android. Làm riêng cho nút bấm và màn hình rộng của Portal, hoàn toàn miễn phí.

![Màn hình chính](docs/portal-home-vi.jpg)

> [!IMPORTANT]
> Launcher này dành cho Portal **đã cài Android bằng [Q-HEN của Andy Nguyen (TheOfficialFloW)](https://github.com/TheOfficialFloW/Q-HEN)**. Nó không mở khóa máy và không cài Android giúp bạn. Hãy làm theo hướng dẫn của Q-HEN trước, rồi mới cài launcher này.

## Có gì

- **Một hàng app**, app mở gần nhất đứng đầu. Hai mục: Trò chơi và Đa phương tiện.
- **Ghim app** để app đó luôn đứng đầu hàng.
- **Thư viện** chứa mọi app. Bạn tự chọn app nào hiện ở màn chính.
- **Màn chào** có giờ và ngày khi máy bật lên ở màn chính.
- **Điều khiển nhanh**: âm lượng, độ sáng, Bluetooth, Wi-Fi, tiếng khi bấm, rung và đèn tay cầm, bàn phím, ảnh nền, cập nhật.
- **Bàn phím tay cầm**: gõ chữ trong mọi app mà không cần chạm màn hình. Phím nào cũng có nút riêng, có thể nghiêng máy để chọn phím, và có ba cỡ cho ai thích chạm tay. Gõ tiếng Việt (Telex), tiếng Anh, ký hiệu, chữ có dấu và emoji.
- **Ảnh nền**: theo màu của app, năm cảnh có sẵn, hoặc ảnh của bạn.
- **Ảnh đại diện** ở góc trên: chọn một con mèo hoặc ảnh của bạn.
- **Báo pin** khi còn 20% và khi sạc đầy, lúc bạn đang ở màn chính.
- **Cập nhật ngay trong app**: có bản mới thì hiện chấm đỏ. Vào Điều khiển nhanh > Cập nhật, thông tin > Cập nhật. Bạn bấm thì app mới tải, và Android sẽ hỏi trước khi cài.
- **Tiếng Việt và tiếng Anh**, theo ngôn ngữ của máy.

App chỉ khoảng 130 KB, không cần đăng nhập, không quảng cáo, không thu thập dữ liệu. App chỉ lên mạng để hỏi GitHub có bản mới không, nhiều nhất một lần mỗi ngày và chỉ khi đang mở màn chính. Bạn có thể tắt ở mục **Cập nhật, thông tin**. Chữ bạn gõ không gửi đi đâu, riêng nút mic mở bàn phím giọng nói của Google.

## Demo

### Bàn phím tay cầm

![Bàn phím tay cầm](docs/portal-keyboard-vi.jpg)

| Emoji | Cỡ rất to, để chạm tay |
| :---: | :---: |
| ![Emoji](docs/emoji-vi.jpg) | ![Cỡ rất to](docs/keyboard-large-vi.jpg) |
| **Menu bàn phím** | **Điều khiển nhanh** |
| ![Menu bàn phím](docs/keyboard-menu-vi.jpg) | ![Điều khiển nhanh](docs/quick-vi.jpg) |

### Màn chính

| Thư viện | Màn chào |
| :---: | :---: |
| ![Thư viện](docs/portal-library-vi.jpg) | ![Màn chào](docs/portal-welcome-vi.jpg) |

| Menu app | Cập nhật, thông tin |
| :---: | :---: |
| ![Menu app](docs/app-menu-vi.jpg) | ![Cập nhật, thông tin](docs/about-vi.jpg) |

### Các kiểu nền

![Chọn ảnh nền](docs/backgrounds-vi.jpg)

| Hoàng hôn | Núi đêm |
| :---: | :---: |
| ![Hoàng hôn](docs/portal-sunset-vi.jpg) | ![Núi đêm](docs/portal-mountains-vi.jpg) |
| **Cực quang** | **Tinh vân** |
| ![Cực quang](docs/portal-aurora-vi.jpg) | ![Tinh vân](docs/portal-nebula-vi.jpg) |

Các app trong ảnh chỉ để minh họa, không đi kèm launcher. Bạn cài app nào thì app đó hiện ra.

## Cài đặt

Không cần ADB, không cần máy tính.

1. Trên Portal, mở [bản mới nhất](https://github.com/kyozxx/Portal-Launcher/releases/latest) và tải `Portal-Launcher.apk`.
2. Mở file vừa tải và cài. Android có thể hỏi cho phép cài app từ trình duyệt, bạn đồng ý.
3. Vào **Cài đặt > Ứng dụng > Ứng dụng mặc định > Ứng dụng màn hình chính**, chọn **Portal Launcher**.

Màn chào không cần bật gì thêm, nó tự có khi launcher là màn hình chính.

Muốn quay lại như cũ, chọn lại màn hình chính cũ ở đúng chỗ đó, hoặc gỡ launcher.

### Bật bàn phím tay cầm

1. Mở Điều khiển nhanh, bấm **Bàn phím tay cầm**.
2. Android mở danh sách bàn phím: bật **Bàn phím Portal**. Android hiện cùng một lời cảnh báo cho mọi bàn phím.
3. Quay lại rồi chọn **Bàn phím Portal**.

Muốn dùng bàn phím cũ, bấm Options trên bàn phím rồi chọn **Dùng bàn phím khác**.

### Tùy chọn

- **Ẩn ba nút của Android dưới bàn phím:** ba nút đó là của hệ thống. Đổi sang điều hướng bằng cử chỉ trong Cài đặt của Android là hết.
- **Tắt màn hình:** bấm nút nguồn cạnh ảnh đại diện rồi cho phép một lần. Android gọi đây là "ứng dụng quản trị thiết bị", launcher chỉ xin đúng quyền khóa màn hình. Muốn gỡ launcher thì tắt quyền này trước trong phần quản trị thiết bị của Android.
- **Độ sáng:** mở Điều khiển nhanh, bấm Độ sáng và cho phép một lần.
- **Bỏ màn khóa khi máy ngủ lúc đang ở app khác:** chỗ đó là màn khóa của Android. Muốn tắt, vào **Cài đặt > Bảo mật > Khóa màn hình**, chọn **Không có**. Khi đó bấm nút nguồn là vào thẳng, kể cả lúc lỡ tay.
- **App Remote Play tự mở mỗi lần bật màn hình:** tay cầm của Portal nối lại qua USB mỗi lần máy thức, có app tự mở khi thấy tín hiệu đó. Portal Launcher nhận tín hiệu đó thay cho chúng. Lần đầu Android sẽ hỏi dùng app nào cho thiết bị USB: chọn **Portal Launcher** (Không tự mở app) và **Luôn chọn**. Nếu đã cài `Quiet-Pad.apk` của bản 1.0 thì gỡ đi, giờ đã có sẵn trong launcher.

## Nút bấm

| Nút | Tác dụng |
| :--- | :--- |
| X | Mở |
| Tròn | Quay lại |
| Tam giác, hoặc Home khi đang ở màn chính | Điều khiển nhanh |
| Options, hoặc giữ vào app | Menu app: nơi hiện, thông tin, gỡ app |
| L1 / R1 | Trò chơi / Đa phương tiện |
| Lên | Thanh trên: điều khiển nhanh, cài đặt, ảnh đại diện, tắt màn hình |

Chạm màn hình cũng dùng được ở mọi chỗ.

### Trên bàn phím

| Nút | Tác dụng |
| :--- | :--- |
| Mũi tên hoặc cần trái | Chọn phím, giữ để chạy nhanh |
| X / Tròn | Gõ / đóng bàn phím |
| Vuông / Tam giác | Xóa / dấu cách |
| L1 / R1 | Đưa con trỏ qua trái / phải |
| L2 | Viết hoa một chữ, bấm hai lần để khóa hoa |
| R2 | Gửi, Tìm hoặc Xong |
| L3 / R3 | Emoji (trong ô chat) / chữ, ký hiệu, chữ có dấu |
| L3 + R3 | Nghiêng máy để chọn phím, bắt đầu từ giữa bàn phím |
| Options | Ngôn ngữ, cỡ, tiếng, rung, chiều nghiêng |

## Cần biết

- Đã thử trên PlayStation Portal đời đầu, chạy Q-HEN và Android 15.
- Màu đèn tay cầm chỉ đổi được bằng ô Light Bar của Q-HEN. Điều khiển nhanh hiện màu đang dùng và mở giúp thanh công cụ.
- Cần Android 11 trở lên. Nghiêng máy để chọn phím cần Android 12.
- **Google Play báo thiết bị chưa được chứng nhận?** Đó là do Android trên Portal, không phải do launcher. Xem mục [Play Protect Certification](https://github.com/TheOfficialFloW/Q-HEN#play-protect-certification-gms) trong hướng dẫn Q-HEN.

## Tự dựng

Cần JDK (11 trở lên), Android build-tools 36.0.0 và platform `android-35`. Không dùng Gradle hay thư viện ngoài.

```bash
export ANDROID_HOME=/duong/dan/android-sdk JAVA_HOME=/duong/dan/jdk
./build.sh            # out/portal-home.apk
```

## Ghi công

- [Q-HEN](https://github.com/TheOfficialFloW/Q-HEN) của Andy Nguyen (TheOfficialFloW), nhờ có nó Portal mới chạy được Android. Portal Launcher là dự án riêng, không chứa mã của Q-HEN.
- Portal Launcher do [Kyozx](https://github.com/kyozxx) làm.

## Giấy phép

[GPL-3.0](LICENSE). Bạn được dùng, sửa và chia sẻ. Nếu chia sẻ bản đã sửa thì phải công khai mã nguồn bản đó.

Đây là dự án cá nhân, không liên quan và không được Sony bảo trợ. PlayStation là nhãn hiệu của Sony Interactive Entertainment. Tên và biểu tượng khác thuộc về chủ của chúng. Bạn tự chịu trách nhiệm khi sử dụng.
