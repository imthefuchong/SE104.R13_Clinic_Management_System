package com.example.DAO;

import com.example.model.FilterDate;
import com.example.model.PatientModel;
import com.example.utils.DatabaseConnector;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.ArrayList;
import java.sql.*;

public class PatientDAO {
    // CREATE
    public static boolean insert(PatientModel patient) {
        // QD1 (toi da N benh nhan/ngay) duoc kiem tra khi them vao danh sach kham: AppointmentService.
        String[] nameParts = splitName(patient.getHoTen());
        String ho = nameParts[0];
        String ten = nameParts[1];

        try (Connection conn = DatabaseConnector.connect()) {
            boolean hasAddress = hasColumn(conn, "BenhNhan", "DiaChi");
            String sql = hasAddress
                    ? "INSERT INTO BenhNhan (MaBenhNhan, Ho, Ten, NgaySinh, SDT, GioiTinh, DiaChi) VALUES (?, ?, ?, ?, ?, ?, ?)"
                    : "INSERT INTO BenhNhan (MaBenhNhan, Ho, Ten, NgaySinh, SDT, GioiTinh) VALUES (?, ?, ?, ?, ?, ?)";
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, patient.getMaBenhNhan());
                stmt.setString(2, ho);
                stmt.setString(3, ten);
                stmt.setDate(4, patient.getNgaySinh() == null ? null : Date.valueOf(patient.getNgaySinh()));
                stmt.setString(5, patient.getSoDienThoai());
                stmt.setString(6, patient.getGioiTinh());
                if (hasAddress) {
                    stmt.setString(7, patient.getDiaChi());
                }
                return stmt.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khi thêm bệnh nhân: " + e.getMessage());
        }
        return false;
    }

    // READ
    public static PatientModel getById(String maBenhNhan) {
        String sql = "SELECT * FROM BenhNhan WHERE MaBenhNhan = ?";

        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, maBenhNhan);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return mapPatient(rs);
            }

        } catch (SQLException e) {
            System.err.println("Lỗi khi lấy thông tin bệnh nhân: " + e.getMessage());
        }

        return null;
    }

    // UPDATE
    public static boolean update(PatientModel patient) {
        String[] nameParts = splitName(patient.getHoTen());
        String ho = nameParts[0];
        String ten = nameParts[1];

        try (Connection conn = DatabaseConnector.connect()) {
            boolean hasAddress = hasColumn(conn, "BenhNhan", "DiaChi");
            String sql = hasAddress
                    ? "UPDATE BenhNhan SET Ho = ?, Ten = ?, NgaySinh = ?, SDT = ?, GioiTinh = ?, DiaChi = ? WHERE MaBenhNhan = ?"
                    : "UPDATE BenhNhan SET Ho = ?, Ten = ?, NgaySinh = ?, SDT = ?, GioiTinh = ? WHERE MaBenhNhan = ?";
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, ho);
                stmt.setString(2, ten);
                stmt.setDate(3, patient.getNgaySinh() == null ? null : Date.valueOf(patient.getNgaySinh()));
                stmt.setString(4, patient.getSoDienThoai());
                stmt.setString(5, patient.getGioiTinh());
                if (hasAddress) {
                    stmt.setString(6, patient.getDiaChi());
                    stmt.setString(7, patient.getMaBenhNhan());
                } else {
                    stmt.setString(6, patient.getMaBenhNhan());
                }
                return stmt.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khi cập nhật bệnh nhân: " + e.getMessage());
        }
        return false;
    }

    // DELETE
    // Goi PatientService.deletePatient de duoc kiem tra luot kham/phieu kham truoc khi xoa.
    public static boolean delete(String maBenhNhan) {
        String sql = "DELETE FROM BenhNhan WHERE MaBenhNhan = ?";

        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, maBenhNhan);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            // 23503 = vi pham khoa ngoai (benh nhan dang duoc tham chieu)
            System.err.println("Lỗi khi xóa bệnh nhân (SQLState " + e.getSQLState() + "): " + e.getMessage());
        }
        return false;
    }

    /** Benh nhan da co trong danh sach kham (HenKhamBenh) hoac da co phieu kham thi khong duoc xoa. */
    public static boolean hasExamRecords(String maBenhNhan) {
        String sql = """
            SELECT EXISTS (SELECT 1 FROM HenKhamBenh WHERE MaBenhNhan = ?)
                OR EXISTS (SELECT 1 FROM PhieuKhamBenh WHERE MaBenhNhan = ?)
        """;
        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, maBenhNhan);
            stmt.setString(2, maBenhNhan);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() && rs.getBoolean(1);
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khi kiểm tra lượt khám của bệnh nhân: " + e.getMessage());
        }
        // Khong kiem tra duoc thi coi nhu dang duoc tham chieu de tranh xoa nham.
        return true;
    }

    // READ ALL
    public static List<PatientModel> getAll() {
        List<PatientModel> list = new ArrayList<>();
        String sql = "SELECT * FROM BenhNhan ORDER BY MaBenhNhan";

        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                list.add(mapPatient(rs));
            }

        } catch (SQLException e) {
            System.err.println("Lỗi khi lấy danh sách bệnh nhân: " + e.getMessage());
        }
        return list;
    }

    // COUNT
    public static int getPatientCount() {
        String sql = "SELECT COUNT(*) as total FROM BenhNhan";

        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            if (rs.next()) {
                return rs.getInt("total");
            }

        } catch (SQLException e) {
            System.err.println("Lỗi khi đếm số lượng bệnh nhân: " + e.getMessage());
        }
        return 0;
    }

    public static int getNextIdNumber(String prefix) {
        String sql = "SELECT MaBenhNhan " +
                "FROM BenhNhan " +
                "WHERE MaBenhNhan LIKE ? " +
                "AND MaBenhNhan ~ ? " +
                "ORDER BY CAST(SUBSTRING(MaBenhNhan FROM ?) AS INTEGER) DESC " +
                "LIMIT 1";

        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, prefix + "%");
            stmt.setString(2, "^" + prefix + "[0-9]+$");
            stmt.setString(3, String.format("^.{%d}(\\d+)$", prefix.length()));

            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                String patientId = rs.getString("MaBenhNhan");
                if (patientId != null && patientId.startsWith(prefix)) {
                    try {
                        String numberPart = patientId.substring(prefix.length());
                        if (numberPart.matches("\\d+")) {
                            int currentNumber = Integer.parseInt(numberPart);
                            System.out.println("Found max ID: " + patientId + ", number: " + currentNumber);
                            return currentNumber + 1;
                        }
                    } catch (NumberFormatException e) {
                        System.out.println("Error parsing number from: " + patientId);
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

    /**
     * Tach "Nguyen Van Minh" thanh Ho = "Nguyen Van", Ten = "Minh" (giong du lieu mau),
     * de khi ghep lai Ho + " " + Ten van ra dung ho ten ban dau.
     */
    static String[] splitName(String hoTen) {
        String name = hoTen == null ? "" : hoTen.trim().replaceAll("\\s+", " ");
        int lastSpace = name.lastIndexOf(' ');
        if (lastSpace < 0) {
            return new String[]{"", name};
        }
        return new String[]{name.substring(0, lastSpace), name.substring(lastSpace + 1)};
    }

    private static PatientModel mapPatient(ResultSet rs) throws SQLException {
        String ho = rs.getString("Ho");
        String ten = rs.getString("Ten");
        String hoTen = ((ho == null ? "" : ho) + " " + (ten == null ? "" : ten)).trim();
        Date ngaySinh = rs.getDate("NgaySinh");
        return new PatientModel(
                rs.getString("MaBenhNhan"),
                hoTen,
                ngaySinh == null ? null : ngaySinh.toLocalDate(),
                rs.getString("SDT"),
                rs.getString("GioiTinh"),
                getOptionalString(rs, "DiaChi")
        );
    }

    private static boolean hasColumn(Connection conn, String table, String column) throws SQLException {
        try (Statement statement = conn.createStatement();
             ResultSet rs = statement.executeQuery("SELECT * FROM " + table + " WHERE 1 = 0")) {
            ResultSetMetaData metadata = rs.getMetaData();
            for (int i = 1; i <= metadata.getColumnCount(); i++) {
                if (column.equalsIgnoreCase(metadata.getColumnLabel(i))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String getOptionalString(ResultSet rs, String column) throws SQLException {
        ResultSetMetaData metadata = rs.getMetaData();
        for (int i = 1; i <= metadata.getColumnCount(); i++) {
            if (column.equalsIgnoreCase(metadata.getColumnLabel(i))) {
                return rs.getString(i);
            }
        }
        return "";
    }

}
