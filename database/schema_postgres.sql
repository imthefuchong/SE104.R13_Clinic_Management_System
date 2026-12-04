-- Schema PostgreSQL khop voi cac lop DAO trong ui/src/main/java/com/example/DAO
-- Tao database: CREATE DATABASE "QLPM";  (xem DatabaseConnector.java)
DROP TABLE IF EXISTS CTDonThuoc, HoaDon, DonThuoc, PhieuKhamBenh, HenKhamBenh,
    LichTruc, BenhNhan, Thuoc, QuiDinh, NhanVien, Role CASCADE;

CREATE TABLE Role (
    RoleID  VARCHAR(20) PRIMARY KEY,           -- ADMIN, DOCTOR, NURSE, MANAGER
    TenRole VARCHAR(50) NOT NULL
);

CREATE TABLE NhanVien (
    MaNhanVien        VARCHAR(20) PRIMARY KEY,
    Ho                VARCHAR(50) NOT NULL,
    Ten               VARCHAR(50) NOT NULL,
    RoleID            VARCHAR(20) NOT NULL REFERENCES Role(RoleID),
    Luong             NUMERIC(14,2),
    NgaySinh          DATE,
    GioiTinh          VARCHAR(10),
    CCCD              VARCHAR(20),
    DiaChi            VARCHAR(255),
    SDT               VARCHAR(15),
    Email             VARCHAR(100),
    TenDangNhap       VARCHAR(50) UNIQUE,
    MatKhau           VARCHAR(100),
    TrangThaiTaiKhoan VARCHAR(20) DEFAULT 'Hoạt động'
);

CREATE TABLE QuiDinh (
    TenQuiDinh VARCHAR(50) PRIMARY KEY,
    GiaTri     NUMERIC(14,2) NOT NULL
);

CREATE TABLE BenhNhan (
    MaBenhNhan VARCHAR(20) PRIMARY KEY,
    Ho         VARCHAR(50) NOT NULL,
    Ten        VARCHAR(50) NOT NULL,
    NgaySinh   DATE,
    SDT        VARCHAR(15),
    GioiTinh   VARCHAR(10),
    DiaChi     VARCHAR(255)
);

CREATE TABLE Thuoc (
    MaThuoc        VARCHAR(20) PRIMARY KEY,
    TenThuoc       VARCHAR(100) NOT NULL,
    CongDung       VARCHAR(255),
    SoLuong        INT NOT NULL DEFAULT 0 CHECK (SoLuong >= 0),
    GiaTien        NUMERIC(14,2) NOT NULL,
    DonVi          VARCHAR(30),
    HuongDanSuDung VARCHAR(255),
    HanSuDung      DATE,
    TrangThai      VARCHAR(30)
);

CREATE TABLE LichTruc (
    MaLichTruc VARCHAR(20) PRIMARY KEY,
    MaBacSi    VARCHAR(20) NOT NULL REFERENCES NhanVien(MaNhanVien),
    NgayTruc   DATE NOT NULL,
    CaTruc     VARCHAR(30) NOT NULL
);

CREATE TABLE HenKhamBenh (
    MaKhamBenh VARCHAR(20) PRIMARY KEY,
    MaBenhNhan VARCHAR(20) NOT NULL REFERENCES BenhNhan(MaBenhNhan),
    LyDoKham   VARCHAR(255),
    NgayKham   DATE NOT NULL,
    GioBatDau  TIME,
    GioKetThuc TIME,
    MaBacSi    VARCHAR(20) REFERENCES NhanVien(MaNhanVien)
);

CREATE TABLE PhieuKhamBenh (
    MaPhieuKham  VARCHAR(20) PRIMARY KEY,
    MaBenhNhan   VARCHAR(20) NOT NULL REFERENCES BenhNhan(MaBenhNhan),
    NgayKham     DATE,
    NgayLapPhieu TIMESTAMP,
    ChanDoan     VARCHAR(500),
    KetQuaKham   VARCHAR(500),
    DieuTri      VARCHAR(500),
    TienKham     NUMERIC(14,2),
    MaBacSi      VARCHAR(20) REFERENCES NhanVien(MaNhanVien)
);

CREATE TABLE DonThuoc (
    MaDonThuoc  VARCHAR(20) PRIMARY KEY,
    MaPhieuKham VARCHAR(20) NOT NULL REFERENCES PhieuKhamBenh(MaPhieuKham),
    NgayLapDon  TIMESTAMP
);

CREATE TABLE CTDonThuoc (
    MaDonThuoc     VARCHAR(20) NOT NULL REFERENCES DonThuoc(MaDonThuoc),
    MaThuoc        VARCHAR(20) NOT NULL REFERENCES Thuoc(MaThuoc),
    SoLuong        INT NOT NULL,
    GiaTien        NUMERIC(14,2) NOT NULL,
    HuongDanSuDung VARCHAR(255),
    PRIMARY KEY (MaDonThuoc, MaThuoc)
);

CREATE TABLE HoaDon (
    MaHoaDon      VARCHAR(20) PRIMARY KEY,
    TenHoaDon     VARCHAR(100),
    MaDonThuoc    VARCHAR(20) REFERENCES DonThuoc(MaDonThuoc),
    MaPhieuKham   VARCHAR(20) NOT NULL REFERENCES PhieuKhamBenh(MaPhieuKham),
    NgayLapHoaDon TIMESTAMP,
    GiaTien       NUMERIC(14,2),
    TrangThai     VARCHAR(30)
);
