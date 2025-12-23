-- phpMyAdmin SQL Dump
-- version 5.2.1
-- https://www.phpmyadmin.net/
--
-- Máy chủ: 127.0.0.1
-- Thời gian đã tạo: Th12 23, 2025 lúc 02:35 AM
-- Phiên bản máy phục vụ: 10.4.32-MariaDB
-- Phiên bản PHP: 8.2.12

SET SQL_MODE = "NO_AUTO_VALUE_ON_ZERO";
START TRANSACTION;
SET time_zone = "+00:00";


/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!40101 SET NAMES utf8mb4 */;

--
-- Cơ sở dữ liệu: `peertalk`
--

-- --------------------------------------------------------

--
-- Cấu trúc bảng cho bảng `friends`
--

CREATE TABLE `friends` (
  `id` int(11) NOT NULL,
  `owner` varchar(50) NOT NULL,
  `friend` varchar(50) NOT NULL,
  `created_at` timestamp NOT NULL DEFAULT current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

--
-- Đang đổ dữ liệu cho bảng `friends`
--

INSERT INTO `friends` (`id`, `owner`, `friend`, `created_at`) VALUES
(3, '85c6f266-21de-4863-b604-af83b2a6664a', 'ecd07097-0184-4e8f-ad62-79faca341f06', '2025-12-21 16:15:25'),
(4, 'ecd07097-0184-4e8f-ad62-79faca341f06', '85c6f266-21de-4863-b604-af83b2a6664a', '2025-12-21 16:15:25'),
(9, 'e788a970-de8a-11f0-a8e9-047c16abf880', 'e788ca27-de8a-11f0-a8e9-047c16abf880', '2025-12-22 06:13:20'),
(10, 'e788ca27-de8a-11f0-a8e9-047c16abf880', 'e788a970-de8a-11f0-a8e9-047c16abf880', '2025-12-22 06:13:20'),
(11, 'e788c5f4-de8a-11f0-a8e9-047c16abf880', 'e788a970-de8a-11f0-a8e9-047c16abf880', '2025-12-22 13:07:00'),
(12, 'e788a970-de8a-11f0-a8e9-047c16abf880', 'e788c5f4-de8a-11f0-a8e9-047c16abf880', '2025-12-22 13:07:00');

-- --------------------------------------------------------

--
-- Cấu trúc bảng cho bảng `groups`
--

CREATE TABLE `groups` (
  `id` varchar(64) NOT NULL,
  `name` varchar(100) DEFAULT NULL,
  `owner` varchar(50) DEFAULT NULL,
  `created_at` timestamp NOT NULL DEFAULT current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

--
-- Đang đổ dữ liệu cho bảng `groups`
--

INSERT INTO `groups` (`id`, `name`, `owner`, `created_at`) VALUES
('0b74c65c-9252-4fe5-9acf-50847bc2aefb', 'd', 'ecd07097-0184-4e8f-ad62-79faca341f06', '2025-12-21 16:15:33'),
('28e9ed1c-31ae-46e4-b6d5-09f9216d34d9', 'lkhoi', '527661c5-3a76-4abc-bfb6-6b32bedc7316', '2025-12-21 15:22:40'),
('44a24584-91ca-4716-b960-ed12fb535e05', 'ád', 'c6e71a5c-2712-4204-ab5f-15f908a25fe0', '2025-12-21 15:39:32'),
('4db9b319-a0cf-4db2-b167-285ec2201432', 'sa', 'e788c5f4-de8a-11f0-a8e9-047c16abf880', '2025-12-21 16:47:55'),
('583d50fb-546a-4ef3-a57d-d951f0ce5541', 'asd', 'e788a970-de8a-11f0-a8e9-047c16abf880', '2025-12-22 13:07:21'),
('5a28a154-dcda-405d-ac84-c627f6c0c193', 'akiet', 'e788a970-de8a-11f0-a8e9-047c16abf880', '2025-12-22 13:07:10'),
('6e9176e2-87e8-4ea0-bd86-10ca971f0671', 'vv', '0eb355d3-d1ee-41d5-bc69-45d903d911a7', '2025-12-21 16:08:37'),
('8fcd5f54-fefe-452a-a222-42daaff0e4c6', 'nam', '153570df-3d38-40d1-9856-e92c9fb29eb7', '2025-12-21 02:56:10'),
('f4ea11d4-4a98-4b64-a07d-c18497903b76', 'd', '400780ab-41d6-4c49-85d4-e60ea176dad5', '2025-12-21 16:26:49');

-- --------------------------------------------------------

--
-- Cấu trúc bảng cho bảng `group_members`
--

CREATE TABLE `group_members` (
  `group_id` varchar(64) NOT NULL,
  `member` varchar(50) NOT NULL,
  `role` varchar(20) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

--
-- Đang đổ dữ liệu cho bảng `group_members`
--

INSERT INTO `group_members` (`group_id`, `member`, `role`) VALUES
('0b74c65c-9252-4fe5-9acf-50847bc2aefb', '85c6f266-21de-4863-b604-af83b2a6664a', NULL),
('0b74c65c-9252-4fe5-9acf-50847bc2aefb', 'ecd07097-0184-4e8f-ad62-79faca341f06', NULL),
('4db9b319-a0cf-4db2-b167-285ec2201432', 'e788a970-de8a-11f0-a8e9-047c16abf880', NULL),
('4db9b319-a0cf-4db2-b167-285ec2201432', 'e788c5f4-de8a-11f0-a8e9-047c16abf880', NULL),
('4db9b319-a0cf-4db2-b167-285ec2201432', 'e788ca27-de8a-11f0-a8e9-047c16abf880', NULL),
('583d50fb-546a-4ef3-a57d-d951f0ce5541', 'e788a970-de8a-11f0-a8e9-047c16abf880', NULL),
('583d50fb-546a-4ef3-a57d-d951f0ce5541', 'e788c5f4-de8a-11f0-a8e9-047c16abf880', NULL),
('583d50fb-546a-4ef3-a57d-d951f0ce5541', 'e788ca27-de8a-11f0-a8e9-047c16abf880', NULL),
('5a28a154-dcda-405d-ac84-c627f6c0c193', 'e788a970-de8a-11f0-a8e9-047c16abf880', NULL),
('8fcd5f54-fefe-452a-a222-42daaff0e4c6', '153570df-3d38-40d1-9856-e92c9fb29eb7', NULL),
('8fcd5f54-fefe-452a-a222-42daaff0e4c6', 'f61c4feb-6782-439e-8fe3-fae11506e1dd', NULL),
('f4ea11d4-4a98-4b64-a07d-c18497903b76', '400780ab-41d6-4c49-85d4-e60ea176dad5', NULL),
('f4ea11d4-4a98-4b64-a07d-c18497903b76', '74bc7473-8e08-41b5-80d7-e121073fed56', NULL);

-- --------------------------------------------------------

--
-- Cấu trúc bảng cho bảng `users`
--

CREATE TABLE `users` (
  `id` int(11) NOT NULL,
  `peer_id` varchar(36) DEFAULT NULL,
  `username` varchar(50) NOT NULL,
  `password` varchar(255) NOT NULL,
  `created_at` timestamp NOT NULL DEFAULT current_timestamp()
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

--
-- Đang đổ dữ liệu cho bảng `users`
--

INSERT INTO `users` (`id`, `peer_id`, `username`, `password`, `created_at`) VALUES
(2, 'e788a970-de8a-11f0-a8e9-047c16abf880', 'nam', '123', '2025-12-09 05:39:00'),
(3, 'e788be82-de8a-11f0-a8e9-047c16abf880', 'guest', 'guest123', '2025-12-09 05:39:00'),
(4, 'e788c5f4-de8a-11f0-a8e9-047c16abf880', 'khoi', '1323', '2025-12-09 08:23:23'),
(5, 'e788ca27-de8a-11f0-a8e9-047c16abf880', 'kiet', '123456', '2025-12-19 15:51:46');

--
-- Chỉ mục cho các bảng đã đổ
--

--
-- Chỉ mục cho bảng `friends`
--
ALTER TABLE `friends`
  ADD PRIMARY KEY (`id`);

--
-- Chỉ mục cho bảng `groups`
--
ALTER TABLE `groups`
  ADD PRIMARY KEY (`id`);

--
-- Chỉ mục cho bảng `group_members`
--
ALTER TABLE `group_members`
  ADD PRIMARY KEY (`group_id`,`member`);

--
-- Chỉ mục cho bảng `users`
--
ALTER TABLE `users`
  ADD PRIMARY KEY (`id`),
  ADD UNIQUE KEY `username` (`username`),
  ADD UNIQUE KEY `peer_id` (`peer_id`);

--
-- AUTO_INCREMENT cho các bảng đã đổ
--

--
-- AUTO_INCREMENT cho bảng `friends`
--
ALTER TABLE `friends`
  MODIFY `id` int(11) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=13;

--
-- AUTO_INCREMENT cho bảng `users`
--
ALTER TABLE `users`
  MODIFY `id` int(11) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=6;
COMMIT;

/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
