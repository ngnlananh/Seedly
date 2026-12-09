# Seedly (SE114)

Ứng dụng Android **Seedly** (`com.seedly.app`) được xây dựng bằng Kotlin theo kiến trúc **MVVM + Clean Architecture**, sử dụng **Jetpack Compose**, **Room**, **Dagger Hilt** và **Firebase** (Authentication, Firestore).

---

## 1. Công nghệ sử dụng

- **Ngôn ngữ & Build:** Kotlin `2.2.10`, Gradle Kotlin DSL, AGP `9.5.3`, KSP `2.2.10-2.0.2`
- **UI:** Jetpack Compose (BOM `2026.11.01`), Material 3, Navigation Compose, Glance (AppWidget)
- **Kiến trúc & DI:** MVVM, Clean Architecture, Dagger Hilt `2.61`
- **Lưu trữ cục bộ:** Room `2.8.5`, DataStore Preferences `1.3.0`
- **Backend & Đồng bộ:** Firebase BoM `35.2.0` (Auth, Firestore), WorkManager `2.12.0`, Kotlin Coroutines `1.11.0`
- **SDK:** `minSdk = 26` (Android 8.0), `compileSdk = 37`, `targetSdk = 37`

---

## 2. Cấu trúc thư mục

```text
SE114-Seedly/
├── .github/
│   └── pull_request_template.md     # Mẫu Pull Request của nhóm
├── app/
│   ├── google-services.json         # Cấu hình Firebase (đặt trong app/)
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       └── java/com/seedly/app/
│           ├── SeedlyApp.kt         # Application class (@HiltAndroidApp)
│           ├── MainActivity.kt      # Activity chính (@AndroidEntryPoint)
│           ├── core/
│           │   └── util/            # Tiện ích dùng chung, constants, extensions
│           ├── di/                  # Các module Hilt (Database, Firebase, Repository...)
│           ├── data/
│           │   ├── local/           # Room Database, DAO, Entity, DataStore
│           │   ├── remote/          # Firebase Auth, Firestore data sources
│           │   ├── mapper/          # Chuyển đổi Entity/DTO <-> Domain Model
│           │   ├── repository/      # Triển khai các Repository interface
│           │   ├── sync/            # Đồng bộ dữ liệu cục bộ <-> Firestore
│           │   └── reminder/        # WorkManager / nhắc nhở
│           ├── domain/
│           │   ├── model/           # Domain models thuần Kotlin
│           │   ├── repository/      # Repository interfaces
│           │   └── usecase/         # Nghiệp vụ (UseCases)
│           └── ui/
│               ├── theme/           # Color, Typography, Theme
│               ├── components/      # UI components tái sử dụng
│               ├── navigation/      # NavGraph, Routes
│               ├── home/            # Màn hình chính
│               ├── editor/          # Màn hình tạo/chỉnh sửa
│               ├── list/            # Màn hình danh sách
│               ├── history/         # Màn hình lịch sử
│               ├── stats/           # Màn hình thống kê
│               ├── settings/        # Màn hình cài đặt
│               ├── auth/            # Đăng nhập / Đăng ký
│               └── widget/          # App Widget (Glance)
├── gradle/
│   └── libs.versions.toml           # Quản lý tập trung phiên bản thư viện
├── build.gradle.kts
├── gradle.properties
├── settings.gradle.kts
├── .gitignore
└── README.md
```

---

## 3. Quy tắc làm việc GitHub

- **Nhánh chính:**
  - `main`: nhánh ổn định, chỉ merge từ `dev` vào cuối mỗi mốc (milestone) khi đã kiểm thử kỹ.
  - `dev`: nhánh tích hợp chính trong quá trình phát triển.
- **Quy trình phát triển tính năng:**
  1. Cập nhật nhánh `dev` mới nhất:
     ```bash
     git checkout dev
     git pull origin dev
     ```
  2. Tách nhánh mới từ `dev` theo quy tắc đặt tên bên dưới (không commit trực tiếp lên `main` hoặc `dev`).
  3. Code, test và build thử trên máy ảo hoặc máy thật.
  4. Push nhánh lên GitHub và tạo **Pull Request (PR)** vào nhánh `dev` (điền đầy đủ theo mẫu `.github/pull_request_template.md`).
  5. Ít nhất 1 thành viên khác trong nhóm review và approve trước khi merge.

---

## 4. Quy tắc đặt tên Branch & Commit Message

### Đặt tên Branch
Đặt theo định dạng `<loại>/<mô-tả-ngắn-gọn-kebab-case>`:

- `feature/<ten-task>` — phát triển tính năng mới (ví dụ: `feature/auth-google-login`, `feature/home-dashboard`)
- `fix/<ten-loi>` — sửa lỗi (ví dụ: `fix/room-migration-crash`)
- `chore/<cong-viec>` — cấu hình dự án, thư viện, tài liệu (ví dụ: `chore/project-setup`, `chore/update-readme`)
- `refactor/<pham-vi>` — tái cấu trúc code không đổi hành vi (ví dụ: `refactor/sync-worker`)

### Đặt tên Commit Message
Tuân theo chuẩn **Conventional Commits**: `<type>: <mô tả ngắn gọn bằng tiếng Anh hoặc tiếng Việt có dấu>`:

- `feat:` thêm tính năng mới (VD: `feat: add Google Sign-In screen`)
- `fix:` sửa lỗi (VD: `fix: resolve crash when opening editor without internet`)
- `chore:` cấu hình build, dependency, thiết lập chung (VD: `chore: init Android project`)
- `docs:` cập nhật tài liệu, README (VD: `docs: add project README`)
- `refactor:` tối ưu/sắp xếp lại code (VD: `refactor: extract mapper for habit entity`)
- `style:` chỉnh sửa format, UI nhỏ không đổi logic (VD: `style: adjust padding on home cards`)
- `test:` thêm hoặc sửa unit/UI test (VD: `test: add unit tests for streak calculation`)

---

## 5. Hướng dẫn cài đặt và chạy dự án

### Yêu cầu môi trường
- **Android Studio** bản hỗ trợ AGP `9.5.3` và Kotlin `2.2.10` (JDK 25 đi kèm Android Studio)
- **Android SDK:** đã cài `SDK Platform 37` (API 37) trong **SDK Manager**
- Thiết bị thật hoặc máy ảo Android chạy **API 26 (Android 8.0)** trở lên

### Các bước chạy dự án
1. **Clone repository và chuyển sang nhánh `dev`:**
   ```bash
   git clone https://github.com/ngnlananh/Seedly.git
   cd Seedly
   git checkout dev
   ```
2. **Cấu hình Firebase:**
   - Lấy mã **SHA-1** debug trên máy của bạn bằng lệnh:
     ```powershell
     .\gradlew.bat signingReport
     ```
   - Thêm SHA-1 của máy bạn vào **Firebase Console → Project settings → Your apps** (để dùng được Google Sign-In).
   - Đảm bảo file `google-services.json` đã nằm đúng tại `app/google-services.json`.
3. **Sync và chạy ứng dụng:**
   - Mở thư mục dự án bằng Android Studio, chờ **Gradle Sync** hoàn tất.
   - Chọn máy ảo/máy thật và bấm **Run** (`Shift + F10`), hoặc build APK debug bằng terminal:
     ```powershell
     .\gradlew.bat clean assembleDebug
     ```
