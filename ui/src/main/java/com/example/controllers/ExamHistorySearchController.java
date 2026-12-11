package com.example.controllers;

import com.example.model.AppointmentRow;
import com.example.service.AppointmentService;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.time.LocalDate;
import java.util.List;

public class ExamHistorySearchController {

    public record ExamSearchItem(
            String stt,
            String maBN,
            String hoTen,
            String gioiTinh,
            String namSinh,
            String diaChi,
            String trangThai
    ) {}

    @FXML private DatePicker dpNgayKham;
    @FXML private TextField tfHoTen;
    @FXML private ComboBox<String> cbLoaiBenh;
    @FXML private TextField tfTrieuChung;
    @FXML private Button btnSearch;
    @FXML private Button btnReset;

    @FXML private TableView<ExamSearchItem> tvResults;
    @FXML private TableColumn<ExamSearchItem, String> colSTT;
    @FXML private TableColumn<ExamSearchItem, String> colMaBN;
    @FXML private TableColumn<ExamSearchItem, String> colHoTen;
    @FXML private TableColumn<ExamSearchItem, String> colGioiTinh;
    @FXML private TableColumn<ExamSearchItem, String> colNamSinh;
    @FXML private TableColumn<ExamSearchItem, String> colDiaChi;
    @FXML private TableColumn<ExamSearchItem, String> colTrangThai;

    @FXML private Label lblSoKetQua;
    @FXML private Button btnBack;

    private final ObservableList<ExamSearchItem> masterData = FXCollections.observableArrayList();
    private FilteredList<ExamSearchItem> filteredData;

    @FXML
    private void initialize() {
        dpNgayKham.setValue(LocalDate.now());
        dpNgayKham.valueProperty().addListener((obs, oldVal, newVal) -> {
            loadDataForDate(newVal != null ? newVal : LocalDate.now());
            handleSearch();
        });

        cbLoaiBenh.getItems().setAll("Tất cả", "Đang chờ", "Đã khám");
        cbLoaiBenh.setValue("Tất cả");

        colSTT.setCellValueFactory(d -> new ReadOnlyStringWrapper(d.getValue().stt()));
        colMaBN.setCellValueFactory(d -> new ReadOnlyStringWrapper(d.getValue().maBN()));
        colHoTen.setCellValueFactory(d -> new ReadOnlyStringWrapper(d.getValue().hoTen()));
        colGioiTinh.setCellValueFactory(d -> new ReadOnlyStringWrapper(d.getValue().gioiTinh()));
        colNamSinh.setCellValueFactory(d -> new ReadOnlyStringWrapper(d.getValue().namSinh()));
        colDiaChi.setCellValueFactory(d -> new ReadOnlyStringWrapper(d.getValue().diaChi()));
        colTrangThai.setCellValueFactory(d -> new ReadOnlyStringWrapper(d.getValue().trangThai()));

        colTrangThai.setCellFactory(column -> new TableCell<>() {
            private final Circle dot = new Circle(4);
            private final Label label = new Label();
            private final HBox box = new HBox(6, dot, label);

            {
                box.setAlignment(Pos.CENTER_LEFT);
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }

                label.setText(item);
                label.setStyle("-fx-font-weight: bold; -fx-font-size: 12px;");

                if ("Đã khám".equalsIgnoreCase(item.trim())) {
                    dot.setFill(Color.web("#38A169"));
                    label.setTextFill(Color.web("#22543D"));
                    box.setStyle("-fx-background-color: #C6F6D5; -fx-background-radius: 12; -fx-padding: 3 10;");
                } else {
                    dot.setFill(Color.web("#DD6B20"));
                    label.setTextFill(Color.web("#7B341E"));
                    box.setStyle("-fx-background-color: #FEEBC8; -fx-background-radius: 12; -fx-padding: 3 10;");
                }

                setGraphic(box);
                setText(null);
            }
        });

        filteredData = new FilteredList<>(masterData, p -> true);
        tvResults.setItems(filteredData);
        loadDataForDate(dpNgayKham.getValue());
        updateCountLabel();
    }

    private void loadDataForDate(LocalDate date) {
        masterData.clear();
        List<AppointmentRow> rows = AppointmentService.getDailyList(date);
        int idx = 1;
        for (AppointmentRow r : rows) {
            masterData.add(new ExamSearchItem(
                    String.valueOf(idx++),
                    r.maBenhNhan() == null ? "" : r.maBenhNhan(),
                    r.hoTen() == null ? "" : r.hoTen(),
                    r.gioiTinh() == null ? "" : r.gioiTinh(),
                    r.namSinh() == null ? "" : r.namSinh(),
                    r.diaChi() == null ? "" : r.diaChi(),
                    r.status()
            ));
        }
    }

    @FXML
    public void handleSearch() {
        String keyword = tfHoTen.getText() == null ? "" : tfHoTen.getText().trim().toLowerCase();
        String selectedStatus = cbLoaiBenh.getValue();
        String extra = tfTrieuChung == null || tfTrieuChung.getText() == null
                ? "" : tfTrieuChung.getText().trim().toLowerCase();

        filteredData.setPredicate(item -> {
            boolean matchName = keyword.isEmpty()
                    || item.hoTen().toLowerCase().contains(keyword)
                    || item.maBN().toLowerCase().contains(keyword);

            boolean matchStatus = selectedStatus == null
                    || "Tất cả".equalsIgnoreCase(selectedStatus)
                    || item.trangThai().equalsIgnoreCase(selectedStatus);

            boolean matchExtra = extra.isEmpty()
                    || item.diaChi().toLowerCase().contains(extra)
                    || item.trangThai().toLowerCase().contains(extra);

            return matchName && matchStatus && matchExtra;
        });

        updateCountLabel();
    }

    @FXML
    public void handleReset() {
        dpNgayKham.setValue(LocalDate.now());
        tfHoTen.clear();
        cbLoaiBenh.setValue("Tất cả");
        if (tfTrieuChung != null) {
            tfTrieuChung.clear();
        }
        loadDataForDate(dpNgayKham.getValue());
        filteredData.setPredicate(p -> true);
        updateCountLabel();
    }

    @FXML
    public void handleBack() {
        handleReset();
    }

    private void updateCountLabel() {
        int count = filteredData != null ? filteredData.size() : masterData.size();
        lblSoKetQua.setText("Số kết quả: " + count);
    }
}
