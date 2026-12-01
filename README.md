# Vocabulary Defense — app Android (bản 0.9.70)

Project Android Studio hoàn chỉnh: 1 màn hình WebView chạy toàn bộ game (thành phố + 6 mini game) từ `app/src/main/assets/index.html`, chạy offline.

## Mở và chạy
1. Giải nén, mở Android Studio → **File › Open** → chọn thư mục `VocabDefense` (thư mục có `settings.gradle.kts`).
2. Chờ Gradle Sync xong (lần đầu Android Studio tự tải Gradle 8.11.1, Android Gradle Plugin 8.7.3, Kotlin 2.0.21 — cần mạng).
   Cần Android Studio Ladybug (2024.2) trở lên; nếu Studio báo nâng cấp AGP thì bấm đồng ý.
3. Cắm điện thoại (bật Gỡ lỗi USB) hoặc mở máy ảo → bấm ▶ **Run**.
4. Xuất file cài: **Build › Build App Bundle(s) / APK(s) › Build APK(s)** (thử) hoặc **Build › Generate Signed App Bundle / APK** (đưa lên Google Play).

## Đã có trong app
- **Toàn màn hình**, chừa chỗ tai thỏ và bàn phím; nút **Back** đóng menu / game đang mở, hết thì đưa app ra nền.
- **Nhắc từ vựng mỗi 1 giờ**: mỗi lần 1 từ, lần lượt theo List đang chọn (hết List thì quay lại từ đầu), chạy cả khi đã tắt app và sau khi khởi động lại máy.
  Lần chạm đầu tiên trong game app xin quyền thông báo (Android 13+). Đổi chu kỳ / tắt trong ⚙️ Cài đặt của game.
  Android có thể lùi vài phút khi máy ngủ sâu (không dùng quyền báo thức chính xác để khỏi phải xin thêm quyền).
- **Giọng đọc**: WebView không có giọng đọc của trình duyệt → app dùng Text-to-Speech của máy (robot NEO TITAN và mọi game đều đọc được).
  Máy chưa cài giọng tiếng Việt thì vào Cài đặt › Ngôn ngữ › Chuyển văn bản thành giọng nói để tải.
- **Không quảng cáo, không mua bằng tiền thật, không ủng hộ** (bản đầu đưa lên Google Play). Mã các phần này vẫn giữ trong game, tắt bằng `NO_MONEY=true`; muốn bật lại sau khi có người dùng thì nối Google Play Billing / AdMob rồi đổi thành `false`.
- **Từ vựng cố định**: 7 List × 20 từ, không thêm / sửa / xoá; List sau mở khi đúng 20 từ liên tiếp ở List mới nhất trong Word King Defense.

## Cập nhật game sau này
`python tools/make_index.py đường/dẫn/voc_def_0.9.xx.html` → chép file mới vào `assets/index.html` kèm đoạn giọng đọc. Tăng `versionCode` / `versionName` trong `app/build.gradle.kts` trước khi xuất bản mới.

## Đổi tên / mã app
- Tên hiện trên điện thoại: `app/src/main/res/values/strings.xml` (`app_name`).
- Mã app (Google Play): `applicationId` trong `app/build.gradle.kts` — đổi trước lần đưa lên Play đầu tiên, sau đó không đổi được.
- Icon: `app/src/main/res/mipmap-*` (đang dùng ảnh robot avatar).

## Mã nguồn (`app/src/main/java/com/vocabdefense/app/`)
| File | Việc |
|---|---|
| `MainActivity.kt` | WebView + WebViewAssetLoader (`https://appassets.androidplatform.net/assets/index.html`), toàn màn hình, Back, xin quyền thông báo, gọi `notiSync()` khi ra nền |
| `VocabBridge.kt` | `window.VocabNative`: `schedule(json)`, `requestPermission()`, `speak/stop/voices/nextId` |
| `Reminders.kt` | Lưu vòng từ + chu kỳ, hẹn chuỗi báo thức (`setAndAllowWhileIdle`), hiện thông báo, nhắc điểm danh |
| `ReminderReceiver.kt` / `BootReceiver.kt` | Nhận báo thức / hẹn lại sau khởi động máy |
| `TtsHelper.kt` | TextToSpeech, báo lại trang `__ttsStart / __ttsDone / __ttsVoices` |
| `tools/tts_shim.js` | Giả lập `speechSynthesis` trong trang và trong từng game nhúng |
