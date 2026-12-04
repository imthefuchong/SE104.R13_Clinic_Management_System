package com.example.controllers;

import com.example.DAO.PatientDAO;
import com.example.model.PatientModel;
import com.example.service.AppointmentService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * UC08 - Form tiep nhan benh nhan vao danh sach kham trong ngay.
 * - Benh nhan da co ho so: nhap ma hoac bam "Chon benh nhan da co ho so".
 * - Benh nhan moi: de trong ma, nhap thong tin; he thong tu cap ma va luu ho so (UC06).
 */
public class AppointmentDetailController {

    @FXML private TextField txtNgayKham;
    @FXML private TextField txtMaBenhNhan;
    @FXML private TextField txtHoTen;
    @FXML private ComboBox<String> cbGioiTinh;
    @FXML private TextField txtNamSinh;
    @FXML private TextField txtDiaChi;
    @FXML private TextField txtSoDienThoai;
    @FXML private TextField txtSoThuTu;

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private LocalDate examDate = LocalDate.now();
    private Runnable onSaved;
    private boolean existingPatientSelected = false;

    @FXML
    private void initialize() {
        cbGioiTinh.setItems(FXCollections.observableArrayList("Nam", "Nữ"));
        setExamDate(LocalDate.now());
        txtMaBenhNhan.clear();
    }

    public void setExamDate(LocalDate date) {
        examDate = date == null ? LocalDate.now() : date;
        txtNgayKham.setText(examDate.format(DATE_FORMAT));
        txtSoThuTu.setText(String.valueOf(AppointmentService.getDailyList(examDate).size() + 1));
    }

    public void setOnSaved(Runnable onSaved) {
        this.onSaved = onSaved;
    }

    @FXML
    private void handleChonBenhNhanCu() {
        List<PatientModel> patients = PatientDAO.getAll();
        if (patients.isEmpty()) {
            showAlert(Alert.AlertType.INFORMATION, "Chưa có hồ sơ bệnh nhân nào trong hệ thống.");
            return;
        }
        ChoiceDialog<PatientModel> dialog = new ChoiceDialog<>(patients.get(0), patients);
        dialog.initOwner(txtHoTen.getScene().getWindow());
        dialog.setTitle("Chọn bệnh nhân đã có hồ sơ");
        dialog.setHeaderText(null);
        dialog.setContentText("Bệnh nhân:");
        dialog.showAndWait().ifPresent(this::displayPatient);
    }

    private void displayPatient(PatientModel patient) {
        existingPatientSelected = true;
        txtMaBenhNhan.setText(patient.getMaBenhNhan());
        txtHoTen.setText(patient.getHoTen());
        cbGioiTinh.setValue(patient.getGioiTinh());
        txtNamSinh.setText(patient.getNgaySinh() == null
                ? "" : String.valueOf(patient.getNgaySinh().getYear()));
        txtDiaChi.setText(patient.getDiaChi() == null ? "" : patient.getDiaChi());
        txtSoDienThoai.setText(patient.getSoDienThoai() == null ? "" : patient.getSoDienThoai());

        // Ho so da co chi dung de chon; muon sua thong tin thi vao man hinh Benh nhan (UC06).
        txtHoTen.setEditable(false);
        cbGioiTinh.setDisable(true);
        txtNamSinh.setEditable(false);
        txtDiaChi.setEditable(false);
        txtSoDienThoai.setEditable(false);
    }

    @FXML
    private void handleThemVaoDanhSach() {
        String maBenhNhan = txtMaBenhNhan.getText() == null ? "" : txtMaBenhNhan.getText().trim();
        PatientModel patient;
        boolean newPatient;

        if (!maBenhNhan.isEmpty()) {
            patient = PatientDAO.getById(maBenhNhan);
            if (patient == null) {
                showAlert(Alert.AlertType.WARNING,
                        "Không tìm thấy hồ sơ bệnh nhân " + maBenhNhan
                                + ".\nĐể trống ô mã bệnh nhân nếu là bệnh nhân mới.");
                return;
            }
            newPatient = false;
        } else {
            String hoTen = txtHoTen.getText() == null ? "" : txtHoTen.getText().trim();
            if (hoTen.isEmpty()) {
                showAlert(Alert.AlertType.WARNING, "Vui lòng nhập họ tên bệnh nhân.");
                return;
            }
            LocalDate birth = parseBirth(txtNamSinh.getText());
            if (birth == null) {
                showAlert(Alert.AlertType.WARNING,
                        "Năm sinh không hợp lệ. Nhập năm (ví dụ 1995) hoặc ngày/tháng/năm.");
                return;
            }
            String phone = txtSoDienThoai.getText() == null ? "" : txtSoDienThoai.getText().trim();
            if (!phone.isEmpty() && !phone.matches("\\d{9,11}")) {
                showAlert(Alert.AlertType.WARNING, "Số điện thoại phải gồm 9 đến 11 chữ số.");
                return;
            }
            patient = new PatientModel(
                    AppointmentService.nextPatientId(),
                    hoTen,
                    birth,
                    phone,
                    cbGioiTinh.getValue(),
                    txtDiaChi.getText() == null ? "" : txtDiaChi.getText().trim()
            );
            newPatient = true;
        }

        String error = AppointmentService.addToDailyList(patient, newPatient, null, examDate);
        if (error != null) {
            showAlert(Alert.AlertType.WARNING, error);
            return;
        }

        if (onSaved != null) {
            onSaved.run();
        }
        showAlert(Alert.AlertType.INFORMATION,
                "Đã thêm " + patient.getHoTen() + " vào danh sách khám ngày "
                        + examDate.format(DATE_FORMAT) + ".");
        ((Stage) txtHoTen.getScene().getWindow()).close();
    }

    /** Chap nhan "1995" (-> 01/01/1995) hoac "dd/MM/yyyy". Tra ve null neu khong hop le. */
    static LocalDate parseBirth(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String value = text.trim();
        try {
            if (value.matches("\\d{4}")) {
                int year = Integer.parseInt(value);
                if (year < 1900 || year > LocalDate.now().getYear()) {
                    return null;
                }
                return LocalDate.of(year, 1, 1);
            }
            LocalDate date = LocalDate.parse(value, DATE_FORMAT);
            return date.isAfter(LocalDate.now()) || date.getYear() < 1900 ? null : date;
        } catch (DateTimeException | NumberFormatException e) {
            return null;
        }
    }

    @FXML
    private void handleHuy() {
        ((Stage) txtHoTen.getScene().getWindow()).close();
    }

    private void showAlert(Alert.AlertType type, String message) {
        Alert alert = new Alert(type);
        alert.initOwner(txtHoTen.getScene().getWindow());
        alert.setTitle("Thông báo");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
