package com.example.controllers;

import com.example.DAO.PatientReportDAO;
import com.example.DAO.PatientReportDAO.MedicineUsageRow;
import com.example.model.PatientReportModel;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

public class MonthlyReportController {
    @FXML private Label lblPatient, lblMedicine;
    @FXML private ComboBox<Integer> cbMonthPatient, cbMonthMedicine, cbYearPatient, cbYearMedicine;
    @FXML private TableView<MedicineUsageRow> tvMedicine;
    @FXML private TableColumn<MedicineUsageRow, String> numberMedicineCol, medicineCol, unitCol, quantityCol, useCol;
    @FXML private TableView<PatientReportModel> tvPatient;
    @FXML private TableColumn<PatientReportModel, String> numberPatientCol, patientCountCol, dateCol, revenueCol, rateCol;

    private final NumberFormat currencyFormat = NumberFormat.getIntegerInstance(Locale.US);

    @FXML
    private void initialize() {
        setupPatientTable();
        setupMedicineTable();
        setupComboBoxes();

        loadPatientReportTable();
        loadMedicineReportTable();
    }

    private void setupPatientTable() {
        numberPatientCol.prefWidthProperty().bind(tvPatient.widthProperty().multiply(0.12));
        dateCol.prefWidthProperty().bind(tvPatient.widthProperty().multiply(0.22));
        patientCountCol.prefWidthProperty().bind(tvPatient.widthProperty().multiply(0.20));
        revenueCol.prefWidthProperty().bind(tvPatient.widthProperty().multiply(0.26));
        rateCol.prefWidthProperty().bind(tvPatient.widthProperty().multiply(0.20));

        numberPatientCol.setCellValueFactory(cellData ->
                new SimpleStringProperty(String.valueOf(tvPatient.getItems().indexOf(cellData.getValue()) + 1)));

        patientCountCol.setCellValueFactory(cellData ->
                new SimpleStringProperty(String.valueOf(cellData.getValue().getPatientCount())));

        dateCol.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getDate().toString()));

        revenueCol.setCellValueFactory(cellData ->
                new SimpleStringProperty(currencyFormat.format(Math.round(cellData.getValue().getRevenue()))));

        rateCol.setCellValueFactory(cellData ->
                new SimpleStringProperty(String.format("%.2f%%", cellData.getValue().getRate() * 100)));
    }

    private void setupMedicineTable() {
        numberMedicineCol.prefWidthProperty().bind(tvMedicine.widthProperty().multiply(0.12));
        medicineCol.prefWidthProperty().bind(tvMedicine.widthProperty().multiply(0.32));
        unitCol.prefWidthProperty().bind(tvMedicine.widthProperty().multiply(0.18));
        quantityCol.prefWidthProperty().bind(tvMedicine.widthProperty().multiply(0.19));
        useCol.prefWidthProperty().bind(tvMedicine.widthProperty().multiply(0.19));

        numberMedicineCol.setCellValueFactory(cellData ->
                new SimpleStringProperty(String.valueOf(tvMedicine.getItems().indexOf(cellData.getValue()) + 1)));

        medicineCol.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().tenThuoc()));

        unitCol.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().donVi()));

        quantityCol.setCellValueFactory(cellData ->
                new SimpleStringProperty(String.valueOf(cellData.getValue().tongSoLuong())));

        useCol.setCellValueFactory(cellData ->
                new SimpleStringProperty(String.valueOf(cellData.getValue().soLanDung())));
    }

    private void setupComboBoxes() {
        cbMonthPatient.getItems().addAll(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12);
        cbMonthPatient.getSelectionModel().select(LocalDate.now().getMonthValue() - 1);

        int currentYear = LocalDate.now().getYear();
        for (int i = 2020; i <= currentYear; i++) {
            cbYearPatient.getItems().add(i);
        }
        cbYearPatient.getSelectionModel().select(Integer.valueOf(currentYear));

        cbMonthPatient.setOnAction(event -> loadPatientReportTable());
        cbYearPatient.setOnAction(event -> loadPatientReportTable());

        cbMonthMedicine.getItems().addAll(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12);
        cbMonthMedicine.getSelectionModel().select(LocalDate.now().getMonthValue() - 1);

        for (int i = 2020; i <= currentYear; i++) {
            cbYearMedicine.getItems().add(i);
        }
        cbYearMedicine.getSelectionModel().select(Integer.valueOf(currentYear));

        cbMonthMedicine.setOnAction(event -> loadMedicineReportTableAsync());
        cbYearMedicine.setOnAction(event -> loadMedicineReportTableAsync());
    }

    private void loadPatientReportTable() {
        int selectedMonth = cbMonthPatient.getValue() != null ? cbMonthPatient.getValue() : LocalDate.now().getMonthValue();
        int selectedYear = cbYearPatient.getValue() != null ? cbYearPatient.getValue() : LocalDate.now().getYear();

        List<PatientReportModel> reportList =
                PatientReportDAO.getDailyPatientReportsByMonth(selectedYear, selectedMonth);
        tvPatient.setItems(FXCollections.observableArrayList(reportList));
    }

    private void loadMedicineReportTableAsync() {
        cbMonthMedicine.setDisable(true);
        cbYearMedicine.setDisable(true);

        Task<List<MedicineUsageRow>> task = new Task<>() {
            @Override
            protected List<MedicineUsageRow> call() {
                int month = cbMonthMedicine.getValue() != null ? cbMonthMedicine.getValue() : LocalDate.now().getMonthValue();
                int year = cbYearMedicine.getValue() != null ? cbYearMedicine.getValue() : LocalDate.now().getYear();
                return PatientReportDAO.getMedicineUsageByMonth(year, month);
            }

            @Override
            protected void succeeded() {
                Platform.runLater(() -> {
                    tvMedicine.setItems(FXCollections.observableArrayList(getValue()));
                    cbMonthMedicine.setDisable(false);
                    cbYearMedicine.setDisable(false);
                });
            }

            @Override
            protected void failed() {
                Platform.runLater(() -> {
                    cbMonthMedicine.setDisable(false);
                    cbYearMedicine.setDisable(false);
                });
            }
        };

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    private void loadMedicineReportTable() {
        int month = cbMonthMedicine.getValue() != null ? cbMonthMedicine.getValue() : LocalDate.now().getMonthValue();
        int year = cbYearMedicine.getValue() != null ? cbYearMedicine.getValue() : LocalDate.now().getYear();
        List<MedicineUsageRow> list = PatientReportDAO.getMedicineUsageByMonth(year, month);
        tvMedicine.setItems(FXCollections.observableArrayList(list));
    }
}