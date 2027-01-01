# Seedly (SE114)

Ứng dụng Android quản lý công việc và theo dõi thói quen **Seedly** (`com.seedly.app`), được xây dựng bằng Kotlin theo kiến trúc **MVVM + Clean Architecture**, sử dụng **Jetpack Compose**, **Room**, **Dagger Hilt**, **Jetpack Glance** và **Firebase** (Authentication, Firestore).

---

## 1. Tính năng chính

- **Quản lý Công việc & Thói quen:** Tạo, chỉnh sửa, xóa công việc (Task) và thói quen (Habit) theo lịch ngày/tuần; xem lịch theo ngày trên màn hình chính (`HomeScreen`, `HomeCalendar`, `ActivitySheet`).
- **Theo dõi hoàn thành & Streak:** Đánh dấu hoàn thành, tick bù trong danh sách/lịch sử (`ActivityListScreen`, `CompletionLog`), tự động tính chuỗi ngày liên tiếp (`StreakCalculator`).
- **Thống kê & Cây ảo (XP):** Bảng nhiệt (Heatmap) hoạt động theo thời gian, thống kê tỷ lệ hoàn thành (`StatsScreen`, `StatsEngine`) và cơ chế tích lũy XP nuôi cây ảo (`TreeCard`, `XpAwarder`).
- **Nhắc nhở & Cảnh báo Streak:** Nhắc lịch hoạt động hằng ngày, nhắc cảnh báo mất streak qua `WorkManager` và `AlarmManager`, tự động khôi phục lịch nhắc sau khi khởi động lại thiết bị (`BootCompletedReceiver`, `ReminderWorker`).
- **Home Screen Widget:** Widget màn hình chính xây dựng bằng Jetpack Glance (`SeedlyWidget`), hiển thị heatmap và danh sách công việc cần làm.
- **Xác thực & Đồng bộ Offline-First:** Đăng nhập bằng Email/Password, Google Sign-In (Credential Manager) hoặc dùng chế độ Khách (`AuthScreen`); dữ liệu lưu cục bộ bằng Room và đồng bộ hai chiều với Cloud Firestore qua `WorkManager` (`SyncCoordinator`, `FirestoreSyncWorker`).
- **Cài đặt cá nhân hóa:** Chế độ sáng/tối/theo hệ thống, màu nhấn (Accent), ngôn ngữ (Tiếng Việt / English), múi giờ, ngày bắt đầu tuần và tùy chọn nhắc nhở (`SettingsScreen`).

---

## 2. Công nghệ sử dụng

- **Ngôn ngữ & Build:** Kotlin `2.4.0`, Gradle `9.6.0` (Kotlin DSL), AGP `9.5.3`, KSP `2.3.15`, JDK `25`
- **UI:** Jetpack Compose (BOM `2026.11.01`), Material 3 (`material-icons-extended`), Navigation Compose `2.10.2`, Glance AppWidget (`1.2.0` / `1.1.1`)
- **Kiến trúc & DI:** MVVM, Clean Architecture, Dagger Hilt `2.61` (`androidx.hilt` `1.4.0`)
- **Lưu trữ cục bộ:** Room `2.8.5`, DataStore Preferences
- **Backend, Đồng bộ & Nền:** Firebase BoM `35.2.0` (Auth, Firestore), Credential Manager `1.5.0` & Google Identity (`googleid`, `play-services-auth`), WorkManager `2.12.0`, Kotlin Coroutines `1.11.0`
- **SDK:** `minSdk = 26` (Android 8.0), `compileSdk = 37` (minor API level 1), `targetSdk = 37`

---

## 3. Cấu trúc thư mục

