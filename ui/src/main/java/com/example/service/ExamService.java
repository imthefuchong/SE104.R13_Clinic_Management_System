package com.example.service;

import com.example.DAO.BillDAO;
import com.example.DAO.DonThuocDAO;
import com.example.DAO.MedicalReportDAO;
import com.example.DAO.QuiDinhDAO;
import com.example.model.BillModel;
import com.example.model.MedicalReportModel;
import com.example.model.MedicineModel;
import com.example.model.Role;
import com.example.utils.DatabaseConnector;
import com.example.utils.IdGenerator;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Luong kham benh: UC10 (phieu kham), UC11 (don thuoc), UC09 (hoa don).
 *
 * Luu phieu kham = MOT transaction:
 *   1. them/sua PhieuKhamBenh
 *   2. tra lai ton kho cua don cu (neu dang sua), roi tru ton kho theo don moi
 *      (thuoc nao khong du hang -> rollback toan bo, ton kho khong bi tru)
 *   3. tao/cap nhat HoaDon (chua thanh toan), tong tien = tien kham + tien thuoc
 * Nen huy phieu (dong cua so) hoac luu loi thi ton kho khong thay doi.
 */
public final class ExamService {
    public static final double DEFAULT_TIEN_KHAM = 30000;

    private ExamService() {}

    /** Loi nghiep vu, thong bao hien thang cho nguoi dung. */
    public static class ExamException extends Exception {
        public ExamException(String message) {
            super(message);
        }
    }

    /** UC10: bac si va quan tri vien duoc lap/sua phieu; y ta, quan ly chi xem. */
    public static boolean canEditReport(Role role) {
        return role == Role.DOCTOR || role == Role.ADMIN;
    }

    /** UC09: y ta va quan tri vien duoc thu tien. */
    public static boolean canCollectPayment(Role role) {
        return role == Role.NURSE || role == Role.ADMIN;
    }

    /** Tien kham theo QD4 (tham so DEFAULT_TIEN_KHAM, mac dinh 30.000d). */
    public static double getTienKham() {
        try {
            BigDecimal value = QuiDinhDAO.getGiaTri("DEFAULT_TIEN_KHAM");
            if (value != null && value.signum() >= 0) {
                return value.doubleValue();
            }
        } catch (Exception e) {
            System.err.println("Không đọc được tiền khám, dùng mặc định: " + e.getMessage());
        }
        return DEFAULT_TIEN_KHAM;
    }

    public static double tienThuoc(List<MedicineModel> items) {
        return items == null ? 0 : items.stream().mapToDouble(t -> t.getSoLuong() * t.getGiaTien()).sum();
    }

    /**
     * Gop cac dong cung mot thuoc (CTDonThuoc co khoa chinh MaDonThuoc + MaThuoc).
     * Huong dan su dung lay theo dong cuoi cung.
     */
    public static List<MedicineModel> mergeItems(List<MedicineModel> items) {
        Map<String, MedicineModel> merged = new LinkedHashMap<>();
        for (MedicineModel item : items) {
            MedicineModel current = merged.get(item.getMaThuoc());
            if (current == null) {
                merged.put(item.getMaThuoc(), copy(item));
            } else {
                current.setSoLuong(current.getSoLuong() + item.getSoLuong());
                if (item.getHuongDanSuDung() != null && !item.getHuongDanSuDung().isBlank()) {
                    current.setHuongDanSuDung(item.getHuongDanSuDung());
                }
            }
        }
        return new ArrayList<>(merged.values());
    }

