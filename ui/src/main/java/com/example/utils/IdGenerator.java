package com.example.utils;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Set;

/**
 * Sinh ma tiep theo dang PREFIX + so (vd PK0001, DT0001, HD0001) tren cung connection
 * dang mo transaction, de ma moi va du lieu duoc ghi cung luc.
 */
public final class IdGenerator {
    /** Chi cho phep cac bang/cot nay de tranh ghep chuoi SQL tuy y. */
    private static final Set<String> ALLOWED = Set.of(
            "PhieuKhamBenh.MaPhieuKham",
            "DonThuoc.MaDonThuoc",
            "HoaDon.MaHoaDon"
    );

    private IdGenerator() {}

    public static String next(Connection conn, String table, String column, String prefix, int width)
            throws SQLException {
        if (!ALLOWED.contains(table + "." + column)) {
            throw new IllegalArgumentException("Không hỗ trợ sinh mã cho " + table + "." + column);
        }
        String sql = "SELECT COALESCE(MAX(CAST(SUBSTRING(" + column + " FROM ?) AS INTEGER)), 0) "
                + "FROM " + table + " WHERE " + column + " ~ ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, "^" + prefix + "([0-9]+)$");
            stmt.setString(2, "^" + prefix + "[0-9]{1,9}$");
            try (ResultSet rs = stmt.executeQuery()) {
                int current = rs.next() ? rs.getInt(1) : 0;
                return prefix + String.format("%0" + width + "d", current + 1);
            }
        }
    }
}
