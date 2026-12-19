# Cấu hình Firebase cho phần Cư trú

Các file trong thư mục này dành cho việc tích hợp với bộ rules và indexes chung của nhóm. Khi tích hợp, đưa các quy tắc Cư trú vào rules hiện có và thêm các mục index vào cấu hình chung. File rules ở đây bao phủ các collection Cư trú và quyền đọc vai trò. Khi ghép rules, giữ nguyên quy tắc xác thực và các quyền ghi riêng mà luồng đăng ký Auth cần. Không dùng file này để ghi đè rules chung.

## Tài khoản và dữ liệu

- Vai trò lấy từ `users/{uid}`. Luồng đăng ký hiện có tạo `students/{uid}` và lưu mã sinh viên trong trường `studentId`. Hồ sơ do Admin tạo trực tiếp có thể dùng mã sinh viên làm khóa document. Trường `uid` liên kết hồ sơ với chủ tài khoản.
- Admin tạo hồ sơ và phòng. Admin, Supervisor và Warden xếp hoặc chuyển phòng theo luồng phân quyền hiện có. Sinh viên xem hồ sơ, cập nhật thông tin liên hệ và đăng ký xe của mình.
- Bản đồ dùng mã tòa làm giá trị `rooms.wing`. Ví dụ, phòng `D02-302` thuộc `wing = "D02"`. Giữ loại phòng đang dùng trên `develop` gồm `ROOM_6`, `ROOM_8`, `SERVICE_4`, `GUEST` và giới hạn 1–8 chỗ. Bản đồ chỉ hiện phòng nội trú còn chỗ. Xếp phòng trực tiếp vẫn thực hiện trong màn chi tiết sinh viên dành cho nhân sự.

## Biển số xe

`residence_vehicle_plates/{plate}` giữ chỗ duy nhất cho biển số. Mã document là biển số viết hoa, bỏ ký tự phân cách. Mỗi document chứa `studentId`. Cập nhật xe và giữ hoặc nhả biển số trong cùng một transaction. Quy tắc Firestore kiểm tra quyền theo hồ sơ của chủ xe.

Nếu Firebase đã có hồ sơ xe, cần chuyển dữ liệu trước khi bật luồng mới. Dùng quyền quản trị để đưa các hồ sơ xe cũ về khóa document của hồ sơ sinh viên tương ứng, chuẩn hóa `vehicles.registrationNo`, xử lý biển số trùng, rồi tạo một document giữ chỗ cho mỗi xe. Trường `studentId` của document giữ chỗ dùng khóa Firestore của hồ sơ sinh viên. Nên thực hiện khi luồng ghi xe đang tạm dừng để dữ liệu nhất quán.