```text
SE114-Seedly/
├── .github/
│   └── pull_request_template.md     # Mẫu Pull Request của nhóm
├── app/
│   ├── google-services.json         # Cấu hình Firebase (đặt trong app/)
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   └── java/com/seedly/app/
│       │       ├── SeedlyApp.kt         # Application class (@HiltAndroidApp)
│       │       ├── MainActivity.kt      # Activity chính (@AndroidEntryPoint)
│       │       ├── MainScreen.kt        # Khung điều hướng 4 tab (Home, List, Stats, Settings)
│       │       ├── di/                  # Hilt modules (DatabaseModule, FirebaseModule, RepositoryModule)
│       │       ├── data/
│       │       │   ├── local/           # SeedlyDatabase, DAO, Entity, RoomConverters, AuthPreferencesDataSource
│       │       │   ├── mapper/          # HabitMapper (Entity/DTO <-> Domain Model)
│       │       │   ├── remote/          # FirebaseAuthDataSource, FirestoreSyncDataSource, NetworkMonitor
│       │       │   ├── repository/      # Auth/Habit/Schedule/FirestoreSync repositories & SyncCoordinator, Worker
│       │       │   └── xp/              # XpAwarder (cộng & lưu giao dịch XP)
│       │       ├── domain/
│       │       │   ├── model/           # Domain models (AuthState, AuthUser, Habit, HabitLog, HabitWithLog)
│       │       │   ├── repository/      # Repository interfaces (AuthRepository, HabitRepository)
│       │       │   ├── stats/           # StatsEngine, HabitStatsMapper
│       │       │   ├── streak/          # StreakCalculator, HabitStreaks
│       │       │   ├── usecase/         # Auth use cases & validation
│       │       │   ├── widget/          # WidgetState
│       │       │   └── xp/              # XpModels, XpRules
│       │       ├── reminder/            # AlarmReceiver, BootCompletedReceiver, ReminderWorker, Scheduler
│       │       ├── settings/            # SettingsRepository (DataStore), SettingsScreen, SettingsViewModel, Theme
│       │       ├── ui/
│       │       │   ├── auth/            # AuthScreen, AuthViewModel, GoogleSignInHelper
│       │       │   ├── components/      # SeedlyComponents dùng chung
│       │       │   ├── editor/          # ActivitySheet, ActivityInput (tạo/chỉnh sửa Task & Habit)
│       │       │   ├── home/            # HomeScreen, HomeViewModel, HomeCalendar, HomeActivity
│       │       │   ├── list/            # ActivityListScreen, StreakViewModel, CompletionLog, HabitHistories
│       │       │   ├── navigation/      # Screen, SeedlyNavGraph (Auth <-> MainScreen)
│       │       │   ├── stats/           # StatsScreen, StatsViewModel, Heatmap, TreeCard, TreeViewModel
│       │       │   └── theme/           # Color, Theme, Type
│       │       ├── util/                # DateTimeUtils
│       │       └── widget/              # SeedlyWidget (Glance), SeedlyWidgetReceiver, WidgetLoader, WidgetSync
│       ├── test/java/com/seedly/app/    # Unit tests (Auth, Repository, XP, Stats, Widget, Reminder, Home, List, Utils)
│       └── androidTest/java/com/seedly/app/ # Instrumented tests (Room database, Compose)
├── gradle/
│   ├── gradle-daemon-jvm.properties # Cấu hình JDK toolchain 25
│   └── libs.versions.toml           # Quản lý tập trung phiên bản thư viện
├── build.gradle.kts
├── gradle.properties
├── settings.gradle.kts
├── .gitignore
└── README.md
```

---

## 4. Quy tắc làm việc GitHub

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

## 5. Quy tắc đặt tên Branch & Commit Message

### Đặt tên Branch
Đặt theo định dạng `<loại>/<mô-tả-ngắn-gọn-kebab-case>`:

- `feature/<ten-task>` hoặc `feat/<ten-task>` — phát triển tính năng mới (ví dụ: `feature/auth-google-login`, `feat/widget`)
- `fix/<ten-loi>` — sửa lỗi (ví dụ: `fix/room-migration-crash`)
- `chore/<cong-viec>` — cấu hình dự án, thư viện, tài liệu (ví dụ: `chore/project-setup`, `chore/update-readme`)
- `refactor/<pham-vi>` — tái cấu trúc code không đổi hành vi (ví dụ: `refactor/sync-worker`)

### Đặt tên Commit Message
Tuân theo chuẩn **Conventional Commits**: `<type>: <mô tả ngắn gọn bằng tiếng Anh hoặc tiếng Việt có dấu>`:

- `feat:` thêm tính năng mới (VD: `feat: add Google Sign-In screen`)
- `fix:` sửa lỗi (VD: `fix: resolve crash when opening editor without internet`)
- `chore:` cấu hình build, dependency, thiết lập chung (VD: `chore: init Android project`)
- `docs:` cập nhật tài liệu, README (VD: `docs: update project README`)
- `refactor:` tối ưu/sắp xếp lại code (VD: `refactor: extract mapper for habit entity`)
- `style:` chỉnh sửa format, UI nhỏ không đổi logic (VD: `style: adjust padding on home cards`)
- `test:` thêm hoặc sửa unit/UI test (VD: `test: add unit tests for streak calculation`)

---

## 6. Hướng dẫn cài đặt, chạy dự án & kiểm thử

### Yêu cầu môi trường
- **Android Studio** bản hỗ trợ AGP `9.5.3` và Kotlin `2.4.0` (sử dụng JDK `25`, đã cấu hình trong `gradle/gradle-daemon-jvm.properties`)
- **Android SDK:** đã cài `SDK Platform 37` (API 37) trong **SDK Manager**
- Thiết bị thật hoặc máy ảo Android chạy **API 26 (Android 8.0)** trở lên

### Các bước chạy dự án
1. **Clone repository:**
   ```bash
   git clone https://github.com/ngnlananh/Seedly.git
   cd Seedly
   ```
   *(Dùng nhánh `main` cho bản ổn định, hoặc `git checkout dev` khi phát triển tính năng mới.)*
2. **Cấu hình Firebase:**
   - Lấy mã **SHA-1** debug trên máy của bạn bằng lệnh:
     ```powershell
     .\gradlew.bat signingReport
     ```
   - Thêm SHA-1 của máy bạn vào **Firebase Console → Project settings → Your apps** (để dùng được Google Sign-In).
   - Đảm bảo file `google-services.json` đã nằm đúng tại `app/google-services.json`.
3. **Sync, build và chạy ứng dụng:**
   - Mở thư mục dự án bằng Android Studio, chờ **Gradle Sync** hoàn tất.
   - Chọn máy ảo/máy thật và bấm **Run** (`Shift + F10`), hoặc build APK debug bằng terminal:
     ```powershell
     .\gradlew.bat clean assembleDebug
     ```
4. **Chạy kiểm thử (Unit Tests):**
   ```powershell
   .\gradlew.bat testDebugUnitTest
   ```
