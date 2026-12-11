package com.example.DAO;

import com.example.utils.DatabaseConnector;
import com.example.utils.PasswordUtil;
import com.example.model.StaffModel;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class StaffDAO {

    public static boolean insertStaff(StaffModel staff) {
        String sql = """
            INSERT INTO NhanVien (MaNhanVien, Ho, Ten, RoleID, Luong, NgaySinh, GioiTinh, CCCD, DiaChi, SDT, Email, MatKhau)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """;
        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, staff.getId());
            stmt.setString(2, staff.getLastname());
            stmt.setString(3, staff.getFirstname());
            stmt.setString(4, staff.getRole());
            stmt.setDouble(5, staff.getLuong());
            stmt.setDate(6, Date.valueOf(staff.getBirthday()));
            stmt.setString(7, staff.getGender());
            stmt.setString(8, staff.getCccd());
            stmt.setString(9, staff.getAddress());
            stmt.setString(10, staff.getPhone());
            stmt.setString(11, staff.getEmail());
            String rawPassword = staff.getPassword();
            if (rawPassword == null || rawPassword.isBlank()) {
                stmt.setNull(12, Types.VARCHAR);
            } else {
                stmt.setString(12, PasswordUtil.hashIfNeeded(rawPassword));
            }

            return stmt.executeUpdate() > 0;

        } catch (SQLException e) {
            throw new RuntimeException(e); // Ném lại ngoại lệ để xử lý ở controller
        }
    }

    public static boolean updateStaff(StaffModel staff) {
        boolean updatePassword = staff.getPassword() != null && !staff.getPassword().isBlank();
        String sql = updatePassword
                ? """
                    UPDATE NhanVien
                    SET Ho = ?, Ten = ?, RoleID = ?, Luong = ?, NgaySinh = ?, GioiTinh = ?, CCCD = ?, DiaChi = ?, SDT = ?, Email = ?, MatKhau = ?
                    WHERE MaNhanVien = ?
                """
                : """
                    UPDATE NhanVien
                    SET Ho = ?, Ten = ?, RoleID = ?, Luong = ?, NgaySinh = ?, GioiTinh = ?, CCCD = ?, DiaChi = ?, SDT = ?, Email = ?
                    WHERE MaNhanVien = ?
                """;
        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, staff.getLastname());
            stmt.setString(2, staff.getFirstname());
            stmt.setString(3, staff.getRole());
            stmt.setDouble(4, staff.getLuong());
            stmt.setDate(5, staff.getBirthday() != null ? Date.valueOf(staff.getBirthday()) : null);
            stmt.setString(6, staff.getGender());
            stmt.setString(7, staff.getCccd());
            stmt.setString(8, staff.getAddress());
            stmt.setString(9, staff.getPhone());
            stmt.setString(10, staff.getEmail());
            if (updatePassword) {
                stmt.setString(11, PasswordUtil.hashIfNeeded(staff.getPassword()));
                stmt.setString(12, staff.getId());
            } else {
                stmt.setString(11, staff.getId());
            }

            return stmt.executeUpdate() > 0;

        } catch (SQLException e) {
            throw new RuntimeException(e); // Ném lại ngoại lệ
        }
    }

    public static boolean updatePassword(String maNhanVien, String newPassword) {
        String sql = "UPDATE NhanVien SET MatKhau = ? WHERE MaNhanVien = ?";
        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, PasswordUtil.hashIfNeeded(newPassword));
            stmt.setString(2, maNhanVien);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public static String getReferenceReason(String maNhanVien) {
        String sql = """
                SELECT
                    (SELECT COUNT(*) FROM LichTruc WHERE MaBacSi = ?) AS shift_cnt,
                    (SELECT COUNT(*) FROM HenKhamBenh WHERE MaBacSi = ?) AS appt_cnt,
                    (SELECT COUNT(*) FROM PhieuKhamBenh WHERE MaBacSi = ?) AS report_cnt
                """;
        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, maNhanVien);
            stmt.setString(2, maNhanVien);
            stmt.setString(3, maNhanVien);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    List<String> refs = new ArrayList<>();
                    int shifts = rs.getInt("shift_cnt");
                    int appts = rs.getInt("appt_cnt");
                    int reports = rs.getInt("report_cnt");
                    if (shifts > 0) refs.add(shifts + " lịch trực");
                    if (appts > 0) refs.add(appts + " lượt khám");
                    if (reports > 0) refs.add(reports + " phiếu khám");
                    if (!refs.isEmpty()) {
                        return "Không thể xóa nhân viên vì đang có dữ liệu liên quan: "
                                + String.join(", ", refs) + ".";
                    }
                }
            }
            return null;
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi kiểm tra dữ liệu liên quan của nhân viên: " + e.getMessage(), e);
        }
    }

    public static boolean existsEmail(String email, String excludeStaffId) {
        if (email == null || email.isBlank()) {
            return false;
        }
        String sql = "SELECT 1 FROM NhanVien WHERE LOWER(TRIM(Email)) = LOWER(?) AND MaNhanVien <> ?";
        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email.trim());
            stmt.setString(2, excludeStaffId == null ? "" : excludeStaffId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public static boolean deleteStaff(String id) {
        String refReason = getReferenceReason(id);
        if (refReason != null) {
            throw new IllegalStateException(refReason);
        }
        String sql = "DELETE FROM NhanVien WHERE MaNhanVien = ?";
        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, id);
            return stmt.executeUpdate() > 0;

        } catch (SQLException e) {
            if ("23503".equals(e.getSQLState())) {
                throw new IllegalStateException(
                        "Không thể xóa nhân viên vì đang được tham chiếu trong lịch trực, lượt khám hoặc phiếu khám.");
            }
            throw new RuntimeException(e);
        }
    }

    public static List<StaffModel> getAll() {
        List<StaffModel> list = new ArrayList<>();
        String sql = "SELECT * FROM NhanVien ORDER BY MaNhanVien"; // Thêm ORDER BY
        try (Connection conn = DatabaseConnector.connect();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                list.add(parseStaff(rs));
            }

        } catch (SQLException e) {
            throw new RuntimeException(e); // Ném lại ngoại lệ
        }
        return list;
    }

    private static StaffModel parseStaff(ResultSet rs) throws SQLException {
        StaffModel staff = new StaffModel();
        staff.setId(rs.getString("MaNhanVien"));
        staff.setLastname(rs.getString("Ho"));
        staff.setFirstname(rs.getString("Ten"));
        staff.setRole(rs.getString("RoleID"));
        staff.setLuong(rs.getDouble("Luong"));
        Date birthDate = rs.getDate("NgaySinh");
        staff.setBirthday(birthDate != null ? birthDate.toLocalDate() : null);
        staff.setGender(rs.getString("GioiTinh"));
        staff.setCccd(rs.getString("CCCD"));
        staff.setAddress(rs.getString("DiaChi"));
        staff.setPhone(rs.getString("SDT"));
        staff.setEmail(rs.getString("Email"));
        staff.setPassword(rs.getString("MatKhau"));
        return staff;
    }


    public static int getNextIdNumber(String prefix) {
        // PostgreSQL: dùng ~ để regex, SUBSTRING(MaNhanVien FROM ...) để lấy phần số
        String sql = "SELECT MaNhanVien " +
                "FROM nhanvien " +
                "WHERE MaNhanVien LIKE ? " +
                "AND MaNhanVien ~ ? " +
                "ORDER BY CAST(SUBSTRING(MaNhanVien FROM ?) AS INTEGER) DESC " +
                "LIMIT 1";

        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, prefix + "%");
            stmt.setString(2, "^" + prefix + "[0-9]+$"); // Regex chuẩn PostgreSQL
            stmt.setString(3, String.format("^.{%d}(\\d+)$", prefix.length())); // Lấy số sau prefix

            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                String staffId = rs.getString("MaNhanVien");
                if (staffId != null && staffId.startsWith(prefix)) {
                    try {
                        String numberPart = staffId.substring(prefix.length());
                        if (numberPart.matches("\\d+")) {
                            int currentNumber = Integer.parseInt(numberPart);
                            System.out.println("Found max ID: " + staffId + ", number: " + currentNumber);
                            return currentNumber + 1;
                        }
                    } catch (NumberFormatException e) {
                        System.out.println("Error parsing number from: " + staffId);
                    }
                }
            }

            System.out.println("No existing ID found for prefix: " + prefix);
            return 1;

        } catch (Exception e) {
            e.printStackTrace();
            System.out.println("Error in getNextIdNumber: " + e.getMessage());
            return 1;
        }
    }

    public static StaffModel findByEmailAndId(String email, String maNhanVien) {
        String sql = "SELECT * FROM NhanVien WHERE LOWER(TRIM(Email)) = LOWER(?) AND (MaNhanVien = ? OR LOWER(TRIM(TenDangNhap)) = LOWER(?))";
        Connection connection = DatabaseConnector.connect();
        if (connection == null) {
            return null;
        }
        try (Connection conn = connection;
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, email == null ? "" : email.trim());
            stmt.setString(2, maNhanVien == null ? "" : maNhanVien.trim());
            stmt.setString(3, maNhanVien == null ? "" : maNhanVien.trim());
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return parseStaff(rs);
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return null;
    }

    public static String findUsernameByLoginAndEmail(String usernameOrId, String email) {
        if (usernameOrId == null || usernameOrId.isBlank() || email == null || email.isBlank()) {
            return null;
        }
        String sql = """
                SELECT TenDangNhap
                FROM NhanVien
                WHERE LOWER(TRIM(Email)) = LOWER(?)
                  AND (LOWER(TRIM(TenDangNhap)) = LOWER(?) OR MaNhanVien = ?)
                  AND TenDangNhap IS NOT NULL
                  AND TRIM(TenDangNhap) <> ''
                """;
        Connection connection = DatabaseConnector.connect();
        if (connection == null) {
            throw new RuntimeException("Không thể kết nối cơ sở dữ liệu.");
        }
        try (Connection conn = connection;
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email.trim());
            stmt.setString(2, usernameOrId.trim());
            stmt.setString(3, usernameOrId.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getString("TenDangNhap") : null;
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public static boolean resetPasswordByUsername(String username, String newPassword) {
        String sql = """
                UPDATE NhanVien
                SET MatKhau = ?
                WHERE TenDangNhap = ?
                """;
        Connection connection = DatabaseConnector.connect();
        if (connection == null) {
            return false;
        }
        try (Connection conn = connection;
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, PasswordUtil.hashIfNeeded(newPassword));
            stmt.setString(2, username);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }
    public static StaffModel getByID(String maNhanVien) {
        String sql = "SELECT * FROM NhanVien WHERE MaNhanVien = ?";
        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, maNhanVien);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return parseStaff(rs);
            }
        } catch (SQLException e) {
            System.err.println("Lỗi truy vấn nhân viên: " + e.getMessage());
        }
        return null;
    }

    public static List<String> getDoctorIds() {
        List<String> list = new ArrayList<>();
        String sql = "SELECT MaNhanVien FROM NhanVien WHERE RoleID = 'DOCTOR' ORDER BY MaNhanVien";

        try (Connection conn = DatabaseConnector.connect();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                list.add(rs.getString("MaNhanVien"));
            }

        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return list;
    }



}