package com.example.DAO;

import com.example.utils.DatabaseConnector;
import com.example.model.DutyShiftModel;
import com.example.model.Role;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class DutyShiftDAO {

    // 🔍 Đọc toàn bộ lịch trực
    public static List<DutyShiftModel> getAllDutyShifts() {
        List<DutyShiftModel> list = new ArrayList<>();
        String sql = """
        SELECT 
            lt.MaLichTruc,
            lt.MaBacSi,
            nv.Ho || ' ' || nv.Ten AS TenNguoiTruc,
            r.TenRole,
            lt.NgayTruc,
            lt.CaTruc
        FROM LichTruc lt
        JOIN NhanVien nv ON lt.MaBacSi = nv.MaNhanVien
        JOIN Role r ON nv.RoleID = r.RoleID
    """;

        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                String maLichTruc = rs.getString("MaLichTruc");
                String maBacSi = rs.getString("MaBacSi");
                String tenNguoiTruc = rs.getString("TenNguoiTruc");
                String tenRole = rs.getString("TenRole");
                LocalDate ngayTruc = rs.getDate("NgayTruc").toLocalDate();
                String caTruc = rs.getString("CaTruc");

                Role role = Role.fromVietnamese(tenRole);
                DutyShiftModel dutyShift = new DutyShiftModel(maLichTruc, maBacSi, tenNguoiTruc, role, ngayTruc, caTruc);
                list.add(dutyShift);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return list;
    }



    // Kiểm tra trùng ca trực của cùng một nhân viên trong cùng ngày
    public static boolean existsShift(String maBacSi, LocalDate ngayTruc, String caTruc) {
        String sql = """
                SELECT 1 FROM LichTruc
                WHERE MaBacSi = ? AND NgayTruc = ? AND CaTruc = ?
                """;
        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, maBacSi);
            stmt.setDate(2, Date.valueOf(ngayTruc));
            stmt.setString(3, caTruc);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi kiểm tra trùng lịch trực: " + e.getMessage(), e);
        }
    }

    // Thêm mới 1 lịch trực (chặn trùng ca)
    public static boolean insertDutyShift(DutyShiftModel model, String maLichTruc) {
        if (existsShift(model.getMaBacSi(), model.getNgay(), model.getCaTruc())) {
            throw new IllegalStateException("Nhân viên đã có lịch trực ở ca " + model.getCaTruc()
                    + " ngày " + model.getNgay() + ".");
        }
        String sql = """
        INSERT INTO LichTruc (MaLichTruc, MaBacSi, NgayTruc, CaTruc)
        VALUES (?, ?, ?, ?)
    """;

        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, maLichTruc);
            stmt.setString(2, model.getMaBacSi());
            stmt.setDate(3, Date.valueOf(model.getNgay()));
            stmt.setString(4, model.getCaTruc());

            return stmt.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return false;
    }

    // Cập nhật ngày/ca trực của 1 lịch trực (chặn trùng ca)
    public static boolean updateDutyShift(String maLichTruc, String maBacSi, LocalDate ngayTruc, String caTruc) {
        String checkSql = """
                SELECT 1 FROM LichTruc
                WHERE MaBacSi = ? AND NgayTruc = ? AND CaTruc = ? AND MaLichTruc <> ?
                """;
        String updateSql = "UPDATE LichTruc SET NgayTruc = ?, CaTruc = ? WHERE MaLichTruc = ?";
        try (Connection conn = DatabaseConnector.connect()) {
            try (PreparedStatement check = conn.prepareStatement(checkSql)) {
                check.setString(1, maBacSi);
                check.setDate(2, Date.valueOf(ngayTruc));
                check.setString(3, caTruc);
                check.setString(4, maLichTruc);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) {
                        throw new IllegalStateException("Nhân viên đã có lịch trực ở ca " + caTruc
                                + " ngày " + ngayTruc + ".");
                    }
                }
            }
            try (PreparedStatement stmt = conn.prepareStatement(updateSql)) {
                stmt.setDate(1, Date.valueOf(ngayTruc));
                stmt.setString(2, caTruc);
                stmt.setString(3, maLichTruc);
                return stmt.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Lỗi cập nhật lịch trực: " + e.getMessage(), e);
        }
    }

    // ❌ Xoá lịch trực
    public static boolean deleteDutyShift(String maLichTruc) {
        String sql = "DELETE FROM LichTruc WHERE MaLichTruc = ?";

        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, maLichTruc);
            return stmt.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return false;
    }

}
