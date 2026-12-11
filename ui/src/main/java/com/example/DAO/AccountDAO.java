package com.example.DAO;

import com.example.model.AccountModel;
import com.example.utils.DatabaseConnector;
import com.example.utils.PasswordUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class AccountDAO {
    public static List<AccountModel> getAll() throws SQLException {
        String sql = """
                SELECT n.TenDangNhap, n.MaNhanVien, n.Ho, n.Ten, n.RoleID,
                       n.TrangThaiTaiKhoan
                FROM NhanVien n
                WHERE n.TenDangNhap IS NOT NULL
                  AND TRIM(n.TenDangNhap) <> ''
                ORDER BY n.TenDangNhap
                """;
        List<AccountModel> accounts = new ArrayList<>();
        try (Connection connection = connect();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            while (resultSet.next()) {
                String firstName = resultSet.getString("Ho");
                String lastName = resultSet.getString("Ten");
                accounts.add(new AccountModel(
                        resultSet.getString("TenDangNhap"),
                        resultSet.getString("MaNhanVien"),
                        ((firstName == null ? "" : firstName) + " "
                                + (lastName == null ? "" : lastName)).trim(),
                        resultSet.getString("RoleID"),
                        resultSet.getString("TrangThaiTaiKhoan"),
                        false
                ));
            }
        }
        return accounts;
    }

    public static List<String> getAvailableEmployeeLabels() throws SQLException {
        String sql = """
                SELECT MaNhanVien, Ho, Ten
                FROM NhanVien
                WHERE TenDangNhap IS NULL OR TRIM(TenDangNhap) = ''
                ORDER BY MaNhanVien
                """;
        List<String> employees = new ArrayList<>();
        try (Connection connection = connect();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            while (resultSet.next()) {
                String fullName = ((resultSet.getString("Ho") == null ? "" : resultSet.getString("Ho"))
                        + " " + (resultSet.getString("Ten") == null ? "" : resultSet.getString("Ten"))).trim();
                employees.add(resultSet.getString("MaNhanVien") + " - " + fullName);
            }
        }
        return employees;
    }

    public static String getRoleIdByEmployeeId(String employeeId) throws SQLException {
        String sql = "SELECT RoleID FROM NhanVien WHERE MaNhanVien = ?";
        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, employeeId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getString("RoleID") : null;
            }
        }
    }

    public static boolean existsByUsername(String username) throws SQLException {
        if (username == null || username.isBlank()) {
            return false;
        }
        String sql = "SELECT 1 FROM NhanVien WHERE LOWER(TRIM(TenDangNhap)) = LOWER(?)";
        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username.trim());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    public static int countActiveAdminsExcluding(String excludedEmployeeId) throws SQLException {
        String sql = """
                SELECT COUNT(*)
                FROM NhanVien
                WHERE UPPER(RoleID) = 'ADMIN'
                  AND TenDangNhap IS NOT NULL
                  AND TRIM(TenDangNhap) <> ''
                  AND COALESCE(TrangThaiTaiKhoan, 'Hoạt động') NOT IN ('Đã khóa', 'Khóa')
                  AND MaNhanVien <> ?
                """;
        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, excludedEmployeeId == null ? "" : excludedEmployeeId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getInt(1) : 0;
            }
        }
    }

    public static boolean create(
            String employeeId,
            String username,
            String password,
            String roleId,
            String status
    ) throws SQLException {
        String normalizedStatus = (status == null || status.isBlank()) ? "Hoạt động" : status.trim();
        String sql = """
                UPDATE NhanVien
                SET TenDangNhap = ?, MatKhau = ?, RoleID = ?, TrangThaiTaiKhoan = ?
                WHERE MaNhanVien = ?
                  AND (TenDangNhap IS NULL OR TRIM(TenDangNhap) = '')
                """;
        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username.trim());
            statement.setString(2, PasswordUtil.hashIfNeeded(password));
            statement.setString(3, roleId);
            statement.setString(4, normalizedStatus);
            statement.setString(5, employeeId);
            return statement.executeUpdate() == 1;
        }
    }

    public static boolean update(String employeeId, String roleId, String status) throws SQLException {
        String sql = """
                UPDATE NhanVien
                SET RoleID = ?, TrangThaiTaiKhoan = ?
                WHERE MaNhanVien = ? AND TenDangNhap IS NOT NULL
                """;
        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, roleId);
            statement.setString(2, status);
            statement.setString(3, employeeId);
            return statement.executeUpdate() == 1;
        }
    }

    public static boolean resetPassword(String employeeId, String password) throws SQLException {
        String sql = "UPDATE NhanVien SET MatKhau = ? WHERE MaNhanVien = ? AND TenDangNhap IS NOT NULL";
        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, PasswordUtil.hashIfNeeded(password));
            statement.setString(2, employeeId);
            return statement.executeUpdate() == 1;
        }
    }

    public static boolean setStatus(String employeeId, String status) throws SQLException {
        String sql = "UPDATE NhanVien SET TrangThaiTaiKhoan = ? WHERE MaNhanVien = ? AND TenDangNhap IS NOT NULL";
        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status);
            statement.setString(2, employeeId);
            return statement.executeUpdate() == 1;
        }
    }

    /**
     * UC02 - Kiem tra dang nhap. Tra ve tai khoan neu ten dang nhap va mat khau
     * (da ma hoa) dung, nguoc lai tra ve null. Trang thai khoa do noi goi kiem tra.
     */
    public static AccountModel authenticate(String username, String password) throws SQLException {
        String sql = """
                SELECT TenDangNhap, MaNhanVien, Ho, Ten, RoleID, TrangThaiTaiKhoan
                FROM NhanVien
                WHERE TenDangNhap = ? AND MatKhau = ?
                """;
        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            statement.setString(2, PasswordUtil.hash(password));
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return null;
                }
                String firstName = resultSet.getString("Ho");
                String lastName = resultSet.getString("Ten");
                return new AccountModel(
                        resultSet.getString("TenDangNhap"),
                        resultSet.getString("MaNhanVien"),
                        ((firstName == null ? "" : firstName) + " "
                                + (lastName == null ? "" : lastName)).trim(),
                        resultSet.getString("RoleID"),
                        resultSet.getString("TrangThaiTaiKhoan"),
                        true
                );
            }
        }
    }

    private static Connection connect() throws SQLException {
        Connection connection = DatabaseConnector.connect();
        if (connection == null) {
            throw new SQLException("Không thể kết nối CSDL tài khoản.");
        }
        return connection;
    }
}
