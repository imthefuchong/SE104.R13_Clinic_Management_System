package com.example.controllers;

import com.example.DAO.MedicineDAO;
import com.example.model.MedicineModel;
import com.example.model.Role;
import com.example.model.UserContext;
import com.example.service.MedicineService;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * UC07 - Them, sua, xoa thuoc.
 * Quyen: Quan tri vien va Quan ly duoc them/sua/xoa; vai tro khac chi xem.
 * Khong cho xoa thuoc da nam trong don thuoc (goi y chuyen sang "Ngung su dung").
 */
public class MedicineDetailController {
    @FXML
    private TextField tfId, tfName, tfQuantity, tfCost, tfGuide;
    @FXML private TextArea tfUse;
    @FXML
    private ComboBox<String> cbUnit, cbStatus;
    @FXML private DatePicker dpExpiry;
    @FXML
    private Button btnAdd, btnUpdate, btnDelete, btnClose;

    private MedicineDataChangeListener dataChangeListener;
    /** Thuoc dang xem/sua; null khi dang them moi. */
    private MedicineModel currentMedicine;
    private boolean readOnly;

    public void setDataChangeListener(MedicineDataChangeListener listener) {
        this.dataChangeListener = listener;
    }

    @FXML
    public void initialize() {
        tfId.setEditable(false);
        tfId.setStyle("-fx-background-color: #f0f0f0;");
        int nextIdNumber = MedicineDAO.getNextIdNumber("T");
        tfId.setText(String.format("T%04d", nextIdNumber)); // VD: T0004 (cùng định dạng dữ liệu mẫu)
        cbUnit.getItems().addAll("Viên", "Vỉ", "Gói", "Ống", "Chai", "Lọ", "Tuýp", "ml", "mg", "g", "mcg", "IU");
        cbUnit.setEditable(true);
        cbStatus.getItems().setAll(MedicineService.STATUS_ACTIVE, MedicineService.STATUS_STOPPED);
        cbStatus.setValue(MedicineService.STATUS_ACTIVE);

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        dpExpiry.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate date) {
                return date == null ? "" : formatter.format(date);
            }

