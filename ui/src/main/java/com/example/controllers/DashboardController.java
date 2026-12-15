package com.example.controllers;

import com.example.DAO.PatientReportDAO;
import com.example.model.AppointmentRow;
import com.example.service.AppointmentService;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

public class DashboardController {

    @FXML private DatePicker dpWorkingDate;
    @FXML private Label lblReceived;
    @FXML private Label lblWaiting;
    @FXML private Label lblExamined;
    @FXML private Label lblRevenueSummary;

    @FXML private TableView<AppointmentRow> tblAppointments;
    @FXML private TableColumn<AppointmentRow, String> colOrder;
    @FXML private TableColumn<AppointmentRow, String> colPatientId;
    @FXML private TableColumn<AppointmentRow, String> colFullName;
    @FXML private TableColumn<AppointmentRow, String> colGender;
    @FXML private TableColumn<AppointmentRow, String> colBirthYear;
    @FXML private TableColumn<AppointmentRow, String> colAddress;
    @FXML private TableColumn<AppointmentRow, String> colStatus;

    private Runnable openAppointmentList;
    private final NumberFormat currencyFormat = NumberFormat.getIntegerInstance(Locale.US);

    @FXML
    private void initialize() {
        tblAppointments.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY
        );
        configureColumn(colOrder, row -> String.valueOf(tblAppointments.getItems().indexOf(row) + 1));
        configureColumn(colPatientId, row -> safe(row.maBenhNhan()));
        configureColumn(colFullName, row -> safe(row.hoTen()));
        configureColumn(colGender, row -> safe(row.gioiTinh()));
        configureColumn(colBirthYear, row -> safe(row.namSinh()));
        configureColumn(colAddress, row -> safe(row.diaChi()));
        configureColumn(colStatus, AppointmentRow::status);

        dpWorkingDate.setValue(LocalDate.now());
        dpWorkingDate.valueProperty().addListener(
                (observable, oldDate, newDate) -> refreshData()
        );

        refreshData();
    }

    private void configureColumn(
            TableColumn<AppointmentRow, String> column,
            Function<AppointmentRow, String> valueProvider
    ) {
        column.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(valueProvider.apply(cell.getValue()))
        );
        column.setSortable(false);
    }

    public void refreshData() {
        LocalDate workingDate = dpWorkingDate.getValue() != null ? dpWorkingDate.getValue() : LocalDate.now();
        List<AppointmentRow> rows = AppointmentService.getDailyList(workingDate);

        tblAppointments.setItems(FXCollections.observableArrayList(rows));

        long waiting = rows.stream()
                .filter(row -> !row.daKham())
                .count();
        long examined = rows.stream()
                .filter(AppointmentRow::daKham)
                .count();

        lblReceived.setText(String.valueOf(rows.size()));
        lblWaiting.setText(String.valueOf(waiting));
        lblExamined.setText(String.valueOf(examined));

        if (lblRevenueSummary != null) {
            double revenue = PatientReportDAO.getRevenueOnDate(workingDate);
            lblRevenueSummary.setText("Doanh thu ngày: " + currencyFormat.format(Math.round(revenue)) + " VNĐ");
        }
    }

    public void setOpenAppointmentList(Runnable action) {
        this.openAppointmentList = action;
    }

    public LocalDate getWorkingDate() {
        return dpWorkingDate.getValue();
    }

    @FXML
    private void handleOpenAppointmentList() {
        if (openAppointmentList != null) {
            openAppointmentList.run();
        }
    }

    public void cleanup() {
        // Không có tác vụ nền cần hủy
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }
}