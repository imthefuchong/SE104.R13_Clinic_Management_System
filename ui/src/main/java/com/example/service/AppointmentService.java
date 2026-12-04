package com.example.service;

import com.example.DAO.HenKhamBenhDAO;
import com.example.DAO.PatientDAO;
import com.example.DAO.QuiDinhDAO;
import com.example.model.AppointmentModel;
import com.example.model.AppointmentRow;
import com.example.model.FilterDate;
import com.example.model.PatientModel;
import com.example.model.Role;
import com.example.model.UserContext;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * UC08 - Quan ly danh sach kham benh trong ngay.
 * Ap dung QD1: moi ngay kham toi da N benh nhan (tham so MAX_PATIENT_PER_DAY, mac dinh 40).
 * Cac ham them/xoa tra ve null neu thanh cong, nguoc lai tra ve thong bao loi cho nguoi dung.
 */
public final class AppointmentService {
    public static final int DEFAULT_MAX_PATIENTS_PER_DAY = 40;

    private AppointmentService() {}

    public static int getMaxPatientsPerDay() {
        BigDecimal value = QuiDinhDAO.getGiaTri("MAX_PATIENT_PER_DAY");
        return value != null ? value.intValue() : DEFAULT_MAX_PATIENTS_PER_DAY;
    }

    public static int countPatients(LocalDate date) {
        return HenKhamBenhDAO.countDistinctPatientsByDate(FilterDate.fromLocalDate(date));
    }

    public static List<AppointmentRow> getDailyList(LocalDate date) {
        return HenKhamBenhDAO.getRowsByDate(date);
    }

    public static String nextPatientId() {
        return "BN" + String.format("%04d", PatientDAO.getNextIdNumber("BN"));
    }

    public static String nextAppointmentId() {
        return "KB" + String.format("%04d", HenKhamBenhDAO.getNextIdNumber("KB"));
    }

    /**
     * Them benh nhan vao danh sach kham cua ngay {@code date}.
     * Neu {@code newPatient} la true thi tao ho so benh nhan moi truoc (UC06).
     */
    public static String addToDailyList(PatientModel patient, boolean newPatient,
                                        String lyDoKham, LocalDate date) {
        if (patient == null || isBlank(patient.getMaBenhNhan())) {
            return "Vui lòng chọn hoặc nhập thông tin bệnh nhân.";
        }
        if (date == null || date.isBefore(LocalDate.now())) {
            return "Không thể lập danh sách khám cho ngày đã qua.";
        }
        if (newPatient) {
            if (isBlank(patient.getHoTen())) {
                return "Vui lòng nhập họ tên bệnh nhân.";
            }
            if (isBlank(patient.getGioiTinh())) {
                return "Vui lòng chọn giới tính.";
            }
            if (patient.getNgaySinh() == null) {
                return "Vui lòng nhập năm sinh hợp lệ.";
            }
        }

        if (HenKhamBenhDAO.existsPatientOnDate(patient.getMaBenhNhan(), date)) {
            return "Bệnh nhân này đã có trong danh sách khám của ngày " + date + ".";
        }

        int max = getMaxPatientsPerDay();
        if (countPatients(date) >= max) {
            return "Đã đạt số lượng bệnh nhân tối đa trong ngày (" + max + " bệnh nhân).";
        }

        String doctorId = pickDoctor(date);
        if (doctorId == null) {
            return "Chưa có bác sĩ nào để phân công. Vui lòng thêm bác sĩ hoặc lịch trực.";
        }

        if (newPatient && !PatientDAO.insert(patient)) {
            return "Không lưu được hồ sơ bệnh nhân. Vui lòng kiểm tra lại thông tin.";
        }

        LocalTime start = date.equals(LocalDate.now())
                ? LocalTime.now().truncatedTo(ChronoUnit.MINUTES)
                : LocalTime.of(8, 0);
        AppointmentModel model = new AppointmentModel();
        model.setMaKhamBenh(nextAppointmentId());
        model.setMaBenhNhan(patient.getMaBenhNhan());
        model.setLyDoKham(isBlank(lyDoKham) ? "Khám bệnh" : lyDoKham.trim());
        model.setNgayKham(date);
        model.setGioBatDau(start);
        model.setGioKetThuc(start.plusMinutes(30));
        model.setMaBacSi(doctorId);

        if (!HenKhamBenhDAO.insert(model)) {
            return "Không thêm được vào danh sách khám. Vui lòng thử lại.";
        }
        return null;
    }

    public static String removeFromDailyList(AppointmentRow row) {
        if (row == null) {
            return "Vui lòng chọn một bệnh nhân trong danh sách.";
        }
        if (row.daKham() || HenKhamBenhDAO.hasMedicalReport(row.maKhamBenh())) {
            return "Bệnh nhân đã có phiếu khám, không thể bỏ khỏi danh sách.";
        }
        return HenKhamBenhDAO.delete(row.maKhamBenh())
                ? null
                : "Không bỏ được bệnh nhân khỏi danh sách.";
    }

    /** Bac si dang dang nhap thi chinh ho phu trach; nguoc lai lay bac si truc trong ngay. */
    private static String pickDoctor(LocalDate date) {
        UserContext user = UserContext.getInstance();
        if (user.getRole() == Role.DOCTOR && user.getUserId() != null) {
            return user.getUserId();
        }
        return HenKhamBenhDAO.findDoctorForDate(date);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
