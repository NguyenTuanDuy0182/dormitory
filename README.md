# Ứng dụng Quản lý Ký túc xá (Dormitory Android App)

> Tài liệu quy ước chung cho nhóm 4 thành viên nhằm đồng bộ cấu trúc thư mục, kiến trúc MVVM, đặt tên và quy trình Git.

---

## 1. Công nghệ & Thư viện sử dụng (Tech Stack)

Cả nhóm chốt chung một bộ phiên bản trong `gradle/libs.versions.toml` và `app/build.gradle.kts` để tránh lệch thư viện khi pull code.

| Hạng mục | Công nghệ / Thư viện | Mục đích & Ghi chú |
| --- | --- | --- |
| **Ngôn ngữ & IDE** | Java 17 + Android Studio | Đồng bộ 1 ngôn ngữ duy nhất trong toàn project; chọn **Gradle JDK = JBR 21 / JDK 17+** |
| **Package Name** | `com.app.dormitory` | Khớp với `app/google-services.json`, không đổi tên package |
| **SDK** | `minSdk 26` (Android 8.0) / `compileSdk 37` | Hỗ trợ trực tiếp `java.time` và tương thích hầu hết máy thật/Emulator |
| **Kiến trúc** | MVVM (`AndroidX ViewModel`, `LiveData`) | Tách biệt UI và logic gọi Firebase |
| **Giao diện (UI)** | XML + Material 3 (`MaterialComponents`) + **ViewBinding** | Bắt buộc bật `viewBinding = true`, **cấm dùng `findViewById`** |
| **Điều hướng** | `FragmentContainerView` / `FrameLayout` + `BottomNavigationView` / `NavigationView` | Chia tab/menu rõ theo Role (`Student` vs `Admin` / `Supervisor` / `Warden`) |
| **Xác thực & CSDL** | Firebase BoM `35.2.0` (`firebase-auth`, `firebase-firestore`, `firebase-analytics`) | Dùng BoM để tự đồng bộ version giữa các SDK Firebase |
| **Danh sách** | `RecyclerView` + `ListAdapter` (`DiffUtil`) | Cập nhật mượt khi Firestore bắn snapshot realtime, không dùng `notifyDataSetChanged()` |
| **Ảnh (nếu có)** | `Glide` + `Cloudinary` | Tải ảnh minh chứng khiếu nại / ảnh biên lai nộp phí |
| **Quản lý mã nguồn** | Git + GitHub | Làm việc chung 1 repo theo mô hình nhánh `main` ← `dev` ← `feat/*` |

---

## 2. Cấu trúc thư mục

### 2.1. Mã nguồn Java (`app/src/main/java/com/app/dormitory/`)

```text
com.app.dormitory/
├── MainActivity.java                 # Host điều hướng (BottomNav / Drawer) theo Role
├── core/                             # Dùng chung toàn app (Member 4 dựng ngày 1)
│   ├── FirebaseProvider.java         # Singleton FirebaseAuth & FirebaseFirestore
│   ├── Resource.java                 # Wrapper trạng thái: LOADING / SUCCESS / ERROR
│   ├── ResultCallback.java           # Callback trả kết quả Repository -> ViewModel
│   ├── SessionManager.java           # Lưu uid, role, profileId hiện tại
│   └── Constants.java                # Tên 11 Firestore collections & các hằng Role/Status
│
├── model/                            # POJO map thẳng với Firestore (mỗi người tạo file của mình)
│   ├── Student.java                  # Member 1
│   ├── Room.java                     # Member 1
│   ├── Vehicle.java                  # Member 1
│   ├── StudentDetail.java            # Member 1 (DTO gộp Student + Room + Vehicle)
│   ├── Fee.java                      # Member 2
│   ├── Penalty.java                  # Member 2
│   ├── FacilityAppointment.java      # Member 3
│   ├── GuestRoomBooking.java         # Member 3
│   ├── UserSession.java              # Member 4
│   ├── Complaint.java                # Member 4
│   ├── StaffMember.java              # Member 4
│   └── HmcMember.java                # Member 4
│
└── feature/                          # 4 cụm tính năng độc lập
    ├── residence/                    # [Member 1] Cư trú: Students, Rooms, Vehicle
    │   ├── data/
    │   ├── viewmodel/
    │   └── ui/
    │       └── adapter/
    ├── finance/                      # [Member 2] Tài chính: Fees & Penalties
    │   ├── data/
    │   ├── viewmodel/
    │   └── ui/
    │       └── adapter/
    ├── booking/                      # [Member 3] Đặt lịch: Shared_Facility & Guest_Room
    │   ├── data/
    │   ├── viewmodel/
    │   └── ui/
    │       └── adapter/
    └── ops/                          # [Member 4] Vận hành: Auth, Complaints, Staff & HMC
        ├── auth/
        ├── data/
        ├── viewmodel/
        └── ui/
            └── adapter/
```

