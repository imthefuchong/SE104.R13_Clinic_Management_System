package com.example.DAO;

import com.example.model.PatientReportModel;
import com.example.utils.DatabaseConnector;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class PatientReportDAO {

    public record MedicineUsageRow(
            String maThuoc,
            String tenThuoc,
            String donVi,
            int tongSoLuong,
            int soLanDung
    ) {}

    public static List<PatientReportModel> getDailyPatientReports() {
        List<PatientReportModel> reportList = new ArrayList<>();
        String sql = """
                WITH daily AS (
                    SELECT
                        DATE(hd.NgayLapHoaDon) AS ngay,
                        COUNT(DISTINCT pkb.MaBenhNhan) AS so_bn,
                        COALESCE(SUM(hd.GiaTien), 0) AS doanh_thu
                    FROM HoaDon hd
                    JOIN PhieuKhamBenh pkb ON hd.MaPhieuKham = pkb.MaPhieuKham
                    WHERE hd.NgayLapHoaDon IS NOT NULL
                    GROUP BY DATE(hd.NgayLapHoaDon)
                ),
                monthly AS (
                    SELECT
                        EXTRACT(YEAR FROM ngay) AS nam,
                        EXTRACT(MONTH FROM ngay) AS thang,
                        SUM(doanh_thu) AS tong_thang
                    FROM daily
                    GROUP BY EXTRACT(YEAR FROM ngay), EXTRACT(MONTH FROM ngay)
                )
                SELECT d.ngay, d.so_bn, d.doanh_thu,
                       CASE WHEN m.tong_thang > 0 THEN d.doanh_thu / m.tong_thang ELSE 0 END AS ty_le
                FROM daily d
                JOIN monthly m
                  ON EXTRACT(YEAR FROM d.ngay) = m.nam
                 AND EXTRACT(MONTH FROM d.ngay) = m.thang
                ORDER BY d.ngay
                """;
        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                reportList.add(new PatientReportModel(
                        rs.getDate("ngay").toLocalDate(),
                        rs.getInt("so_bn"),
                        rs.getDouble("doanh_thu"),
                        rs.getDouble("ty_le")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return reportList;
    }

    public static List<PatientReportModel> getDailyPatientReportsByMonth(int year, int month) {
        List<PatientReportModel> reportList = new ArrayList<>();
        String sql = """
                WITH daily AS (
                    SELECT
                        DATE(hd.NgayLapHoaDon) AS ngay,
                        COUNT(DISTINCT pkb.MaBenhNhan) AS so_bn,
                        COALESCE(SUM(hd.GiaTien), 0) AS doanh_thu
                    FROM HoaDon hd
                    JOIN PhieuKhamBenh pkb ON hd.MaPhieuKham = pkb.MaPhieuKham
                    WHERE hd.NgayLapHoaDon IS NOT NULL
                      AND EXTRACT(YEAR FROM hd.NgayLapHoaDon) = ?
                      AND EXTRACT(MONTH FROM hd.NgayLapHoaDon) = ?
                    GROUP BY DATE(hd.NgayLapHoaDon)
                )
                SELECT ngay, so_bn, doanh_thu,
                       CASE WHEN SUM(doanh_thu) OVER () > 0
                            THEN doanh_thu / SUM(doanh_thu) OVER ()
                            ELSE 0 END AS ty_le
                FROM daily
                ORDER BY ngay
                """;
        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, year);
            stmt.setInt(2, month);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    reportList.add(new PatientReportModel(
                            rs.getDate("ngay").toLocalDate(),
                            rs.getInt("so_bn"),
                            rs.getDouble("doanh_thu"),
                            rs.getDouble("ty_le")
                    ));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return reportList;
    }

    public static double getRevenueOnDate(LocalDate date) {
        if (date == null) return 0;
        String sql = """
                SELECT COALESCE(SUM(GiaTien), 0)
                FROM HoaDon
                WHERE NgayLapHoaDon IS NOT NULL
                  AND DATE(NgayLapHoaDon) = ?
                """;
        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setDate(1, Date.valueOf(date));
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getDouble(1);
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi lấy doanh thu ngày: " + e.getMessage());
        }
        return 0;
    }

    /** BM5.2 - Báo cáo sử dụng thuốc theo tháng: tổng số lượng đã kê và số đơn thuốc có kê. */
    public static List<MedicineUsageRow> getMedicineUsageByMonth(int year, int month) {
        List<MedicineUsageRow> list = new ArrayList<>();
        String sql = """
                SELECT
                    t.MaThuoc,
                    t.TenThuoc,
                    COALESCE(t.DonVi, '') AS DonVi,
                    COALESCE(SUM(ct.SoLuong), 0) AS TongSoLuong,
                    COUNT(DISTINCT ct.MaDonThuoc) AS SoLanDung
                FROM CTDonThuoc ct
                JOIN DonThuoc dt ON ct.MaDonThuoc = dt.MaDonThuoc
                JOIN Thuoc t ON ct.MaThuoc = t.MaThuoc
                WHERE dt.NgayLapDon IS NOT NULL
                  AND EXTRACT(YEAR FROM dt.NgayLapDon) = ?
                  AND EXTRACT(MONTH FROM dt.NgayLapDon) = ?
                GROUP BY t.MaThuoc, t.TenThuoc, t.DonVi
                ORDER BY t.MaThuoc
                """;
        try (Connection conn = DatabaseConnector.connect();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, year);
            stmt.setInt(2, month);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(new MedicineUsageRow(
                            rs.getString("MaThuoc"),
                            rs.getString("TenThuoc"),
                            rs.getString("DonVi"),
                            rs.getInt("TongSoLuong"),
                            rs.getInt("SoLanDung")
                    ));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }
}

