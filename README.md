# PeerTalk - Ứng dụng Chat P2P với Voice Call

PeerTalk là ứng dụng chat peer-to-peer (P2P) được xây dựng bằng JavaFX, hỗ trợ nhắn tin văn bản, gửi file, gửi ảnh và gọi thoại trực tiếp giữa các peer trong mạng.

## Yêu cầu hệ thống

- **Java**: JDK 11 hoặc cao hơn
- **Maven**: 3.6+ 
- **MySQL**: 8.0+ (hoặc tương đương)
- **Hệ điều hành**: Windows, Linux, hoặc macOS

## Cài đặt

### 1. Clone repository

```bash
git clone <repository-url>
cd Peertalk
```

### 2. Cấu hình cơ sở dữ liệu

1. Tạo database MySQL:
```sql
CREATE DATABASE peertalk;
```

2. Cấu hình kết nối trong `src/com/p2p/db/Database.java`:
   - URL: `jdbc:mysql://localhost:3306/peertalk`
   - Username: `root` (mặc định)
   - Password: (để trống mặc định, hoặc thay đổi theo cấu hình của bạn)

### 3. Cài đặt dependencies

Maven sẽ tự động tải các dependencies khi build. Các dependencies chính:
- JavaFX 17.0.2
- Gson 2.10.1
- MySQL Connector/J 8.0.33

## Cách chạy ứng dụng

### Sử dụng Maven

```bash
# Build project
mvn clean compile

# Chạy ứng dụng
mvn javafx:run
```

### Sử dụng IDE (IntelliJ IDEA / Eclipse)

1. Mở project trong IDE
2. Đảm bảo Maven đã sync dependencies
3. Chạy class `com.p2p.P2PApplication` (main class)

### Chạy từ file JAR (nếu đã build)

```bash
java --module-path <path-to-javafx-lib> --add-modules javafx.controls,javafx.fxml -cp target/classes com.p2p.P2PApplication
```

## Cấu trúc thư mục

```
Peertalk/
├── src/                          # Source code chính
│   ├── com/
│   │   └── p2p/
│   │       ├── P2PApplication.java    # Entry point của ứng dụng
│   │       ├── controller/            # Controllers cho các views
│   │       │   ├── LoginController.java
│   │       │   ├── MainController.java
│   │       │   └── AddFriendController.java
│   │       ├── model/                 # Các model classes
│   │       │   ├── Peer.java
│   │       │   ├── Message.java
│   │       │   ├── Conversation.java
│   │       │   ├── Group.java
│   │       │   └── UserSettings.java
│   │       ├── service/               # Các services xử lý logic nghiệp vụ
│   │       │   ├── PeerDiscoveryService.java
│   │       │   ├── MessageService.java
│   │       │   ├── VoiceCallService.java
│   │       │   ├── FileTransferService.java
│   │       │   └── AudioRecorder.java
│   │       ├── dao/                   # Data Access Objects
│   │       │   ├── UserDAO.java
│   │       │   ├── FriendDAO.java
│   │       │   └── GroupDAO.java
│   │       ├── db/                    # Database connection
│   │       │   └── Database.java
│   │       ├── util/                  # Utility classes
│   │       │   └── JsonUtil.java
│   │       └── view/                  # FXML files và resources
│   │           ├── login.fxml
│   │           ├── login.css
│   │           ├── MainView.fxml
│   │           ├── add_friend.fxml
│   │           ├── img/               # Hình ảnh UI
│   │           └── emoji/             # Emoji icons
│   └── Main.java
│
├── out/                          # Thư mục build output (classes compiled)
│   └── production/
│       └── Peertalk/
│           └── com/
│               └── p2p/          # Các file .class đã compiled
│
├── received_images/              # Thư mục lưu ảnh nhận được
├── received_voice/               # Thư mục lưu file voice nhận được
├── cache/                        # Thư mục cache
├── downloads/                    # Thư mục lưu file download
│
├── pom.xml                       # Maven configuration file
└── Peertalk.iml                  # IntelliJ IDEA module file
```

## Mô tả các thành phần chính

### Controllers (`controller/`)
- **LoginController**: Xử lý đăng nhập/đăng ký
- **MainController**: Controller chính cho giao diện chat
- **AddFriendController**: Xử lý thêm bạn bè

### Services (`service/`)
- **PeerDiscoveryService**: Khám phá và quản lý các peer trong mạng
- **MessageService**: Xử lý gửi/nhận tin nhắn
- **VoiceCallService**: Xử lý cuộc gọi thoại
- **FileTransferService**: Xử lý chuyển file
- **AudioRecorder**: Ghi âm voice messages

### DAO (`dao/`)
- **UserDAO**: Thao tác với bảng user trong database
- **FriendDAO**: Quản lý danh sách bạn bè
- **GroupDAO**: Quản lý nhóm chat

### Models (`model/`)
- **Peer**: Đại diện cho một peer trong mạng
- **Message**: Model tin nhắn
- **Conversation**: Model cuộc trò chuyện
- **Group**: Model nhóm chat
- **UserSettings**: Cài đặt người dùng

## Tính năng

- ✅ Đăng nhập/Đăng ký tài khoản
- ✅ Nhắn tin văn bản real-time
- ✅ Gửi ảnh
- ✅ Gửi file
- ✅ Gửi voice message
- ✅ Gọi thoại P2P
- ✅ Thêm bạn bè
- ✅ Tạo nhóm chat
- ✅ Gửi emoji

## Lưu ý

- Đảm bảo MySQL server đang chạy trước khi khởi động ứng dụng
- Các port mặc định: 52000-53000 (tự động chọn ngẫu nhiên)
- Ứng dụng sử dụng broadcast để discovery peer trong cùng mạng LAN
- File voice và ảnh nhận được sẽ được lưu trong thư mục `received_voice/` và `received_images/`

## Phát triển

### Build JAR file

```bash
mvn clean package
```

JAR file sẽ được tạo trong thư mục `target/`

### Cấu trúc database

Đảm bảo database `peertalk` đã được tạo. Các bảng sẽ được tạo tự động khi chạy ứng dụng lần đầu (nếu có migration script) hoặc cần được tạo thủ công dựa trên các DAO classes.

## Hỗ trợ

Nếu gặp vấn đề, vui lòng kiểm tra:
1. MySQL server đang chạy
2. Java version >= 11
3. Maven dependencies đã được tải đầy đủ
4. Ports không bị conflict

## License

[Thêm thông tin license nếu có]

