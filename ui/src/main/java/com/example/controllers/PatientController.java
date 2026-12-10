package com.example.controllers;

import com.example.DAO.PatientDAO;
import com.example.model.PatientModel;
import com.example.service.PatientService;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.List;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class PatientController implements PatientDataChangeListener {
    @FXML
    private TableView<PatientModel> tvPatient;
    @FXML
    private TableColumn<PatientModel, String> nameCol;
    @FXML
    private TableColumn<PatientModel, String> idCol;
    @FXML
    private TableColumn<PatientModel, String> genderCol;
    @FXML
    private TableColumn<PatientModel, String> phoneCol;
    @FXML
    private TableColumn<PatientModel, String> birthCol;
    @FXML
    private TableColumn<PatientModel, String> addressCol;
    @FXML
    private TextField tfSearch;
    @FXML
    private Label lblTotalPatients;
    @FXML
    private Button btnSearchHistory;
    @FXML
    private Button btnAddPatient;
    @FXML
    private Button btnEditPatient;
    @FXML
    private Button btnDeletePatient;

    private ObservableList<PatientModel> patientList;
    private FilteredList<PatientModel> filteredData;
    private Runnable onDataChanged;
    private Runnable onOpenHistory;

    @FXML
    public void initialize() {
        nameCol.prefWidthProperty().bind(tvPatient.widthProperty().multiply(0.19));
        idCol.prefWidthProperty().bind(tvPatient.widthProperty().multiply(0.15));
        genderCol.prefWidthProperty().bind(tvPatient.widthProperty().multiply(0.12));
        phoneCol.prefWidthProperty().bind(tvPatient.widthProperty().multiply(0.16));
        birthCol.prefWidthProperty().bind(tvPatient.widthProperty().multiply(0.12));
        addressCol.prefWidthProperty().bind(tvPatient.widthProperty().multiply(0.26));

        // Thiết lập cách hiển thị dữ liệu cho mỗi cột
        setupTableColumns();

        // Load dữ liệu
        loadPatientData();

        tvPatient.setOnMouseClicked((event) -> {
            if (event.getClickCount() == 2) {
                PatientModel patientModel = tvPatient.getSelectionModel().getSelectedItem();
                if (patientModel != null) {
                    showPatientDetailPopUp(patientModel);
                }
            }
        });

        // Thiết lập tìm kiếm
        setupSearch();

        // Nút Xem/Sửa, Xóa chỉ bật khi đã chọn bệnh nhân
        btnEditPatient.setDisable(true);
        btnDeletePatient.setDisable(true);
        tvPatient.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldValue, selected) -> {
                    btnEditPatient.setDisable(selected == null);
                    btnDeletePatient.setDisable(selected == null);
                });

        // Số lượng bệnh nhân
        updatePatientCount();
    }

    public void setOnOpenHistory(Runnable onOpenHistory) {
        this.onOpenHistory = onOpenHistory;
    }

    @FXML
    private void handleOpenHistory() {
        if (onOpenHistory != null) {
            onOpenHistory.run();
        } else {
            showAlert("Không thể mở", "Chức năng tra cứu lịch sử khám chưa được nối với điều hướng.");
        }
    }

    /** UC06 - Thêm hồ sơ bệnh nhân mới (mã lấy từ AppointmentService.nextPatientId). */
    @FXML
    private void handleAddPatient() {
        showPatientDetailPopUp(null);
    }

    @FXML
    private void handleEditPatient() {
        PatientModel selected = tvPatient.getSelectionModel().getSelectedItem();
        if (selected != null) {
            showPatientDetailPopUp(selected);
        }
    }

    /** UC06 - Xóa bệnh nhân; bệnh nhân đã có lượt khám hoặc phiếu khám thì bị chặn. */
    @FXML
    private void handleDeletePatient() {
        PatientModel selected = tvPatient.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert("Chưa chọn bệnh nhân", "Vui lòng chọn bệnh nhân cần xóa.");
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xóa bệnh nhân");
        confirm.setHeaderText(null);
        confirm.setContentText("Xóa hồ sơ bệnh nhân " + selected.getHoTen()
                + " (" + selected.getMaBenhNhan() + ")?");
        confirm.showAndWait().filter(ButtonType.OK::equals).ifPresent(answer -> {
            String error = PatientService.deletePatient(selected);
            if (error != null) {
                showAlert("Không thể xóa", error);
                return;
            }
            onDataChanged(selected, "DELETE");
        });
    }

    /** patientModel == null nghĩa là mở form thêm mới. */
    private void showPatientDetailPopUp(PatientModel patientModel) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/patient_detail_dialog.fxml"));
            Parent root = loader.load();

            // Lấy controller để truyền dữ liệu
            PatientDetailDialogController controller = loader.getController();
            if (patientModel == null) {
                controller.setNewPatientMode();
            } else {
                controller.setPatient(patientModel);
            }

            // Tạo stage mới (window mới)
            Stage dialogStage = new Stage();
            dialogStage.setTitle(patientModel == null ? "Thêm bệnh nhân" : "Chi tiết bệnh nhân");
            dialogStage.initModality(Modality.APPLICATION_MODAL);
            dialogStage.setScene(new Scene(root));

            // SET DIALOG STAGE CHO CONTROLLER
            controller.setDialogStage(dialogStage);
            controller.setDataChangeListener(this);

            dialogStage.showAndWait();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
                                    
    private void setupTableColumns() {
        // Thiết lập cách hiển thị dữ liệu cho từng cột
        idCol.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleStringProperty(cellData.getValue().getMaBenhNhan()));

        nameCol.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleStringProperty(cellData.getValue().getHoTen()));

        phoneCol.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleStringProperty(cellData.getValue().getSoDienThoai()));

        birthCol.setCellValueFactory(cellData -> {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy");
            return new javafx.beans.property.SimpleStringProperty(
                    cellData.getValue().getNgaySinh() == null
                            ? ""
                            : cellData.getValue().getNgaySinh().format(formatter));
        });

        genderCol.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleStringProperty(cellData.getValue().getGioiTinh()));

        addressCol.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleStringProperty(
                        cellData.getValue().getDiaChi() == null ? "" : cellData.getValue().getDiaChi()));
    }

    @Override
    public void onDataChanged(PatientModel updatedPatient, String action) {
        ObservableList<TableColumn<PatientModel, ?>> sortOrder = FXCollections.observableArrayList(tvPatient.getSortOrder());
        int selectedIndex = tvPatient.getSelectionModel().getSelectedIndex();
        if ("INSERT".equals(action)) {
            patientList.add(updatedPatient);
        } else if ("UPDATE".equals(action)) {
            for (int i = 0; i < patientList.size(); i++) {
                if (patientList.get(i).getMaBenhNhan().equals(updatedPatient.getMaBenhNhan())) {
                    patientList.set(i, updatedPatient);
                    break;
                }
            }
        } else if ("DELETE".equals(action)) {
            patientList.removeIf(p -> p.getMaBenhNhan().equals(updatedPatient.getMaBenhNhan()));
        }

        updatePatientCount();
        tvPatient.getSortOrder().setAll(sortOrder);
        if (selectedIndex >= 0 && selectedIndex < tvPatient.getItems().size()) {
            tvPatient.getSelectionModel().select(selectedIndex);
            tvPatient.scrollTo(selectedIndex);
        }
    }


    private void loadPatientData() {
        List<PatientModel> list = null;
        try {
            list = PatientDAO.getAll();
        } catch (Exception e) {
            System.err.println("Không thể nạp dữ liệu bệnh nhân từ DB: " + e.getMessage());
        }

        if (list == null) {
            list = List.of();
        }

        patientList = FXCollections.observableArrayList(list);
        filteredData = new FilteredList<>(patientList, p -> true);

        SortedList<PatientModel> sortedData = new SortedList<>(filteredData);
        sortedData.comparatorProperty().bind(tvPatient.comparatorProperty());

        tvPatient.setItems(sortedData);
        updatePatientCount();
    }

    private void setupSearch() {
        // Lắng nghe thay đổi trong ô tìm kiếm
        tfSearch.textProperty().addListener((observable, oldValue, newValue) -> {
            filteredData.setPredicate(patient -> {
                // Nếu filter text rỗng, hiển thị tất cả
                if (newValue == null || newValue.isEmpty()) {
                    return true;
                }

                // So sánh tên, mã bệnh nhân, số điện thoại
                String lowerCaseFilter = newValue.toLowerCase();

                if (patient.getHoTen() != null && patient.getHoTen().toLowerCase().contains(lowerCaseFilter)) {
                    return true;
                } else if (patient.getMaBenhNhan().toLowerCase().contains(lowerCaseFilter)) {
                    return true;
                } else if (patient.getSoDienThoai() != null
                        && patient.getSoDienThoai().toLowerCase().contains(lowerCaseFilter)) {
                    return true;
                } else if (patient.getDiaChi() != null
                        && patient.getDiaChi().toLowerCase().contains(lowerCaseFilter)) {
                    return true;
                }
                return false; // Không khớp
            });
        });
    }

    private void updatePatientCount() {
        lblTotalPatients.setText("Tổng số bệnh nhân (" + patientList.size() + ")");
    }

    private void showAlert(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    // Method để refresh dữ liệu sau khi thêm/sửa/xóa
    public void refreshData() {
        loadPatientData();
    }
}
