# Hướng dẫn tạo file APK cho BandNav Mi Band 10 (Oppo Find X8 + Mi Band 10)

Gói dự án này chứa mã nguồn Android 15 (Kotlin + Gradle) hoàn chỉnh gồm:
- `GoogleMapsNotificationListener.kt`: Đọc trực tiếp chỉ đường khi bạn mở Google Maps gốc trên Oppo Find X8.
- `MiBandBleService.kt`: Dịch vụ nền Bluetooth LE giữ kết nối liên tục với Xiaomi Smart Band 10.
- `MainActivity.kt`: Nút cấp quyền ColorOS 15 + giao diện bản đồ BandNav.

## Cách 1: Tự động tạo file .apk bằng GitHub Actions (Không cần máy tính / Android Studio)
1. Tạo một repository mới (Public hoặc Private) trên GitHub.
2. Giải nén tệp ZIP này và tải toàn bộ thư mục lên repository đó (đảm bảo có thư mục `.github/workflows/build-apk.yml`).
3. Mở tab **Actions** trên GitHub → chọn workflow **Build BandNav Mi Band 10 APK** → chờ ~2 phút.
4. Khi chạy xong, tải mục **Artifacts → BandNav-MiBand10-APK** về Oppo Find X8, giải nén và cài file `app-debug.apk`.

## Cách 2: Build trực tiếp bằng Android Studio (Windows / macOS)
1. Mở Android Studio → chọn **Open** → chọn thư mục đã giải nén.
2. Chờ Gradle đồng bộ xong, chọn menu **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
3. File cài đặt nằm tại: `app/build/outputs/apk/debug/app-debug.apk`.
4. Chép file sang Oppo Find X8 và cài đặt.
