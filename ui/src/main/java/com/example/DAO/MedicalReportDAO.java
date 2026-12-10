package com.example.DAO;


import com.example.model.BillModel;
import com.example.utils.DatabaseConnector;
import com.example.model.MedicalReportModel;
import com.example.model.MedicineModel;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class MedicalReportDAO {

    // INSERT - Thêm PhieuKhamBenh
    public static boolean insertPhieuKhamBenh(MedicalReportModel medicalReport, LocalDateTime ngayKham, LocalDateTime ngayLapPhieu, String dieuTri, String ketQuaKham) {
        String insertPhieuKham = "INSERT INTO PhieuKhamBenh (MaPhieuKham, MaBenhNhan, NgayKham, NgayLapPhieu, ChanDoan, KetQuaKham, DieuTri, TienKham, MaBacSi) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        double tienKham = QuiDinhDAO.getGiaTri("DEFAULT_TIEN_KHAM").doubleValue();

        try (Connection conn = DatabaseConnector.connect()) {
            conn.setAutoCommit(false);
            try {
                // Insert into PhieuKhamBenh
                try (PreparedStatement stmtPhieu = conn.prepareStatement(insertPhieuKham)) {
                    stmtPhieu.setString(1, medicalReport.getMaPhieuKham());
                    stmtPhieu.setString(2, medicalReport.getMaBenhNhan());
                    stmtPhieu.setDate(3, Date.valueOf(ngayKham.toLocalDate()));
                    stmtPhieu.setTimestamp(4, Timestamp.valueOf(ngayLapPhieu));
                    stmtPhieu.setString(5, medicalReport.getChanDoan());
                    stmtPhieu.setString(6, ketQuaKham);
                    stmtPhieu.setString(7, dieuTri);
                    stmtPhieu.setDouble(8, tienKham);
                    stmtPhieu.setString(9, medicalReport.getMaBacSi());

                    int result = stmtPhieu.executeUpdate();
                    conn.commit();
                    return result > 0;
                }
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khi thêm phiếu khám bệnh: " + e.getMessage());
        }
        return false;
    }

    // READ - Lấy tất cả medical reports
    public static List<MedicalReportModel> getAllMedicalReports() {
        List<MedicalReportModel> reports = new ArrayList<>();
        String sql = """
    SELECT 
        h.MaKhamBenh,
        p.MaPhieuKham,
        h.MaBenhNhan,
        h.MaBacSi,
        CONCAT(bn.Ho, ' ', bn.Ten) AS HoTenBenhNhan,
        CONCAT(nv.Ho, ' ', nv.Ten) AS TenBacSi,
        bn.NgaySinh,
        bn.SDT AS SoDienThoai,
        bn.GioiTinh,
        h.LyDoKham,
        p.NgayLapPhieu,
        p.ChanDoan,
        hd.MaHoaDon
    FROM HenKhamBenh h
    INNER JOIN PhieuKhamBenh p 
        ON h.MaBenhNhan = p.MaBenhNhan 
        AND h.NgayKham = p.NgayKham
    INNER JOIN BenhNhan bn ON h.MaBenhNhan = bn.MaBenhNhan
    INNER JOIN NhanVien nv ON h.MaBacSi = nv.MaNhanVien
    LEFT JOIN HoaDon hd ON p.MaPhieuKham = hd.MaPhieuKham
    WHERE nv.RoleID = 'DOCTOR' OR nv.RoleID = 'BS'
    ORDER BY p.NgayLapPhieu DESC
""";


        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                MedicalReportModel report = new MedicalReportModel();
                report.setMaKhamBenh(rs.getString("MaKhamBenh"));
                report.setMaPhieuKham(rs.getString("MaPhieuKham"));
                report.setMaBenhNhan(rs.getString("MaBenhNhan"));
                report.setMaBacSi(rs.getString("MaBacSi"));
                report.setHoTen(rs.getString("HoTenBenhNhan"));
                report.setTenBacSi(rs.getString("TenBacSi"));

                Date ngaySinh = rs.getDate("NgaySinh");
                if (ngaySinh != null) {
                    report.setNgaySinh(ngaySinh.toLocalDate());
                }

                report.setSoDienThoai(rs.getString("SoDienThoai"));
                report.setGioiTinh(rs.getString("GioiTinh"));
                report.setLyDoKham(rs.getString("LyDoKham"));

                Timestamp ngayLap = rs.getTimestamp("NgayLapPhieu");
                if (ngayLap != null) {
                    report.setNgayKham(ngayLap.toLocalDateTime());
                }

                report.setChanDoan(rs.getString("ChanDoan"));

                // Tạo BillModel nếu có thông tin tiền khám
                String maHoaDon = rs.getString("MaHoaDon");
                if (maHoaDon != null && !maHoaDon.isEmpty()) {
                    BillModel bill = BillDAO.getBillById(maHoaDon);
                    report.setHoaDon(bill);
                }

                reports.add(report);
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khi lấy danh sách phiếu khám bệnh: " + e.getMessage());
        }

        return reports;
    }

    // READ - Lấy medical report theo ID
    public static MedicalReportModel getMedicalReportById(String maKhamBenh) {
        String sql = """
    SELECT 
        h.MaKhamBenh,
        p.MaPhieuKham,
        h.MaBenhNhan,
        h.MaBacSi,
        CONCAT(bn.Ho, ' ', bn.Ten) AS HoTenBenhNhan,
        CONCAT(nv.Ho, ' ', nv.Ten) AS TenBacSi,
        bn.NgaySinh,
        bn.SDT AS SoDienThoai,
        bn.GioiTinh,
        h.LyDoKham,
        p.NgayLapPhieu,
        p.ChanDoan,
        hd.MaHoaDon
    FROM HenKhamBenh h
    INNER JOIN PhieuKhamBenh p 
        ON h.MaBenhNhan = p.MaBenhNhan 
        AND h.NgayKham = p.NgayKham
    INNER JOIN BenhNhan bn ON h.MaBenhNhan = bn.MaBenhNhan
    INNER JOIN NhanVien nv ON h.MaBacSi = nv.MaNhanVien
    LEFT JOIN HoaDon hd ON p.MaPhieuKham = hd.MaPhieuKham
    WHERE h.MaKhamBenh = ? AND nv.RoleID = 'DOCTOR'
    ORDER BY p.NgayLapPhieu DESC
""";



        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, maKhamBenh);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    MedicalReportModel report = new MedicalReportModel();
                    report.setMaKhamBenh(rs.getString("MaKhamBenh"));
                    report.setMaPhieuKham(rs.getString("MaPhieuKham"));
                    report.setMaBenhNhan(rs.getString("MaBenhNhan"));
                    report.setMaBacSi(rs.getString("MaBacSi"));
                    report.setHoTen(rs.getString("HoTenBenhNhan"));
                    report.setTenBacSi(rs.getString("TenBacSi"));

                    Date ngaySinh = rs.getDate("NgaySinh");
                    if (ngaySinh != null) {
                        report.setNgaySinh(ngaySinh.toLocalDate());
                    }

                    report.setSoDienThoai(rs.getString("SoDienThoai"));
                    report.setGioiTinh(rs.getString("GioiTinh"));
                    report.setLyDoKham(rs.getString("LyDoKham"));

                    Timestamp ngayLap = rs.getTimestamp("NgayLapPhieu");
                    if (ngayLap != null) {
                        report.setNgayKham(ngayLap.toLocalDateTime());
                    }

                    report.setChanDoan(rs.getString("ChanDoan"));

                    // Tạo BillModel nếu có thông tin tiền khám
                    String maHoaDon = rs.getString("MaHoaDon");
                    if (maHoaDon != null && !maHoaDon.isEmpty()) {
                        BillModel bill = BillDAO.getBillById(maHoaDon);
                        report.setHoaDon(bill);
                    }

                    return report;
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khi lấy phiếu khám bệnh theo ID: " + e.getMessage());
        }

        return null;
    }
    public static List<MedicalReportModel> getMedicalReportsByPatientId(String maBenhNhan) {
        List<MedicalReportModel> reports = new ArrayList<>();

        String sql = """
    SELECT 
        h.MaKhamBenh,
        p.MaPhieuKham,
        h.MaBenhNhan,
        h.MaBacSi,
        CONCAT(bn.Ho, ' ', bn.Ten) AS HoTenBenhNhan,
        CONCAT(nv.Ho, ' ', nv.Ten) AS TenBacSi,
        bn.NgaySinh,
        bn.SDT AS SoDienThoai,
        bn.GioiTinh,
        h.LyDoKham,
        p.NgayLapPhieu,
        p.ChanDoan,
        hd.MaHoaDon
    FROM HenKhamBenh h
    INNER JOIN PhieuKhamBenh p 
        ON h.MaBenhNhan = p.MaBenhNhan 
        AND h.NgayKham = p.NgayKham
    INNER JOIN BenhNhan bn ON h.MaBenhNhan = bn.MaBenhNhan
    INNER JOIN NhanVien nv ON h.MaBacSi = nv.MaNhanVien
    LEFT JOIN HoaDon hd ON p.MaPhieuKham = hd.MaPhieuKham
    WHERE h.MaBenhNhan = ? AND nv.RoleID = 'DOCTOR'
    ORDER BY p.NgayLapPhieu DESC
""";


        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, maBenhNhan);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    MedicalReportModel report = new MedicalReportModel();
                    report.setMaKhamBenh(rs.getString("MaKhamBenh"));
                    report.setMaPhieuKham(rs.getString("MaPhieuKham"));
                    report.setMaBenhNhan(rs.getString("MaBenhNhan"));
                    report.setMaBacSi(rs.getString("MaBacSi"));
                    report.setHoTen(rs.getString("HoTenBenhNhan"));
                    report.setTenBacSi(rs.getString("TenBacSi"));

                    Date ngaySinh = rs.getDate("NgaySinh");
                    if (ngaySinh != null) {
                        report.setNgaySinh(ngaySinh.toLocalDate());
                    }

                    report.setSoDienThoai(rs.getString("SoDienThoai"));
                    report.setGioiTinh(rs.getString("GioiTinh"));
                    report.setLyDoKham(rs.getString("LyDoKham"));

                    Timestamp ngayLap = rs.getTimestamp("NgayLapPhieu");
                    if (ngayLap != null) {
                        report.setNgayKham(ngayLap.toLocalDateTime());
                    }

                    report.setChanDoan(rs.getString("ChanDoan"));

                    String maHoaDon = rs.getString("MaHoaDon");
                    if (maHoaDon != null && !maHoaDon.isEmpty()) {
                        BillModel bill = BillDAO.getBillById(maHoaDon);
                        report.setHoaDon(bill);
                    }

                    reports.add(report);
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khi lấy medical reports: " + e.getMessage());
        }

        return reports;
    }

    public static List<MedicalReportModel> getMedicalReportsByDate(LocalDate date) {
        List<MedicalReportModel> reports = new ArrayList<>();

        String sql = """
    SELECT 
        h.MaKhamBenh,
        p.MaPhieuKham,
        h.MaBenhNhan,
        h.MaBacSi,
        CONCAT(bn.Ho, ' ', bn.Ten) AS HoTenBenhNhan,
        CONCAT(nv.Ho, ' ', nv.Ten) AS TenBacSi,
        bn.NgaySinh,
        bn.SDT AS SoDienThoai,
        bn.GioiTinh,
        h.LyDoKham,
        p.KetQuaKham,
        p.ChanDoan,
        p.DieuTri,
        p.TienKham,
        p.NgayKham,
        hd.MaHoaDon
    FROM HenKhamBenh h
    INNER JOIN PhieuKhamBenh p 
        ON h.MaBenhNhan = p.MaBenhNhan 
        AND h.NgayKham = p.NgayKham
    INNER JOIN BenhNhan bn ON h.MaBenhNhan = bn.MaBenhNhan
    INNER JOIN NhanVien nv ON h.MaBacSi = nv.MaNhanVien
    LEFT JOIN HoaDon hd ON p.MaPhieuKham = hd.MaPhieuKham
    WHERE p.NgayKham = ? AND nv.RoleID = 'DOCTOR'
    ORDER BY p.NgayKham DESC
    LIMIT 40
""";


        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setDate(1, Date.valueOf(date));

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    MedicalReportModel report = new MedicalReportModel();
                    report.setMaKhamBenh(rs.getString("MaKhamBenh"));
                    report.setMaPhieuKham(rs.getString("MaPhieuKham"));
                    report.setMaBenhNhan(rs.getString("MaBenhNhan"));
                    report.setMaBacSi(rs.getString("MaBacSi"));
                    report.setHoTen(rs.getString("HoTenBenhNhan"));
                    report.setTenBacSi(rs.getString("TenBacSi"));

                    Date ngaySinh = rs.getDate("NgaySinh");
                    if (ngaySinh != null) {
                        report.setNgaySinh(ngaySinh.toLocalDate());
                    }

                    report.setSoDienThoai(rs.getString("SoDienThoai"));
                    report.setGioiTinh(rs.getString("GioiTinh"));
                    report.setLyDoKham(rs.getString("LyDoKham"));
                    report.setKetQuaKham(rs.getString("KetQuaKham"));
                    report.setChanDoan(rs.getString("ChanDoan"));
                    report.setDieuTri(rs.getString("DieuTri"));
                    report.setTienKham(rs.getDouble("TienKham"));

                    Timestamp ngayKham = rs.getTimestamp("NgayKham");
                    if (ngayKham != null) {
                        report.setNgayKham(ngayKham.toLocalDateTime());
                    }

                    String maHoaDon = rs.getString("MaHoaDon");
                    if (maHoaDon != null && !maHoaDon.isEmpty()) {
                        BillModel bill = BillDAO.getBillById(maHoaDon);
                        report.setHoaDon(bill);
                    }

                    reports.add(report);
                }
            }

        } catch (SQLException e) {
            System.err.println("Lỗi khi lấy danh sách phiếu khám bệnh theo ngày: " + e.getMessage());
        }

        return reports;
    }


    // UPDATE - Cập nhật medical report
    public static boolean updatePhieuKhamBenh(MedicalReportModel medicalReport, LocalDateTime ngayKham, LocalDateTime ngayLapPhieu, String dieuTri, String ketQuaKham, double tienKham) {
        String updatePhieuKham = "UPDATE PhieuKhamBenh SET MaBenhNhan = ?, NgayKham = ?, NgayLapPhieu = ?, ChanDoan = ?, KetQuaKham = ?, DieuTri = ?, TienKham = ?, MaBacSi = ? " +
                "WHERE MaPhieuKham = ?";

        try (Connection conn = DatabaseConnector.connect()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement stmtPhieu = conn.prepareStatement(updatePhieuKham)) {
                    stmtPhieu.setString(1, medicalReport.getMaBenhNhan());
                    stmtPhieu.setDate(2, Date.valueOf(ngayKham.toLocalDate()));
                    stmtPhieu.setTimestamp(3, Timestamp.valueOf(ngayLapPhieu));
                    stmtPhieu.setString(4, medicalReport.getChanDoan());
                    stmtPhieu.setString(5, ketQuaKham);
                    stmtPhieu.setString(6, dieuTri);
                    stmtPhieu.setDouble(7, tienKham);
                    stmtPhieu.setString(8, medicalReport.getMaBacSi());
                    stmtPhieu.setString(9, medicalReport.getMaPhieuKham()); // WHERE condition

                    int result = stmtPhieu.executeUpdate();
                    conn.commit();
                    return result > 0;
                }
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khi cập nhật phiếu khám bệnh: " + e.getMessage());
        }
        return false;
    }

    // DELETE - Xóa medical report
    public static boolean deleteMedicalReport(String maKhamBenh) {
        String deletePhieuKham = "DELETE FROM PhieuKhamBenh WHERE MaPhieuKham = ?";

        try (Connection conn = DatabaseConnector.connect()) {
            conn.setAutoCommit(false);
            try {
                // Delete PhieuKhamBenh first (foreign key constraint)
                try (PreparedStatement stmtPhieu = conn.prepareStatement(deletePhieuKham)) {
                    stmtPhieu.setString(1, maKhamBenh);
                    int result = stmtPhieu.executeUpdate();
                    conn.commit();
                    return result > 0;
                }
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khi xóa phiếu khám bệnh: " + e.getMessage());
        }
        return false;
    }

    public static MedicalReportModel getByMaPhieuKham(String maPhieuKham) {
        String sql = "SELECT * FROM PhieuKhamBenh WHERE MaPhieuKham = ?";
        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, maPhieuKham);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    MedicalReportModel report = new MedicalReportModel();
                    report.setMaPhieuKham(rs.getString("MaPhieuKham"));
                    // Có thể set thêm các trường khác nếu cần
                    return report;
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khi kiểm tra mã phiếu khám: " + e.getMessage());
        }
        return null;
    }

    // Phương thức mới: Lấy đầy đủ thông tin phiếu khám bệnh bao gồm hóa đơn và đơn thuốc
    public static MedicalReportModel getCompleteMedicalReportByMaKhamBenh(String maKhamBenh) {
        String sql = """
                SELECT 
                    h.MaKhamBenh,
                    p.MaPhieuKham,
                    h.MaBenhNhan,
                    COALESCE(p.MaBacSi, h.MaBacSi) AS MaBacSi,
                    CONCAT(bn.Ho, ' ', bn.Ten) as HoTenBenhNhan,
                    CONCAT(nv.Ho, ' ', nv.Ten) as TenBacSi,
                    bn.NgaySinh,
                    bn.SDT as SoDienThoai,
                    bn.GioiTinh,
                    h.LyDoKham,
                    p.NgayKham,
                    p.NgayLapPhieu,
                    p.ChanDoan,
                    p.KetQuaKham,
                    p.DieuTri,
                    p.TienKham,
                    hd.MaHoaDon,
                    hd.TenHoaDon,
                    hd.NgayLapHoaDon,
                    hd.GiaTien as TongTienHoaDon,
                    hd.TrangThai,
                    dt.MaDonThuoc,
                    dt.NgayLapDon
                FROM HenKhamBenh h
                INNER JOIN PhieuKhamBenh p ON h.MaBenhNhan = p.MaBenhNhan AND h.NgayKham = p.NgayKham
                INNER JOIN BenhNhan bn ON h.MaBenhNhan = bn.MaBenhNhan
                LEFT JOIN NhanVien nv ON nv.MaNhanVien = COALESCE(p.MaBacSi, h.MaBacSi)
                LEFT JOIN HoaDon hd ON p.MaPhieuKham = hd.MaPhieuKham
                LEFT JOIN DonThuoc dt ON p.MaPhieuKham = dt.MaPhieuKham
                WHERE h.MaKhamBenh = ?
                ORDER BY hd.NgayLapHoaDon DESC NULLS LAST
                LIMIT 1
            """;

        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, maKhamBenh);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    MedicalReportModel report = new MedicalReportModel();
                    
                    // Thông tin cơ bản
                    report.setMaKhamBenh(rs.getString("MaKhamBenh"));
                    report.setMaPhieuKham(rs.getString("MaPhieuKham"));
                    report.setMaBenhNhan(rs.getString("MaBenhNhan"));
                    report.setMaBacSi(rs.getString("MaBacSi"));
                    report.setHoTen(rs.getString("HoTenBenhNhan"));
                    report.setTenBacSi(rs.getString("TenBacSi"));
                    report.setLyDoKham(rs.getString("LyDoKham"));
                    report.setChanDoan(rs.getString("ChanDoan"));
                    report.setKetQuaKham(rs.getString("KetQuaKham"));
                    report.setDieuTri(rs.getString("DieuTri"));
                    report.setTienKham(rs.getDouble("TienKham"));

                    // Thông tin bệnh nhân
                    Date ngaySinh = rs.getDate("NgaySinh");
                    if (ngaySinh != null) {
                        report.setNgaySinh(ngaySinh.toLocalDate());
                    }
                    report.setSoDienThoai(rs.getString("SoDienThoai"));
                    report.setGioiTinh(rs.getString("GioiTinh"));

                    // Thông tin ngày (NgayKham la ngay cua luot kham, dung de noi voi HenKhamBenh)
                    Date ngayKham = rs.getDate("NgayKham");
                    if (ngayKham != null) {
                        report.setNgayKham(ngayKham.toLocalDate());
                    }
                    
                    // Ngày lập phiếu - sử dụng trường ngayLap trong MedicalReportModel
                    Timestamp ngayLapPhieu = rs.getTimestamp("NgayLapPhieu");
                    if (ngayLapPhieu != null) {
                        report.setNgayLap(ngayLapPhieu.toLocalDateTime());
                    }

                    // Tạo BillModel nếu có hóa đơn
                    String maHoaDon = rs.getString("MaHoaDon");
                    if (maHoaDon != null && !maHoaDon.isEmpty()) {
                        BillModel bill = new BillModel();
                        bill.setMaHoaDon(maHoaDon);
                        bill.setMaPhieuKham(rs.getString("MaPhieuKham"));
                        bill.setMaDonThuoc(rs.getString("MaDonThuoc"));
                        bill.setTienKham(rs.getDouble("TienKham"));
                        bill.setTongTien(rs.getDouble("TongTienHoaDon"));
                        bill.setTrangThai(rs.getString("TrangThai"));
                        
                        Timestamp ngayLapHoaDon = rs.getTimestamp("NgayLapHoaDon");
                        if (ngayLapHoaDon != null) {
                            bill.setNgayLapDon(ngayLapHoaDon.toLocalDateTime());
                        }

                        // Lấy danh sách thuốc từ đơn thuốc (DonThuocDAO quản lý đơn thuốc)
                        String maDonThuoc = rs.getString("MaDonThuoc");
                        bill.setDanhSachThuoc(DonThuocDAO.getItemsByDonThuoc(maDonThuoc));

                        report.setHoaDon(bill);
                    }

                    return report;
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khi lấy phiếu khám bệnh đầy đủ: " + e.getMessage());
            e.printStackTrace();
        }

        return null;
    }

    public static int getNextIdNumber(String prefix) {
        String sql = "SELECT MaPhieuKham " +
                "FROM PhieuKhamBenh " +
                "WHERE MaPhieuKham LIKE ? " +
                "AND MaPhieuKham ~ ? " +
                "ORDER BY CAST(SUBSTRING(MaPhieuKham FROM ?) AS INTEGER) DESC " +
                "LIMIT 1";

        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, prefix + "%");
            stmt.setString(2, "^" + prefix + "[0-9]+$");
            stmt.setString(3, String.format("^.{%d}(\\d+)$", prefix.length()));

            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                String id = rs.getString("MaPhieuKham");
                if (id != null && id.startsWith(prefix)) {
                    try {
                        String numberPart = id.substring(prefix.length());
                        if (numberPart.matches("\\d+")) {
                            int currentNumber = Integer.parseInt(numberPart);
                            System.out.println("Found max MaPhieuKham: " + id + ", number: " + currentNumber);
                            return currentNumber + 1;
                        }
                    } catch (NumberFormatException e) {
                        System.out.println("Error parsing number from: " + id);
                    }
                }
            }

            System.out.println("No existing MaPhieuKham found for prefix: " + prefix);
            return 1;

        } catch (Exception e) {
            e.printStackTrace();
            System.out.println("Error in getNextIdNumber (MedicalReportDAO): " + e.getMessage());
            return 1;
        }
    }

    // ===================== UC10 - Lap phieu kham tu danh sach kham =====================

    /**
     * Thong tin de lap phieu kham moi tu mot dong trong danh sach kham (HenKhamBenh):
     * benh nhan, ly do kham, ngay kham va bac si duoc phan cong.
     */
    public static MedicalReportModel getDraftForAppointment(String maKhamBenh) {
        String sql = """
            SELECT h.MaKhamBenh, h.MaBenhNhan, h.LyDoKham, h.NgayKham, h.MaBacSi,
                   CONCAT(bn.Ho, ' ', bn.Ten) AS HoTenBenhNhan,
                   bn.NgaySinh, bn.SDT, bn.GioiTinh,
                   CONCAT(nv.Ho, ' ', nv.Ten) AS TenBacSi
            FROM HenKhamBenh h
            JOIN BenhNhan bn ON bn.MaBenhNhan = h.MaBenhNhan
            LEFT JOIN NhanVien nv ON nv.MaNhanVien = h.MaBacSi
            WHERE h.MaKhamBenh = ?
        """;
        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, maKhamBenh);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                MedicalReportModel report = new MedicalReportModel();
                report.setMaKhamBenh(rs.getString("MaKhamBenh"));
                report.setMaBenhNhan(rs.getString("MaBenhNhan"));
                report.setHoTen(rs.getString("HoTenBenhNhan").trim());
                Date ngaySinh = rs.getDate("NgaySinh");
                report.setNgaySinh(ngaySinh == null ? null : ngaySinh.toLocalDate());
                report.setSoDienThoai(rs.getString("SDT"));
                report.setGioiTinh(rs.getString("GioiTinh"));
                report.setLyDoKham(rs.getString("LyDoKham"));
                report.setNgayKham(rs.getDate("NgayKham").toLocalDate());
                report.setMaBacSi(rs.getString("MaBacSi"));
                String tenBacSi = rs.getString("TenBacSi");
                report.setTenBacSi(tenBacSi == null ? "" : tenBacSi.trim());
                return report;
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khi lấy thông tin lượt khám: " + e.getMessage());
        }
        return null;
    }

    /**
     * Phieu kham noi voi luot kham qua cap (MaBenhNhan, NgayKham), nen moi benh nhan chi co
     * mot phieu moi ngay. Tra ve ma phieu da co, null neu chua co.
     */
    public static String findReportOfPatientOnDate(Connection conn, String maBenhNhan, LocalDate ngayKham)
            throws SQLException {
        String sql = "SELECT MaPhieuKham FROM PhieuKhamBenh WHERE MaBenhNhan = ? AND NgayKham = ? LIMIT 1";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, maBenhNhan);
            stmt.setDate(2, Date.valueOf(ngayKham));
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    /** Them phieu kham trong transaction cua ExamService. */
    public static void insert(Connection conn, MedicalReportModel report) throws SQLException {
        String sql = "INSERT INTO PhieuKhamBenh (MaPhieuKham, MaBenhNhan, NgayKham, NgayLapPhieu, ChanDoan, "
                + "KetQuaKham, DieuTri, TienKham, MaBacSi) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, report.getMaPhieuKham());
            stmt.setString(2, report.getMaBenhNhan());
            stmt.setDate(3, Date.valueOf(report.getNgayKham()));
            stmt.setTimestamp(4, Timestamp.valueOf(report.getNgayLap()));
            stmt.setString(5, report.getChanDoan());
            stmt.setString(6, report.getKetQuaKham());
            stmt.setString(7, report.getDieuTri());
            stmt.setDouble(8, report.getTienKham() == null ? 0 : report.getTienKham());
            stmt.setString(9, report.getMaBacSi());
            stmt.executeUpdate();
        }
    }

    /**
     * Sua phieu kham: chi sua noi dung kham. Khong doi benh nhan, ngay kham, ngay lap va tien kham
     * (tien kham da chot luc lap phieu theo QD4).
     */
    public static boolean updateContent(Connection conn, MedicalReportModel report) throws SQLException {
        String sql = "UPDATE PhieuKhamBenh SET ChanDoan = ?, KetQuaKham = ?, DieuTri = ?, MaBacSi = ? "
                + "WHERE MaPhieuKham = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, report.getChanDoan());
            stmt.setString(2, report.getKetQuaKham());
            stmt.setString(3, report.getDieuTri());
            stmt.setString(4, report.getMaBacSi());
            stmt.setString(5, report.getMaPhieuKham());
            return stmt.executeUpdate() > 0;
        }
    }

    /** Trieu chung nhap tren phieu duoc luu vao LyDoKham cua luot kham (bang PhieuKhamBenh khong co cot rieng). */
    public static void updateAppointmentReason(Connection conn, String maKhamBenh, String lyDoKham) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("UPDATE HenKhamBenh SET LyDoKham = ? WHERE MaKhamBenh = ?")) {
            stmt.setString(1, lyDoKham);
            stmt.setString(2, maKhamBenh);
            stmt.executeUpdate();
        }
    }
}