### 2.2. Tài nguyên (`app/src/main/res/`)

```text
res/
├── layout/
│   ├── activity_main.xml             # Khung chung (Member 4 giữ)
│   ├── res_*.xml                     # Member 1 dùng prefix: res_*
│   ├── fin_*.xml                     # Member 2 dùng prefix: fin_*
│   ├── bkg_*.xml                     # Member 3 dùng prefix: bkg_*
│   └── ops_*.xml                     # Member 4 dùng prefix: ops_*
├── drawable/                         # Icon/background riêng cũng gắn prefix: ic_res_*, bg_fin_*
├── menu/
│   ├── menu_student.xml              # BottomNav cho Student
│   └── menu_staff.xml                # BottomNav / Drawer cho Admin, Supervisor, Warden
└── values/
    ├── colors.xml                    # Chốt 1 lần từ đầu (chủ đạo, trạng thái PAID/PENDING/UNPAID)
    ├── themes.xml                    # Material 3 theme chung (giữ đồng bộ values-night/themes.xml)
    ├── strings.xml                   # Tên app và chuỗi dùng chung (Lưu, Hủy, Lỗi mạng...)
    ├── strings_res.xml               # Chuỗi riêng Member 1 (key bắt đầu bằng res_*)
    ├── strings_fin.xml               # Chuỗi riêng Member 2 (key bắt đầu bằng fin_*)
    ├── strings_bkg.xml               # Chuỗi riêng Member 3 (key bắt đầu bằng bkg_*)
    └── strings_ops.xml               # Chuỗi riêng Member 4 (key bắt đầu bằng ops_*)
```

---

## 3. Quy định về kiến trúc MVVM & luồng xử lý

### View (`Activity` / `Fragment` / `Adapter`)
- Chỉ làm 3 việc: hiển thị dữ liệu từ `LiveData`, bắt sự kiện click/nhập liệu, và gọi hàm của `ViewModel`.
- **Tuyệt đối không** `import com.google.firebase.*` hoặc viết logic nghiệp vụ (như kiểm tra sức chứa phòng, tính quá hạn) trong `Activity`/`Fragment`.
- Bắt buộc dùng **ViewBinding**; trong `Fragment` phải gán `binding = null;` trong `onDestroyView()` để tránh rò rỉ bộ nhớ.
- Mọi `LiveData` trong `Fragment` phải observe bằng `getViewLifecycleOwner()` (không dùng `this`).

### ViewModel
- **Không** giữ tham chiếu đến `Context`, `Activity` hay `View`.
- Mọi trạng thái trả về UI đều bọc bằng `LiveData<Resource<T>>` gồm 3 trạng thái:
  - `LOADING` (hiện `ProgressBar`)
  - `SUCCESS` (đổ dữ liệu lên UI)
  - `ERROR` (hiện `Snackbar` / `Toast` / banner lỗi)
- Bắt buộc lưu lại `ListenerRegistration` của các hàm `observe*()` và gọi `.remove()` trong `onCleared()` để tránh rò rỉ listener và tốn quota Firestore khi đóng màn hình.

### Repository
- Là **tầng duy nhất** được phép gọi `FirebaseFirestore` và `FirebaseAuth` thông qua `FirebaseProvider`.
- Thực hiện validate cơ bản và bọc mọi thao tác ghi liên quan đến **2 document trở lên** (xếp phòng, chuyển phòng, cấp phòng khách) trong `db.runTransaction(...)`.
- Luôn trả kết quả qua `ResultCallback<T>`, không trả thẳng `Task` hay `DocumentSnapshot` lên `ViewModel`.

### Model (POJO)
- Mỗi class model bắt buộc có constructor rỗng `public Model() {}` cùng đầy đủ getter/setter để Firestore `.toObject()` parse được.
- Dùng `@DocumentId private String id;` (hoặc gán `model.setId(doc.getId())` trong Repository) để luôn có mã document.
- Tên biến `camelCase` trong Java phải khớp chính xác với tên field trong Firestore Schema.

