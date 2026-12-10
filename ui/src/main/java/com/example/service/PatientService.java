package com.example.service;

import com.example.DAO.PatientDAO;
import com.example.model.PatientModel;

import java.time.LocalDate;

/**
 * UC06 - Quan ly benh nhan.
 * Cac ham tra ve null neu hop le / thanh cong, nguoc lai tra ve thong bao loi de hien cho nguoi dung.
 */
public final class PatientService {
    /** So dien thoai 9-11 chu so (cho phep so ban 9 so va di dong 10-11 so). */
    public static final String PHONE_PATTERN = "\\d{9,11}";
    /** Ho ten chi gom chu cai (co dau), khoang trang, dau nhay va gach noi. */
    public static final String NAME_PATTERN = "[\\p{L}][\\p{L} .'-]*";
    public static final int MAX_NAME_LENGTH = 100;
    public static final int MAX_ADDRESS_LENGTH = 255;
    public static final int MAX_AGE = 150;

    private PatientService() {}

    /** Kiem tra du lieu ho so benh nhan truoc khi them/sua. */
    public static String validate(String hoTen, String soDienThoai, LocalDate ngaySinh,
                                  String gioiTinh, String diaChi) {
        StringBuilder errors = new StringBuilder();
        String name = hoTen == null ? "" : hoTen.trim();
        if (name.isEmpty()) {
            errors.append("Vui lòng nhập họ tên.\n");
        } else if (name.length() > MAX_NAME_LENGTH) {
            errors.append("Họ tên không được vượt quá ").append(MAX_NAME_LENGTH).append(" ký tự.\n");
        } else if (!name.matches(NAME_PATTERN)) {
            errors.append("Họ tên chỉ được chứa chữ cái và khoảng trắng.\n");
        }

        String phone = soDienThoai == null ? "" : soDienThoai.trim();
        if (phone.isEmpty()) {
            errors.append("Vui lòng nhập số điện thoại.\n");
        } else if (!phone.matches(PHONE_PATTERN)) {
            errors.append("Số điện thoại phải gồm 9-11 chữ số.\n");
        }

        if (ngaySinh == null) {
            errors.append("Vui lòng chọn ngày sinh.\n");
        } else if (ngaySinh.isAfter(LocalDate.now())) {
            errors.append("Ngày sinh không thể ở tương lai.\n");
        } else if (ngaySinh.isBefore(LocalDate.now().minusYears(MAX_AGE))) {
            errors.append("Ngày sinh không hợp lệ.\n");
        }

        if (gioiTinh == null || gioiTinh.isBlank()) {
            errors.append("Vui lòng chọn giới tính.\n");
        }

        if (diaChi != null && diaChi.trim().length() > MAX_ADDRESS_LENGTH) {
            errors.append("Địa chỉ không được vượt quá ").append(MAX_ADDRESS_LENGTH).append(" ký tự.\n");
        }
        return errors.length() == 0 ? null : errors.toString().trim();
    }

    /** Them ho so benh nhan moi, ma lay tu AppointmentService.nextPatientId(). */
    public static String addPatient(PatientModel patient) {
        String error = validate(patient.getHoTen(), patient.getSoDienThoai(), patient.getNgaySinh(),
                patient.getGioiTinh(), patient.getDiaChi());
        if (error != null) {
            return error;
        }
        if (patient.getMaBenhNhan() == null || patient.getMaBenhNhan().isBlank()) {
            patient.setMaBenhNhan(AppointmentService.nextPatientId());
        }
        normalize(patient);
        return PatientDAO.insert(patient)
                ? null
                : "Không lưu được hồ sơ bệnh nhân. Vui lòng thử lại.";
    }

    public static String updatePatient(PatientModel patient) {
        String error = validate(patient.getHoTen(), patient.getSoDienThoai(), patient.getNgaySinh(),
                patient.getGioiTinh(), patient.getDiaChi());
        if (error != null) {
            return error;
        }
        normalize(patient);
        return PatientDAO.update(patient)
                ? null
                : "Không cập nhật được hồ sơ bệnh nhân. Vui lòng thử lại.";
    }

    /** Khong cho xoa benh nhan da co luot kham (HenKhamBenh) hoac phieu kham (PhieuKhamBenh). */
    public static String deletePatient(PatientModel patient) {
        if (patient == null) {
            return "Vui lòng chọn bệnh nhân cần xóa.";
        }
        if (PatientDAO.hasExamRecords(patient.getMaBenhNhan())) {
            return "Không thể xóa bệnh nhân " + patient.getHoTen() + " (" + patient.getMaBenhNhan()
                    + ") vì đã có lượt khám hoặc phiếu khám.";
        }
        return PatientDAO.delete(patient.getMaBenhNhan())
                ? null
                : "Không xóa được bệnh nhân. Có thể hồ sơ đang được sử dụng ở chức năng khác.";
    }

    private static void normalize(PatientModel patient) {
        patient.setHoTen(patient.getHoTen().trim().replaceAll("\\s+", " "));
        patient.setSoDienThoai(patient.getSoDienThoai().trim());
        patient.setDiaChi(patient.getDiaChi() == null ? "" : patient.getDiaChi().trim());
    }
}
