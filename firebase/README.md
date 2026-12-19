# Cấu hình Firebase chung cho Dormitory

Hai file trong thư mục này là bộ cấu hình đầy đủ để triển khai lên Firebase project `dormitory-7fb71`:

- `firestore.rules`: Bao phủ toàn bộ 13 collection (`users`, `cccd_lookup`, `students`, `rooms`, `vehicles`, `residence_vehicle_plates`, `fees`, `penalties`, `shared_facilities`, `guest_rooms`, `complaints`, `staff`, `hmc_members`) theo đúng phân quyền Role trong app.
- `firestore.indexes.json`: Toàn bộ composite indexes cho `students`, `rooms`, `fees`, `penalties` và `complaints`.

Khi cập nhật trực tiếp trên Firebase Console (**Firestore Database → Rules** / **Indexes**), copy nội dung từ 2 file này hoặc triển khai bằng Firebase CLI (`firebase deploy --only firestore`).

