package com.example.DAO;

import com.example.model.BillModel;
import com.example.utils.DatabaseConnector;
import com.example.model.FilterDate;
import com.example.model.MedicineModel;
import com.example.utils.IdGenerator;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * UC09 - Lap hoa don thanh toan. Moi phieu kham co dung mot hoa don.
 * Hoa don duoc tao (chua thanh toan) khi luu phieu kham, sau do y ta/admin bam "Thanh toan".
 * Tong tien = tien kham + tien thuoc (tong SoLuong * GiaTien trong CTDonThuoc).
 */
public class BillDAO {
    public static final String STATUS_UNPAID = "Chưa thanh toán";
    public static final String STATUS_PAID = "Đã thanh toán";
    /** Trang thai cu (truoc khi co buoc thanh toan), van coi la chua thanh toan. */
    public static final String STATUS_LEGACY_SAVED = "Đã lưu";

    public static boolean isPaid(String trangThai) {
        return STATUS_PAID.equalsIgnoreCase(trangThai == null ? "" : trangThai.trim());
    }

    // CREATE - Thêm hóa đơn mới
    public static boolean insertBill(BillModel bill, String tenHoaDon, LocalDateTime ngayLapHoaDon) {
        String sql = "INSERT INTO HoaDon (MaHoaDon, TenHoaDon, MaDonThuoc, MaPhieuKham, NgayLapHoaDon, GiaTien, TrangThai) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, bill.getMaHoaDon());
            stmt.setString(2, tenHoaDon);
            stmt.setString(3, bill.getMaDonThuoc());
            stmt.setString(4, bill.getMaPhieuKham());
            stmt.setTimestamp(5, Timestamp.valueOf(ngayLapHoaDon));
            stmt.setDouble(6, bill.getTongTien());
            stmt.setString(7, bill.getTrangThai());

            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Lỗi khi thêm hóa đơn: " + e.getMessage());
        }
        return false;
    }

    // READ - Lấy hóa đơn theo mã
    public static BillModel getBillById(String maHoaDon) {
        String sql = "SELECT h.MaHoaDon, h.MaPhieuKham, h.MaDonThuoc, pk.TienKham, h.TrangThai, h.NgayLapHoaDon as NgayLapDon, h.GiaTien " +
                "FROM HoaDon h JOIN PhieuKhamBenh pk ON h.MaPhieuKham = pk.MaPhieuKham " +
                "WHERE h.MaHoaDon = ?";

        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, maHoaDon);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    BillModel bill = new BillModel();
                    bill.setMaHoaDon(rs.getString("MaHoaDon"));
                    bill.setMaDonThuoc(rs.getString("MaDonThuoc"));
                    bill.setMaPhieuKham(rs.getString("MaPhieuKham"));
                    bill.setTienKham(rs.getDouble("TienKham"));
                    bill.setTrangThai(rs.getString("TrangThai"));
                    Timestamp ngayLapDon = rs.getTimestamp("NgayLapDon");
                    bill.setNgayLapDon(ngayLapDon == null ? null : ngayLapDon.toLocalDateTime());

                    // Lấy danh sách thuốc
                    List<MedicineModel> danhSachThuoc = getMedicinesByDonThuoc(bill.getMaDonThuoc());
                    bill.setDanhSachThuoc(danhSachThuoc);

                    // Lấy tổng tiền từ database thay vì tính toán
                    double tongTien = rs.getDouble("GiaTien");
                    bill.setTongTien(tongTien);

                    return bill;
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khi lấy hóa đơn theo ID: " + e.getMessage());
        }
        return null;
    }

    // READ - Lấy tất cả hóa đơn
    public static List<BillModel> getAllBills() {
        List<BillModel> bills = new ArrayList<>();
        String sql = "SELECT h.MaHoaDon, h.MaDonThuoc, pk.TienKham, h.TrangThai, h.NgayLapHoaDon as NgayLapDon, h.GiaTien " +
                "FROM HoaDon h JOIN PhieuKhamBenh pk ON h.MaPhieuKham = pk.MaPhieuKham " +
                "ORDER BY h.NgayLapHoaDon DESC";

        try (Connection conn = DatabaseConnector.connect();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                BillModel bill = new BillModel();
                bill.setMaHoaDon(rs.getString("MaHoaDon"));
                bill.setMaDonThuoc(rs.getString("MaDonThuoc"));
                bill.setTienKham(rs.getDouble("TienKham"));
                bill.setTrangThai(rs.getString("TrangThai"));
                Timestamp ngayLapDon = rs.getTimestamp("NgayLapDon");
                bill.setNgayLapDon(ngayLapDon == null ? null : ngayLapDon.toLocalDateTime());

                // Lấy danh sách thuốc
                List<MedicineModel> danhSachThuoc = getMedicinesByDonThuoc(bill.getMaDonThuoc());
                bill.setDanhSachThuoc(danhSachThuoc);

                // Lấy tổng tiền từ database thay vì tính toán
                double tongTien = rs.getDouble("GiaTien");
                bill.setTongTien(tongTien);

                bills.add(bill);
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khi lấy danh sách hóa đơn: " + e.getMessage());
        }
        return bills;
    }

    // UPDATE - Cập nhật hóa đơn
    public static boolean updateBill(BillModel bill) {
        String sql = "UPDATE HoaDon SET MaDonThuoc = ?, MaPhieuKham = ?, GiaTien = ?, TrangThai = ? WHERE MaHoaDon = ?";

        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, bill.getMaDonThuoc());
            stmt.setString(2, bill.getMaPhieuKham());
            stmt.setDouble(3, bill.getTongTien());
            stmt.setString(4, bill.getTrangThai());
            stmt.setString(5, bill.getMaHoaDon());

            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Lỗi khi cập nhật hóa đơn: " + e.getMessage());
        }
        return false;
    }

    // DELETE - Xóa hóa đơn
    public static boolean deleteBill(String maHoaDon) {
        String sql = "DELETE FROM HoaDon WHERE MaHoaDon = ?";

        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, maHoaDon);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Lỗi khi xóa hóa đơn: " + e.getMessage());
        }
        return false;
    }

    // Don thuoc do DonThuocDAO quan ly (UC11), BillDAO chi doc lai de hien thi.
    private static List<MedicineModel> getMedicinesByDonThuoc(String maDonThuoc) {
        return DonThuocDAO.getItemsByDonThuoc(maDonThuoc);
    }

    // Tính tổng hóa đơn
    public static double getTotalRevenue(FilterDate filterDate) {
        String sql = "";
        try (Connection conn = DatabaseConnector.connect()) {
            PreparedStatement stmt = null;

            switch (filterDate.getMode()) {
                case "Năm" -> {
                    sql = "SELECT SUM(GiaTien) AS TongTien FROM HoaDon WHERE EXTRACT(YEAR FROM NgayLapHoaDon) = ?";
                    stmt = conn.prepareStatement(sql);
                    stmt.setInt(1, filterDate.getYear().getValue());
                }
                case "Tháng" -> {
                    sql = "SELECT SUM(GiaTien) AS TongTien FROM HoaDon WHERE EXTRACT(MONTH FROM NgayLapHoaDon) = ? AND EXTRACT(YEAR FROM NgayLapHoaDon) = ?";
                    stmt = conn.prepareStatement(sql);
                    stmt.setInt(1, filterDate.getYearMonth().getMonthValue());
                    stmt.setInt(2, filterDate.getYearMonth().getYear());
                }
                case "Ngày" -> {
                    sql = "SELECT SUM(GiaTien) AS TongTien FROM HoaDon WHERE DATE(NgayLapHoaDon) = ?";
                    stmt = conn.prepareStatement(sql);
                    stmt.setDate(1, Date.valueOf(filterDate.getLocalDate()));
                }
            }

            if (stmt != null) {
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) return rs.getDouble("TongTien");
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khi tính tổng doanh thu: " + e.getMessage());
        }
        return 0.0;

    }

    //Lọc từ ngày đến ngày
    public static double getTotalRevenue(Connection conn, FilterDate filterDate) {
        String sql = "";
        try {
            PreparedStatement stmt = null;

            switch (filterDate.getMode()) {
                case "Năm" -> {
                    sql = "SELECT SUM(GiaTien) AS TongTien FROM HoaDon WHERE EXTRACT(YEAR FROM NgayLapHoaDon) = ?";
                    stmt = conn.prepareStatement(sql);
                    stmt.setInt(1, filterDate.getYear().getValue());
                }
                case "Tháng" -> {
                    sql = "SELECT SUM(GiaTien) AS TongTien FROM HoaDon WHERE EXTRACT(MONTH FROM NgayLapHoaDon) = ? AND EXTRACT(YEAR FROM NgayLapHoaDon) = ?";
                    stmt = conn.prepareStatement(sql);
                    stmt.setInt(1, filterDate.getYearMonth().getMonthValue());
                    stmt.setInt(2, filterDate.getYearMonth().getYear());
                }
                case "Ngày" -> {
                    sql = "SELECT SUM(GiaTien) AS TongTien FROM HoaDon WHERE DATE(NgayLapHoaDon) = ?";
                    stmt = conn.prepareStatement(sql);
                    stmt.setDate(1, Date.valueOf(filterDate.getLocalDate()));
                }
            }

            if (stmt != null) {
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) return rs.getDouble("TongTien");
                }
                stmt.close(); // đóng sớm cho chắc
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khi tính tổng doanh thu (conn): " + e.getMessage());
        }
        return 0.0;
    }

    public static List<Double> getTotalRevenueBetween(FilterDate from, FilterDate to) {
        List<Double> revenueList = new ArrayList<>();

        LocalDate start = from.getLocalDate();
        LocalDate end = to.getLocalDate();

        if (start == null || end == null) {
            throw new IllegalArgumentException("FilterDate phải ở chế độ 'Ngày'");
        }

        try (Connection conn = DatabaseConnector.connect()) {
            long daysBetween = ChronoUnit.DAYS.between(start, end);

            if (daysBetween <= 31) {
                for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
                    FilterDate filter = new FilterDate("Ngày", date.getDayOfMonth(), date.getMonthValue(), date.getYear());
                    revenueList.add(getTotalRevenue(conn, filter));
                }
            } else {
                YearMonth startMonth = YearMonth.from(start);
                YearMonth endMonth = YearMonth.from(end);
                for (YearMonth ym = startMonth; !ym.isAfter(endMonth); ym = ym.plusMonths(1)) {
                    FilterDate filter = new FilterDate("Tháng", 1, ym.getMonthValue(), ym.getYear());
                    revenueList.add(getTotalRevenue(conn, filter));
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khi truy xuất danh sách doanh thu: " + e.getMessage());
        }

        return revenueList;
    }

    /** Hoa don cua phieu kham (doc trong transaction), null neu chua co. */
    public static BillModel findByPhieuKham(Connection conn, String maPhieuKham) throws SQLException {
        String sql = """
            SELECT MaHoaDon, MaDonThuoc, MaPhieuKham, NgayLapHoaDon, GiaTien, TrangThai
            FROM HoaDon WHERE MaPhieuKham = ?
            ORDER BY NgayLapHoaDon DESC NULLS LAST
            LIMIT 1
        """;
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, maPhieuKham);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                BillModel bill = new BillModel();
                bill.setMaHoaDon(rs.getString("MaHoaDon"));
                bill.setMaDonThuoc(rs.getString("MaDonThuoc"));
                bill.setMaPhieuKham(rs.getString("MaPhieuKham"));
                Timestamp ngayLap = rs.getTimestamp("NgayLapHoaDon");
                bill.setNgayLapDon(ngayLap == null ? null : ngayLap.toLocalDateTime());
                bill.setTongTien(rs.getDouble("GiaTien"));
                bill.setTrangThai(rs.getString("TrangThai"));
                return bill;
            }
        }
    }

    /** Doc hoa don cua phieu kham kem danh sach thuoc, null neu chua co. */
    public static BillModel getBillByPhieuKham(String maPhieuKham) {
        try (Connection conn = DatabaseConnector.connect()) {
            BillModel bill = findByPhieuKham(conn, maPhieuKham);
            if (bill != null) {
                bill.setTienKham(getTienKham(conn, maPhieuKham));
                bill.setDanhSachThuoc(bill.getMaDonThuoc() == null
                        ? new ArrayList<>()
                        : DonThuocDAO.getItems(conn, bill.getMaDonThuoc()));
            }
            return bill;
        } catch (SQLException e) {
            System.err.println("Lỗi khi lấy hóa đơn của phiếu khám: " + e.getMessage());
        }
        return null;
    }

    /**
     * Tao moi hoac cap nhat hoa don (chua thanh toan) cho phieu kham, tong tien tinh lai tu database.
     * Hoa don da thanh toan thi khong duoc sua (ExamService kiem tra truoc).
     */
    public static String saveForPhieuKham(Connection conn, String maPhieuKham, String maDonThuoc,
                                          LocalDateTime ngayLap) throws SQLException {
        BillModel existing = findByPhieuKham(conn, maPhieuKham);
        double tongTien = calculateTotal(conn, maPhieuKham, maDonThuoc);
        if (existing == null) {
            String maHoaDon = IdGenerator.next(conn, "HoaDon", "MaHoaDon", "HD", 4);
            String sql = "INSERT INTO HoaDon (MaHoaDon, TenHoaDon, MaDonThuoc, MaPhieuKham, NgayLapHoaDon, GiaTien, TrangThai) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?)";
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, maHoaDon);
                stmt.setString(2, "Hóa đơn khám bệnh");
                stmt.setString(3, maDonThuoc);
                stmt.setString(4, maPhieuKham);
                stmt.setTimestamp(5, Timestamp.valueOf(ngayLap));
                stmt.setDouble(6, tongTien);
                stmt.setString(7, STATUS_UNPAID);
                stmt.executeUpdate();
            }
            return maHoaDon;
        }
        String sql = "UPDATE HoaDon SET MaDonThuoc = ?, GiaTien = ?, TrangThai = ? WHERE MaHoaDon = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, maDonThuoc);
            stmt.setDouble(2, tongTien);
            stmt.setString(3, STATUS_UNPAID);
            stmt.setString(4, existing.getMaHoaDon());
            stmt.executeUpdate();
        }
        return existing.getMaHoaDon();
    }

    /** Bo tham chieu toi don thuoc truoc khi xoa don rong. */
    public static void detachDonThuoc(Connection conn, String maDonThuoc) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("UPDATE HoaDon SET MaDonThuoc = NULL WHERE MaDonThuoc = ?")) {
            stmt.setString(1, maDonThuoc);
            stmt.executeUpdate();
        }
    }

    /** Tong tien = tien kham cua phieu + tong (SoLuong * GiaTien) cua don thuoc. */
    public static double calculateTotal(Connection conn, String maPhieuKham, String maDonThuoc) throws SQLException {
        double tienThuoc = 0;
        if (maDonThuoc != null) {
            String sql = "SELECT COALESCE(SUM(SoLuong * GiaTien), 0) FROM CTDonThuoc WHERE MaDonThuoc = ?";
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, maDonThuoc);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        tienThuoc = rs.getDouble(1);
                    }
                }
            }
        }
        return getTienKham(conn, maPhieuKham) + tienThuoc;
    }

    private static double getTienKham(Connection conn, String maPhieuKham) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("SELECT COALESCE(TienKham, 0) FROM PhieuKhamBenh WHERE MaPhieuKham = ?")) {
            stmt.setString(1, maPhieuKham);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getDouble(1) : 0;
            }
        }
    }

    /**
     * UC09 - Thanh toan hoa don. Tinh lai tong tien ngay luc thanh toan va chuyen trang thai.
     * Cau UPDATE co dieu kien TrangThai <> 'Da thanh toan' nen bam hai lan (hoac hai may cung bam)
     * thi lan sau khong thanh toan lai.
     * @return null neu thanh cong, nguoc lai la thong bao loi
     */
    public static String markPaid(String maHoaDon) {
        String sql = """
            UPDATE HoaDon h
            SET TrangThai = ?,
                NgayLapHoaDon = ?,
                GiaTien = COALESCE(p.TienKham, 0) + COALESCE((
                    SELECT SUM(ct.SoLuong * ct.GiaTien) FROM CTDonThuoc ct
                    WHERE ct.MaDonThuoc = h.MaDonThuoc), 0)
            FROM PhieuKhamBenh p
            WHERE p.MaPhieuKham = h.MaPhieuKham
              AND h.MaHoaDon = ?
              AND COALESCE(h.TrangThai, '') <> ?
        """;
        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, STATUS_PAID);
            stmt.setTimestamp(2, Timestamp.valueOf(LocalDateTime.now()));
            stmt.setString(3, maHoaDon);
            stmt.setString(4, STATUS_PAID);
            if (stmt.executeUpdate() > 0) {
                return null;
            }
            if (getBillById(maHoaDon) == null) {
                return "Không tìm thấy hóa đơn " + maHoaDon + ".";
            }
            return "Hóa đơn " + maHoaDon + " đã được thanh toán trước đó.";
        } catch (SQLException e) {
            System.err.println("Lỗi khi thanh toán hóa đơn: " + e.getMessage());
            return "Không thanh toán được hóa đơn. Vui lòng thử lại.";
        }
    }
}