---

## 4. Quy ước đặt tên (Naming Conventions)

| Thành phần | Quy ước | Ví dụ chuẩn |
| --- | --- | --- |
| **Package** | `chữ thường`, chia theo tính năng | `feature.residence.ui`, `feature.finance.data` |
| **Class Java** | `PascalCase` + hậu tố đúng vai trò | `StudentListFragment`, `FinanceViewModel`, `BookingRepository`, `FeeAdapter` |
| **Biến & Hàm** | `camelCase`, hàm bắt đầu bằng động từ | `observeFees()`, `allocateRoom()`, `currentRoomId` |
| **Hằng số** | `UPPER_SNAKE_CASE` gom trong `Constants.java` | `COLLECTION_FEES`, `STATUS_PENDING_VERIFY`, `ROLE_WARDEN` |
| **Layout XML** | `<prefix>_<loại>_<tên>.xml` | `res_fragment_student_list.xml`, `fin_item_fee.xml`, `bkg_dialog_allocate.xml`, `ops_activity_login.xml` |
| **View ID trong XML** | `<viết_tắt_widget>_<mô_tả>` (`snake_case`) | `tv_student_name`, `et_email`, `btn_submit_fee`, `rv_rooms`, `pb_loading` |
| **String Resource** | File `strings_<prefix>.xml` + key có tiền tố `<prefix>_` | `strings_res.xml` → `res_title_students`, `strings_fin.xml` → `fin_btn_pay` |

> **Tiền tố (Prefix) cố định của 4 thành viên:** Member 1 = `res_`, Member 2 = `fin_`, Member 3 = `bkg_`, Member 4 = `ops_`.

---

## 5. Quy định làm việc chung trên Git

### Cấu trúc nhánh
- `main`: chỉ chứa bản ổn định dùng để demo/nộp bài, **không commit trực tiếp**.
- `dev`: nhánh tích hợp chung của cả nhóm.
- Nhánh cá nhân: tách từ `dev` theo dạng `feat/residence`, `feat/finance`, `feat/booking`, `feat/ops` (hoặc nhỏ hơn: `feat/fin-create-fee`, `fix/res-room-capacity`).

### Quy ước Commit Message (Conventional Commits)
```text
feat(finance): implement confirmFeeCollection in FinanceRepository
fix(residence): prevent room count from going negative on transfer
ui(booking): add date picker for shared facility form
refactor(ops): clean up snapshot listener in OpsViewModel
```

### Quy tắc Merge tránh conflict
- Trước khi bắt đầu code mỗi buổi: chạy `git pull origin dev` để đồng bộ bản mới nhất.
- Không tự ý sửa file nằm trong package `feature/` của thành viên khác.
- Khi cần thêm thư viện vào `build.gradle.kts`, thêm màu vào `colors.xml` hoặc thêm màn hình vào `AndroidManifest.xml`, nhắn nhóm trước và mở PR nhỏ riêng để merge vào `dev` ngay.
- Mọi PR vào `dev` phải build thành công (**Build → Make Project** không lỗi) và có ít nhất **1 thành viên khác review**.

---

## 6. Quy tắc chất lượng code & bảo mật

- **Format code đồng nhất:** Trước khi commit, bấm `Ctrl + Alt + L` (*Reformat Code*) và `Ctrl + Alt + O` (*Optimize Imports*) trong Android Studio để tránh diff giả khi merge.
- **Không hardcode text & chuỗi trạng thái:** Text hiển thị đưa vào `strings_*.xml`; tên collection và trạng thái (`"PAID"`, `"UNPAID"`, `"APPROVED"`...) gọi từ `Constants.java`.
- **Xử lý Null & Exception:** Luôn kiểm tra `doc.exists()`, `obj != null` khi đọc Firestore; không để khối `catch` rỗng và không dùng `System.out.println` (dùng `Log.e(TAG, ...)`).
- **Không push file rác & khóa bí mật:** Đưa `.idea/` (file cá nhân), `build/`, `local.properties`, `*.jks`, `*.keystore` vào `.gitignore`. Không hardcode API Key hoặc mật khẩu tài khoản test trong source code.
- **Bật Firestore Security Rules trước khi nộp:** Không để rule mặc định `allow read, write: if true;` ở bản cuối cùng; áp dụng đúng bộ rule phân quyền theo Role đã thiết kế.