    /**
     * Luu phieu kham + don thuoc + hoa don.
     * @param report   can co: maKhamBenh, maBenhNhan, ngayKham, maBacSi, lyDoKham, chanDoan, ketQuaKham;
     *                 maPhieuKham == null nghia la lap phieu moi
     * @param items    don thuoc (co the rong)
     * @return ma phieu kham da luu
     */
    public static String saveExam(MedicalReportModel report, List<MedicineModel> items) throws ExamException {
        validateReport(report, items);
        List<MedicineModel> donThuoc = mergeItems(items);
        LocalDateTime now = LocalDateTime.now();

        try (Connection conn = DatabaseConnector.connect()) {
            if (conn == null) {
                throw new ExamException("Không kết nối được cơ sở dữ liệu.");
            }
            conn.setAutoCommit(false);
            boolean isNew = isBlank(report.getMaPhieuKham());
            try {
                String maPhieuKham = report.getMaPhieuKham();

                // 1. Phieu kham
                if (isNew) {
                    String existing = MedicalReportDAO.findReportOfPatientOnDate(
                            conn, report.getMaBenhNhan(), report.getNgayKham());
                    if (existing != null) {
                        throw new ExamException("Bệnh nhân đã có phiếu khám " + existing
                                + " trong ngày " + report.getNgayKham() + ". Mỗi bệnh nhân chỉ có một phiếu mỗi ngày.");
                    }
                    maPhieuKham = IdGenerator.next(conn, "PhieuKhamBenh", "MaPhieuKham", "PK", 4);
                    report.setMaPhieuKham(maPhieuKham);
                    report.setNgayLap(now);
                    report.setTienKham(getTienKham());
                    MedicalReportDAO.insert(conn, report);
                } else {
                    BillModel bill = BillDAO.findByPhieuKham(conn, maPhieuKham);
                    if (bill != null && BillDAO.isPaid(bill.getTrangThai())) {
                        throw new ExamException("Hóa đơn của phiếu " + maPhieuKham
                                + " đã thanh toán, không thể sửa phiếu khám.");
                    }
                    if (!MedicalReportDAO.updateContent(conn, report)) {
                        throw new ExamException("Không tìm thấy phiếu khám " + maPhieuKham + ".");
                    }
                }
                if (report.getMaKhamBenh() != null) {
                    MedicalReportDAO.updateAppointmentReason(conn, report.getMaKhamBenh(), report.getLyDoKham());
                }

                // 2. Don thuoc: hoan ton kho cua don cu, tru ton kho theo don moi
                String maDonThuoc = DonThuocDAO.findByPhieuKham(conn, maPhieuKham);
                if (maDonThuoc != null) {
                    DonThuocDAO.restoreStockAndClearItems(conn, maDonThuoc);
                }
                if (!donThuoc.isEmpty()) {
                    if (maDonThuoc == null) {
                        maDonThuoc = DonThuocDAO.create(conn, maPhieuKham, now);
                    }
                    for (MedicineModel item : donThuoc) {
                        if (!DonThuocDAO.reduceStock(conn, item.getMaThuoc(), item.getSoLuong())) {
                            int stock = DonThuocDAO.currentStock(conn, item.getMaThuoc());
                            throw new ExamException(stock < 0
                                    ? "Thuốc " + item.getTenThuoc() + " không còn trong danh mục."
                                    : "Thuốc " + item.getTenThuoc() + " chỉ còn " + stock
                                    + " trong kho, không đủ " + item.getSoLuong() + " để kê.");
                        }
                        DonThuocDAO.insertItem(conn, maDonThuoc, item);
                    }
                } else if (maDonThuoc != null) {
                    // Don thuoc bi xoa het thuoc -> bo luon don rong
                    BillDAO.detachDonThuoc(conn, maDonThuoc);
                    DonThuocDAO.delete(conn, maDonThuoc);
                    maDonThuoc = null;
                }

                // 3. Hoa don (chua thanh toan)
                BillDAO.saveForPhieuKham(conn, maPhieuKham, maDonThuoc, now);

                conn.commit();
                return maPhieuKham;
            } catch (ExamException | SQLException | RuntimeException e) {
                conn.rollback();
                if (isNew) {
                    // phieu chua duoc luu -> bo ma vua sinh de lan luu sau van la lap moi
                    report.setMaPhieuKham(null);
                }
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (ExamException e) {
            throw e;
        } catch (SQLException | RuntimeException e) {
            System.err.println("Lỗi khi lưu phiếu khám: " + e.getMessage());
            throw new ExamException("Lưu phiếu khám thất bại: " + e.getMessage());
        }
    }

    /** UC09 - Thanh toan. Tra ve null neu thanh cong, nguoc lai la thong bao loi. */
    public static String payBill(String maPhieuKham) {
        BillModel bill = BillDAO.getBillByPhieuKham(maPhieuKham);
        if (bill == null) {
            return "Phiếu khám chưa có hóa đơn. Vui lòng lưu phiếu khám trước.";
        }
        if (BillDAO.isPaid(bill.getTrangThai())) {
            return "Hóa đơn " + bill.getMaHoaDon() + " đã được thanh toán trước đó.";
        }
        return BillDAO.markPaid(bill.getMaHoaDon());
    }

    private static void validateReport(MedicalReportModel report, List<MedicineModel> items) throws ExamException {
        if (report == null || isBlank(report.getMaBenhNhan())) {
            throw new ExamException("Phiếu khám chưa có bệnh nhân.");
        }
        LocalDate ngayKham = report.getNgayKham();
        if (ngayKham == null) {
            throw new ExamException("Phiếu khám chưa có ngày khám.");
        }
        if (ngayKham.isAfter(LocalDate.now())) {
            throw new ExamException("Chưa đến ngày khám " + ngayKham + ", không thể lập phiếu.");
        }
        if (isBlank(report.getMaBacSi())) {
            throw new ExamException("Phiếu khám chưa có bác sĩ phụ trách.");
        }
        if (isBlank(report.getLyDoKham())) {
            throw new ExamException("Vui lòng nhập triệu chứng.");
        }
        if (isBlank(report.getChanDoan())) {
            throw new ExamException("Vui lòng nhập chẩn đoán.");
        }
        for (MedicineModel item : items) {
            if (item.getSoLuong() <= 0) {
                throw new ExamException("Số lượng thuốc " + item.getTenThuoc() + " phải lớn hơn 0.");
            }
            if (item.getGiaTien() < 0) {
                throw new ExamException("Đơn giá thuốc " + item.getTenThuoc() + " không hợp lệ.");
            }
        }
    }

    private static MedicineModel copy(MedicineModel m) {
        return new MedicineModel(m.getMaThuoc(), m.getTenThuoc(), m.getCongDung(), m.getSoLuong(),
                m.getGiaTien(), m.getDonVi(), m.getHuongDanSuDung(), m.getTrangThai());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