            @Override
            public LocalDate fromString(String text) {
                try {
                    return text == null || text.isBlank() ? null : LocalDate.parse(text.trim(), formatter);
                } catch (DateTimeParseException e) {
                    return null;
                }
            }
        });

        applyMode();
    }

    public void setMedicine(MedicineModel medicineModel) {
        if (medicineModel == null) {
            return;
        }
        currentMedicine = medicineModel;
        tfId.setText(medicineModel.getMaThuoc());
        tfUse.setText(medicineModel.getCongDung());
        tfName.setText(medicineModel.getTenThuoc());
        tfQuantity.setText(String.valueOf(medicineModel.getSoLuong()));
        tfCost.setText(String.format("%.0f", medicineModel.getGiaTien()));
        tfGuide.setText(medicineModel.getHuongDanSuDung());
        cbUnit.setValue(medicineModel.getDonVi());
        cbUnit.getEditor().setText(medicineModel.getDonVi());
        cbStatus.setValue(medicineModel.getTrangThai());
        dpExpiry.setValue(medicineModel.getHanSuDung());
        applyMode();
    }

    public void setReadOnly(boolean readOnly) {
        this.readOnly = readOnly;
        applyMode();
    }

    /** Hien nut theo che do (them moi / sua) va theo vai tro. */
    private void applyMode() {
        boolean canEdit = canManageMedicine() && !readOnly;
        boolean isNew = currentMedicine == null;

        setShown(btnAdd, canEdit && isNew);
        setShown(btnUpdate, canEdit && !isNew);
        setShown(btnDelete, canEdit && !isNew);

        tfName.setEditable(canEdit);
        tfUse.setEditable(canEdit);
        tfQuantity.setEditable(canEdit);
        tfCost.setEditable(canEdit);
        tfGuide.setEditable(canEdit);
        cbUnit.setDisable(!canEdit);
        cbStatus.setDisable(!canEdit);
        dpExpiry.setDisable(!canEdit);
    }

    private static boolean canManageMedicine() {
        Role role = UserContext.getInstance().getRole();
        return role == null || role == Role.ADMIN || role == Role.MANAGER;
    }

    private static void setShown(Control control, boolean shown) {
        control.setVisible(shown);
        control.setManaged(shown);
    }

    private String getUnitText() {
        String unit = cbUnit.getEditor().getText();
        if ((unit == null || unit.isBlank()) && cbUnit.getValue() != null) {
            unit = cbUnit.getValue();
        }
        return unit == null ? "" : unit.trim();
    }

    /** Doc form; tra ve null va bao loi neu du lieu khong hop le. */
    private MedicineModel readForm() {
        // DatePicker chi cap nhat value khi mat focus, nen doc lai chu dang go
        LocalDate expiry = dpExpiry.getConverter().fromString(dpExpiry.getEditor().getText());
        if (expiry == null && (dpExpiry.getEditor().getText() == null || dpExpiry.getEditor().getText().isBlank())) {
            expiry = dpExpiry.getValue();
        }
        String error = MedicineService.validate(tfName.getText(), tfQuantity.getText(), tfCost.getText(),
                getUnitText(), expiry, currentMedicine == null ? null : currentMedicine.getHanSuDung());
        if (error != null) {
            showAlert("Dữ liệu không hợp lệ", error, Alert.AlertType.WARNING);
            return null;
        }
        MedicineModel medicine = new MedicineModel(
                tfId.getText(),
                tfName.getText().trim(),
                tfUse.getText() == null ? "" : tfUse.getText().trim(),
                MedicineService.parseInt(tfQuantity.getText()),
                MedicineService.parseMoney(tfCost.getText()),
                getUnitText(),
                tfGuide.getText() == null ? "" : tfGuide.getText().trim(),
                cbStatus.getValue());
        medicine.setHanSuDung(expiry);
        return medicine;
    }

    public void add(ActionEvent actionEvent) {
        MedicineModel medicine = readForm();
        if (medicine == null) {
            return;
        }
        try {
            if (MedicineDAO.getMedicineById(medicine.getMaThuoc()) != null) {
                showAlert("Thất bại", "Mã thuốc " + medicine.getMaThuoc() + " đã tồn tại!", Alert.AlertType.ERROR);
                return;
            }
            if (MedicineDAO.insertMedicine(medicine, medicine.getHanSuDung())) {
                showAlert("Thành công", "Thêm thuốc thành công!", Alert.AlertType.INFORMATION);
                close();
                if (dataChangeListener != null) {
                    dataChangeListener.onDataChanged(medicine, "INSERT");
                }
            } else {
                showAlert("Thất bại", "Thêm thuốc thất bại! Vui lòng kiểm tra lại thông tin.", Alert.AlertType.ERROR);
            }
        } catch (RuntimeException ex) {
            ex.printStackTrace();
            showAlert("Thất bại", "Không thêm được thuốc: " + rootMessage(ex), Alert.AlertType.ERROR);
        }
    }

    public void update(ActionEvent actionEvent) {
        MedicineModel medicine = readForm();
        if (medicine == null) {
            return;
        }
        try {
            if (MedicineDAO.updateMedicine(medicine)) {
                showAlert("Thành công", "Cập nhật thuốc thành công!", Alert.AlertType.INFORMATION);
                close();
                if (dataChangeListener != null) {
                    dataChangeListener.onDataChanged(medicine, "UPDATE");
                }
            } else {
                showAlert("Thất bại", "Cập nhật thuốc thất bại! Thuốc không tồn tại.", Alert.AlertType.ERROR);
            }
        } catch (RuntimeException ex) {
            ex.printStackTrace();
            showAlert("Thất bại", "Không cập nhật được thuốc: " + rootMessage(ex), Alert.AlertType.ERROR);
        }
    }

    public void delete(ActionEvent actionEvent) {
        String id = tfId.getText();
        String name = tfName.getText();
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xóa thuốc");
        confirm.setHeaderText(null);
        confirm.setContentText("Xóa thuốc " + name + " (" + id + ") khỏi danh mục?");
        if (confirm.showAndWait().filter(ButtonType.OK::equals).isEmpty()) {
            return;
        }
        String error = MedicineService.deleteMedicine(id, name);
        if (error != null) {
            showAlert("Không thể xóa", error, Alert.AlertType.ERROR);
            return;
        }
        showAlert("Thành công", "Xóa thuốc thành công!", Alert.AlertType.INFORMATION);
        close();
        if (dataChangeListener != null) {
            dataChangeListener.onDataChanged(new MedicineModel(id, "", "", 0, 0, "", ""), "DELETE");
        }
    }

    @FXML
    private void closeDialog() {
        close();
    }

    private void close() {
        Stage stage = (Stage) btnClose.getScene().getWindow();
        stage.close();
    }

    private static String rootMessage(Throwable ex) {
        Throwable cause = ex;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause.getMessage();
    }

    private void showAlert(String title, String content, Alert.AlertType type) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}
