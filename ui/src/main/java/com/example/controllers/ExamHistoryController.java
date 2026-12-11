package com.example.controllers;

import com.example.DAO.MedicalReportDAO;
import com.example.model.MedicalReportModel;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class ExamHistoryController {
    private record ExamHistoryEntry(
            String stt,
            String maKhamBenh,
            String maPhieuKham,
            String hoTen,
            LocalDate ngayKham,
            String loaiBenh,
            String trieuChung
    ) {}

    @FXML private TextField tfHoTen;
    @FXML private DatePicker dpNgayKham;
    @FXML private ComboBox<String> cbLoaiBenh;
    @FXML private TextField tfTrieuChung;
    @FXML private TableView<ExamHistoryEntry> tvHistory;
    @FXML private TableColumn<ExamHistoryEntry, String> colSTT;
    @FXML private TableColumn<ExamHistoryEntry, String> colHoTen;
    @FXML private TableColumn<ExamHistoryEntry, String> colNgayKham;
    @FXML private TableColumn<ExamHistoryEntry, String> colLoaiBenh;
    @FXML private TableColumn<ExamHistoryEntry, String> colTrieuChung;
    @FXML private Label lblCount;
    @FXML private Button btnViewReport;

    private final ObservableList<ExamHistoryEntry> history = FXCollections.observableArrayList();
    private FilteredList<ExamHistoryEntry> filteredHistory;
    private final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @FXML
    private void initialize() {
        tvHistory.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY
        );
        dpNgayKham.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate date) {
                return date == null ? "" : formatter.format(date);
            }

            @Override
            public LocalDate fromString(String value) {
                return value == null || value.isBlank()
                        ? null
                        : LocalDate.parse(value, formatter);
            }
        });

        colSTT.setCellValueFactory(row -> new ReadOnlyStringWrapper(row.getValue().stt()));
        colHoTen.setCellValueFactory(row -> new ReadOnlyStringWrapper(row.getValue().hoTen()));
        colNgayKham.setCellValueFactory(row -> new ReadOnlyStringWrapper(
                row.getValue().ngayKham() == null ? "" : row.getValue().ngayKham().format(formatter)
        ));
        colLoaiBenh.setCellValueFactory(row -> new ReadOnlyStringWrapper(row.getValue().loaiBenh()));
        colTrieuChung.setCellValueFactory(row -> new ReadOnlyStringWrapper(row.getValue().trieuChung()));

        filteredHistory = new FilteredList<>(history, row -> true);
        tvHistory.setItems(filteredHistory);
        tvHistory.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldVal, selected) -> btnViewReport.setDisable(selected == null)
        );
        tvHistory.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                handleViewReport();
            }
        });

        loadHistoryFromDatabase();
    }

    private void loadHistoryFromDatabase() {
        history.clear();
        Set<String> diseases = new LinkedHashSet<>();
        diseases.add("Tất cả");

        List<MedicalReportModel> reports = MedicalReportDAO.getAllMedicalReports();
        int idx = 1;
        for (MedicalReportModel r : reports) {
            String hoTen = r.getHoTen() == null ? "" : r.getHoTen().trim();
            LocalDate ngayKham = r.getNgayKham();
            String chanDoan = r.getChanDoan() == null ? "" : r.getChanDoan().trim();
            String trieuChung = r.getLyDoKham() == null ? "" : r.getLyDoKham().trim();
            if (!chanDoan.isEmpty()) {
                diseases.add(chanDoan);
            }
            history.add(new ExamHistoryEntry(
                    String.valueOf(idx++),
                    r.getMaKhamBenh(),
                    r.getMaPhieuKham(),
                    hoTen,
                    ngayKham,
                    chanDoan,
                    trieuChung
            ));
        }

        String currentChoice = cbLoaiBenh.getValue();
        cbLoaiBenh.setItems(FXCollections.observableArrayList(diseases));
        cbLoaiBenh.setValue(currentChoice != null && diseases.contains(currentChoice) ? currentChoice : "Tất cả");

        btnViewReport.setDisable(filteredHistory.isEmpty());
        if (!filteredHistory.isEmpty()) {
            tvHistory.getSelectionModel().selectFirst();
        }
        updateCount();
    }

    @FXML
    private void handleSearch() {
        String name = normalize(tfHoTen.getText());
        String symptoms = normalize(tfTrieuChung.getText());
        LocalDate date = dpNgayKham.getValue();
        String disease = cbLoaiBenh.getValue();

        filteredHistory.setPredicate(row ->
                (name.isEmpty() || normalize(row.hoTen()).contains(name))
                        && (date == null || date.equals(row.ngayKham()))
                        && (disease == null || "Tất cả".equals(disease)
                                || disease.equalsIgnoreCase(row.loaiBenh()))
                        && (symptoms.isEmpty() || normalize(row.trieuChung()).contains(symptoms))
        );
        btnViewReport.setDisable(filteredHistory.isEmpty());
        if (!filteredHistory.isEmpty()) {
            tvHistory.getSelectionModel().selectFirst();
        }
        updateCount();
    }

    @FXML
    private void handleReset() {
        tfHoTen.clear();
        dpNgayKham.setValue(null);
        cbLoaiBenh.setValue("Tất cả");
        tfTrieuChung.clear();
        loadHistoryFromDatabase();
        filteredHistory.setPredicate(row -> true);
        updateCount();
    }

    @FXML
    private void handleViewReport() {
        ExamHistoryEntry selectedEntry = tvHistory.getSelectionModel().getSelectedItem();
        if (selectedEntry == null && !filteredHistory.isEmpty()) {
            selectedEntry = filteredHistory.get(0);
        }
        if (selectedEntry == null || selectedEntry.maKhamBenh() == null) {
            return;
        }

        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/views/medical_report.fxml")
            );
            Parent reportView = loader.load();
            MedicalReportController controller = loader.getController();
            controller.setOnSaved(this::loadHistoryFromDatabase);
            controller.loadMedicalReportByMaKhamBenh(selectedEntry.maKhamBenh());

            Stage dialog = new Stage();
            dialog.setTitle("Phiếu khám bệnh - " + selectedEntry.maPhieuKham());
            dialog.initModality(Modality.APPLICATION_MODAL);
            if (tvHistory.getScene() != null && tvHistory.getScene().getWindow() != null) {
                dialog.initOwner(tvHistory.getScene().getWindow());
            }
            dialog.setScene(new Scene(reportView, 900, 720));
            dialog.showAndWait();
        } catch (IOException exception) {
            exception.printStackTrace();
            showError("Không thể mở phiếu khám bệnh: " + exception.getMessage());
        }
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase();
    }

    private void updateCount() {
        lblCount.setText("Tổng số lịch sử: " + filteredHistory.size());
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Lỗi");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
