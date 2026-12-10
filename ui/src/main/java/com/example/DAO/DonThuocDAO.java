package com.example.DAO;

import com.example.model.DonThuocModel;
import com.example.model.MedicineModel;
import com.example.utils.DatabaseConnector;
import com.example.utils.IdGenerator;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * UC11 - Lap don thuoc.
 * Day la noi DUY NHAT doc/ghi DonThuoc va CTDonThuoc (BillDAO chi lo HoaDon).
 * Ton kho chi bi tru khi luu phieu kham (ExamService.saveExam), trong cung transaction
 * voi phieu kham va hoa don, nen huy phieu hoac luu loi thi ton kho khong doi.
 */
public class DonThuocDAO {

    public static int getNextIdNumber(String prefix) {
        String sql = """
        SELECT MaDonThuoc
        FROM DonThuoc
        WHERE MaDonThuoc LIKE ?
          AND MaDonThuoc ~ ?
        ORDER BY CAST(SUBSTRING(MaDonThuoc FROM ?) AS INTEGER) DESC
        LIMIT 1
    """;

        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, prefix + "%");
            stmt.setString(2, "^" + prefix + "[0-9]+$"); // e.g., ^DT[0-9]+$
            stmt.setString(3, String.format("^.{%d}(\\d+)$", prefix.length())); // e.g., ^.{2}(\d+)$

            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                String maDonThuoc = rs.getString("MaDonThuoc");
                if (maDonThuoc != null && maDonThuoc.startsWith(prefix)) {
                    String numberPart = maDonThuoc.substring(prefix.length());
                    if (numberPart.matches("\\d+")) {
                        int currentNumber = Integer.parseInt(numberPart);
                        System.out.println("Found max MaDonThuoc: " + maDonThuoc + " → next: " + (currentNumber + 1));
                        return currentNumber + 1;
                    }
                }
            }

            System.out.println("No existing MaDonThuoc found with prefix: " + prefix);
            return 1;

        } catch (Exception e) {
            e.printStackTrace();
            System.out.println("Error in getNextIdNumber: " + e.getMessage());
            return 1;
        }
    }


    public static boolean insert(DonThuocModel dt) {
        String sql = "INSERT INTO DonThuoc (MaDonThuoc, MaPhieuKham, NgayLapDon) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, dt.getMaDonThuoc());
            stmt.setString(2, dt.getMaPhieuKham());
            stmt.setTimestamp(3, Timestamp.valueOf(dt.getNgayLapDon()));
            return stmt.executeUpdate() > 0;
        } catch (Exception e) {
            e.printStackTrace();
        }
        return false;
    }

    public static List<DonThuocModel> getAll() {
        List<DonThuocModel> list = new ArrayList<>();
        String sql = "SELECT * FROM DonThuoc";
        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                DonThuocModel dt = new DonThuocModel(
                        rs.getString("MaDonThuoc"),
                        rs.getString("MaPhieuKham"),
                        rs.getTimestamp("NgayLapDon").toLocalDateTime()
                );
                list.add(dt);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    /** Ma don thuoc cua phieu kham, null neu phieu chua co don. */
    public static String findByPhieuKham(Connection conn, String maPhieuKham) throws SQLException {
        String sql = "SELECT MaDonThuoc FROM DonThuoc WHERE MaPhieuKham = ? ORDER BY NgayLapDon LIMIT 1";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, maPhieuKham);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    /** Danh sach thuoc da ke cho phieu kham (dung de hien thi), rong neu chua co don. */
    public static List<MedicineModel> getItemsByPhieuKham(String maPhieuKham) {
        try (Connection conn = DatabaseConnector.connect()) {
            String maDonThuoc = findByPhieuKham(conn, maPhieuKham);
            return maDonThuoc == null ? new ArrayList<>() : getItems(conn, maDonThuoc);
        } catch (SQLException e) {
            System.err.println("Lỗi khi lấy đơn thuốc của phiếu khám: " + e.getMessage());
        }
        return new ArrayList<>();
    }

    public static List<MedicineModel> getItemsByDonThuoc(String maDonThuoc) {
        if (maDonThuoc == null) {
            return new ArrayList<>();
        }
        try (Connection conn = DatabaseConnector.connect()) {
            return getItems(conn, maDonThuoc);
        } catch (SQLException e) {
            System.err.println("Lỗi khi lấy chi tiết đơn thuốc: " + e.getMessage());
        }
        return new ArrayList<>();
    }

    /** GiaTien trong CTDonThuoc la don gia tai thoi diem ke don (khong doi khi gia thuoc thay doi). */
    public static List<MedicineModel> getItems(Connection conn, String maDonThuoc) throws SQLException {
        List<MedicineModel> items = new ArrayList<>();
        String sql = """
            SELECT t.MaThuoc, t.TenThuoc, t.CongDung, t.DonVi, t.TrangThai,
                   ct.SoLuong, ct.GiaTien, ct.HuongDanSuDung
            FROM CTDonThuoc ct
            JOIN Thuoc t ON ct.MaThuoc = t.MaThuoc
            WHERE ct.MaDonThuoc = ?
            ORDER BY t.TenThuoc
        """;
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, maDonThuoc);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    MedicineModel item = new MedicineModel(
                            rs.getString("MaThuoc"),
                            rs.getString("TenThuoc"),
                            rs.getString("CongDung"),
                            rs.getInt("SoLuong"),
                            rs.getDouble("GiaTien"),
                            rs.getString("DonVi"),
                            rs.getString("HuongDanSuDung"),
                            rs.getString("TrangThai"));
                    items.add(item);
                }
            }
        }
        return items;
    }

    /** Tao don thuoc moi cho phieu kham, tra ve ma don (DT0001...). */
    public static String create(Connection conn, String maPhieuKham, LocalDateTime ngayLapDon) throws SQLException {
        String maDonThuoc = IdGenerator.next(conn, "DonThuoc", "MaDonThuoc", "DT", 4);
        String sql = "INSERT INTO DonThuoc (MaDonThuoc, MaPhieuKham, NgayLapDon) VALUES (?, ?, ?)";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, maDonThuoc);
            stmt.setString(2, maPhieuKham);
            stmt.setTimestamp(3, Timestamp.valueOf(ngayLapDon));
            stmt.executeUpdate();
        }
        return maDonThuoc;
    }

    /**
     * Tra lai ton kho cho cac thuoc dang co trong don roi xoa chi tiet don.
     * Dung khi sua phieu kham: hoan lai so cu, sau do tru lai theo don moi.
     */
    public static void restoreStockAndClearItems(Connection conn, String maDonThuoc) throws SQLException {
        String restore = """
            UPDATE Thuoc t SET SoLuong = t.SoLuong + ct.SoLuong
            FROM CTDonThuoc ct
            WHERE ct.MaThuoc = t.MaThuoc AND ct.MaDonThuoc = ?
        """;
        try (PreparedStatement stmt = conn.prepareStatement(restore)) {
            stmt.setString(1, maDonThuoc);
            stmt.executeUpdate();
        }
        try (PreparedStatement stmt = conn.prepareStatement("DELETE FROM CTDonThuoc WHERE MaDonThuoc = ?")) {
            stmt.setString(1, maDonThuoc);
            stmt.executeUpdate();
        }
    }

    /**
     * Tru ton kho cua mot thuoc. Chi tru khi con du hang (SoLuong >= so can), nen nhieu nguoi
     * ke cung luc cung khong lam ton kho bi am.
     * @return false neu ton kho khong du (hoac thuoc khong ton tai)
     */
    public static boolean reduceStock(Connection conn, String maThuoc, int soLuong) throws SQLException {
        String sql = "UPDATE Thuoc SET SoLuong = SoLuong - ? WHERE MaThuoc = ? AND SoLuong >= ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, soLuong);
            stmt.setString(2, maThuoc);
            stmt.setInt(3, soLuong);
            return stmt.executeUpdate() > 0;
        }
    }

    public static void insertItem(Connection conn, String maDonThuoc, MedicineModel item) throws SQLException {
        String sql = "INSERT INTO CTDonThuoc (MaDonThuoc, MaThuoc, SoLuong, GiaTien, HuongDanSuDung) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, maDonThuoc);
            stmt.setString(2, item.getMaThuoc());
            stmt.setInt(3, item.getSoLuong());
            stmt.setDouble(4, item.getGiaTien());
            stmt.setString(5, item.getHuongDanSuDung());
            stmt.executeUpdate();
        }
    }

    /** Ton kho hien tai cua thuoc (doc trong transaction), -1 neu khong tim thay. */
    public static int currentStock(Connection conn, String maThuoc) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("SELECT SoLuong FROM Thuoc WHERE MaThuoc = ?")) {
            stmt.setString(1, maThuoc);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getInt(1) : -1;
            }
        }
    }

    /** Xoa don thuoc rong (HoaDon.MaDonThuoc phai duoc bo tham chieu truoc). */
    public static void delete(Connection conn, String maDonThuoc) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("DELETE FROM DonThuoc WHERE MaDonThuoc = ?")) {
            stmt.setString(1, maDonThuoc);
            stmt.executeUpdate();
        }
    }
}
