package com.example.service;

import com.example.DAO.MedicineDAO;

import java.time.LocalDate;

/**
 * UC07 - Quan ly danh muc thuoc.
 * Cac ham tra ve null neu hop le / thanh cong, nguoc lai tra ve thong bao loi.
 */
public final class MedicineService {
    /** QĐ2: chi co 2 don vi tinh thuoc. */
    public static final java.util.List<String> ALLOWED_UNITS = java.util.List.of("Viên", "Chai");

    public static final String STATUS_ACTIVE = "Đang sử dụng";
    public static final String STATUS_STOPPED = "Ngưng sử dụng";

    private MedicineService() {}

    /**
     * Kiem tra du lieu nhap tu form. So luong va gia nhan dang chuoi de bao loi "nhap chu" ro rang.
     * @param originalExpiry han su dung truoc khi sua (null khi them moi): giu nguyen han cu thi
     *                       khong bat buoc phai o tuong lai, de con sua duoc thong tin thuoc da het han.
     */
    public static String validate(String tenThuoc, String soLuongText, String giaTienText, String donVi,
                                  LocalDate hanSuDung, LocalDate originalExpiry) {
        StringBuilder errors = new StringBuilder();
        if (tenThuoc == null || tenThuoc.isBlank()) {
            errors.append("Tên thuốc không được để trống.\n");
        } else if (tenThuoc.trim().length() > 100) {
            errors.append("Tên thuốc không được vượt quá 100 ký tự.\n");
        }

        Integer soLuong = parseInt(soLuongText);
        if (soLuong == null) {
            errors.append("Số lượng phải là số nguyên.\n");
        } else if (soLuong < 0) {
            errors.append("Số lượng không được âm.\n");
        }

        Double giaTien = parseMoney(giaTienText);
        if (giaTien == null) {
            errors.append("Đơn giá phải là số.\n");
        } else if (giaTien <= 0) {
            errors.append("Đơn giá phải lớn hơn 0.\n");
        }

        if (donVi == null || donVi.isBlank()) {
            errors.append("Vui lòng chọn đơn vị tính.\n");
        } else if (!ALLOWED_UNITS.contains(donVi.trim())) {
            errors.append("Đơn vị tính chỉ gồm: Viên hoặc Chai (QĐ2).\n");
        }

        if (hanSuDung == null) {
            errors.append("Vui lòng chọn hạn sử dụng.\n");
        } else {
            boolean unchanged = hanSuDung.equals(originalExpiry);
            if (!unchanged && !hanSuDung.isAfter(LocalDate.now())) {
                errors.append("Hạn sử dụng phải sau ngày hôm nay.\n");
            }
        }
        return errors.length() == 0 ? null : errors.toString().trim();
    }

    /** Khong cho xoa thuoc da nam trong don thuoc; goi y chuyen sang "Ngung su dung". */
    public static String deleteMedicine(String maThuoc, String tenThuoc) {
        if (MedicineDAO.isUsedInPrescription(maThuoc)) {
            return "Không thể xóa thuốc " + (tenThuoc == null ? maThuoc : tenThuoc)
                    + " vì đã được kê trong đơn thuốc. Hãy chuyển thuốc sang \"" + STATUS_STOPPED + "\" thay vì xóa.";
        }
        try {
            return MedicineDAO.deleteMedicine(maThuoc)
                    ? null
                    : "Không tìm thấy thuốc " + maThuoc + ".";
        } catch (RuntimeException e) {
            return "Không xóa được thuốc vì đang được sử dụng ở chức năng khác.";
        }
    }

    public static Integer parseInt(String text) {
        try {
            return Integer.parseInt(text == null ? "" : text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Nhan "15000", "15,000", "15.000" hoac "15000.0". */
    public static Double parseMoney(String text) {
        if (text == null) {
            return null;
        }
        String value = text.trim().replace(",", "");
        if (value.matches("\\d{1,3}(\\.\\d{3})+")) {
            value = value.replace(".", "");
        }
        try {
            double parsed = Double.parseDouble(value);
            return Double.isFinite(parsed) ? parsed : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
