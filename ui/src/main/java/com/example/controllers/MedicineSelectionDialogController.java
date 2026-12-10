package com.example.controllers;

import com.example.DAO.MedicineDAO;
import com.example.model.MedicineModel;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

public class MedicineSelectionDialogController {

    @FXML private TextField tfSearch;
    @FXML private TableView<MedicineModel> tableMedicine;
    @FXML private TableColumn<MedicineModel, String> colTenThuoc;
    @FXML private TableColumn<MedicineModel, Integer> colSoLuong;
    @FXML private TableColumn<MedicineModel, Double> colGiaTien;
    @FXML private TableColumn<MedicineModel, String> colDonVi;

    @FXML private TextField tfSelectedTenThuoc, tfSelectedDonVi, tfSelectedSoLuongKho, tfSelectedGiaTien;
    @FXML private Spinner<Integer> spSelectedSoLuong;
    @FXML private ComboBox<String> cbSelectedHuongDan;
    @FXML private Label lblValidation;

    private ObservableList<MedicineModel> allMedicines = FXCollections.observableArrayList();
    private MedicineModel selectedMedicine;
    private Consumer<MedicineModel> onMedicineSelected;
    /**
     * Phan duoc ke them ngoai ton kho hien tai cho tung thuoc (do phieu kham truyen vao):
     * = so da luu trong don cu (se duoc hoan lai khi luu) - so dang co tren don.
     */
    private ToIntFunction<String> extraAvailable = maThuoc -> 0;

    @FXML
    public void initialize() {
        setupTableColumns();
        loadAllMedicines();
        spSelectedSoLuong.setValueFactory(
                new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 1, 1)
        );
        spSelectedSoLuong.setEditable(true);
        setupTableSelection();
        if (!allMedicines.isEmpty()) {
            tableMedicine.getSelectionModel().selectFirst();
        }
        setupSearchListener();
    }

    private void setupTableColumns() {
        colTenThuoc.setCellValueFactory(new PropertyValueFactory<>("tenThuoc"));
        colSoLuong.setCellValueFactory(new PropertyValueFactory<>("soLuong"));
        colGiaTien.setCellValueFactory(new PropertyValueFactory<>("giaTien"));
        colDonVi.setCellValueFactory(new PropertyValueFactory<>("donVi"));

        // Format giá tiền
        colGiaTien.setCellFactory(column -> new TableCell<MedicineModel, Double>() {
            @Override
            protected void updateItem(Double item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(String.format("%,.0f", item));
                }
            }
        });
    }

    private void loadAllMedicines() {
        List<MedicineModel> medicines = null;
        try {
            medicines = MedicineDAO.getAllMedicines();
        } catch (Exception e) {
            System.err.println("DB error loading medicines: " + e.getMessage());
        }
        if (medicines == null) {
            medicines = List.of();
        }
        // Khong ke thuoc da ngung su dung hoac het han
        allMedicines.setAll(medicines.stream()
                .filter(medicine -> !"Ngưng sử dụng".equalsIgnoreCase(medicine.getTrangThai()))
                .filter(medicine -> !medicine.isExpired())
                .toList());
        tableMedicine.setItems(allMedicines);
    }

    private void setupTableSelection() {
        tableMedicine.getSelectionModel().selectedItemProperty().addListener((obs, oldSelection, newSelection) -> {
            selectedMedicine = newSelection;
            if (selectedMedicine != null) {
                updateSelectedMedicineInfo();
            } else {
                clearSelectedMedicineInfo();
            }
        });
    }

    private void setupSearchListener() {
        tfSearch.textProperty().addListener((obs, oldText, newText) -> {
            filterMedicines(newText);
        });
    }

    private void filterMedicines(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            tableMedicine.setItems(allMedicines);
        } else {
            String lowerKeyword = keyword.trim().toLowerCase();
            ObservableList<MedicineModel> filtered = allMedicines.filtered(medicine ->
                (medicine.getTenThuoc() != null && medicine.getTenThuoc().toLowerCase().contains(lowerKeyword)) ||
                (medicine.getMaThuoc() != null && medicine.getMaThuoc().toLowerCase().contains(lowerKeyword))
            );
            tableMedicine.setItems(filtered);
        }
        tableMedicine.getSelectionModel().selectFirst();
    }

    private void updateSelectedMedicineInfo() {
        tfSelectedTenThuoc.setText(selectedMedicine.getTenThuoc());
        tfSelectedDonVi.setText(selectedMedicine.getDonVi());
        tfSelectedSoLuongKho.setText(String.valueOf(selectedMedicine.getSoLuong()));
        tfSelectedGiaTien.setText(String.format("%,.0f", selectedMedicine.getGiaTien()));
        int max = maxQuantity(selectedMedicine);
        spSelectedSoLuong.setValueFactory(
                new SpinnerValueFactory.IntegerSpinnerValueFactory(
                        1, Math.max(1, max), 1
                )
        );

        cbSelectedHuongDan.getItems().setAll(
                "Uống sau ăn",
                "Uống trước ăn",
                "Uống 1-2 viên khi đau, tối đa 6 viên/ngày"
        );
        String guide = selectedMedicine.getHuongDanSuDung();
        if (guide != null && !guide.isBlank()
                && !cbSelectedHuongDan.getItems().contains(guide)) {
            cbSelectedHuongDan.getItems().add(0, guide);
        }
        cbSelectedHuongDan.setValue(guide);
        lblValidation.setText(max > 0
                ? "Có thể kê tối đa " + max + " " + nullToEmpty(selectedMedicine.getDonVi())
                : "Thuốc đã hết, không thể kê thêm");
    }

    private void clearSelectedMedicineInfo() {
        tfSelectedTenThuoc.clear();
        tfSelectedDonVi.clear();
        tfSelectedSoLuongKho.clear();
        tfSelectedGiaTien.clear();
        cbSelectedHuongDan.getItems().clear();
        cbSelectedHuongDan.setValue(null);
    }

    @FXML
    private void handleSearch() {
        filterMedicines(tfSearch.getText());
    }

    @FXML
    private void handleAddToBill() {
        if (selectedMedicine == null) {
            showAlert("Lỗi", "Vui lòng chọn một loại thuốc!", Alert.AlertType.ERROR);
            return;
        }

        try {
            int soLuongCan = Integer.parseInt(spSelectedSoLuong.getEditor().getText().trim());
            if (soLuongCan <= 0) {
                showAlert("Lỗi", "Số lượng phải lớn hơn 0!", Alert.AlertType.ERROR);
                return;
            }

            int max = maxQuantity(selectedMedicine);
            if (soLuongCan > max) {
                showAlert("Lỗi", "Số lượng trong kho không đủ! Chỉ có thể kê thêm "
                        + Math.max(0, max) + " " + nullToEmpty(selectedMedicine.getDonVi()), Alert.AlertType.ERROR);
                return;
            }

            // Tạo thuốc mới với số lượng đã chọn.
            // KHÔNG trừ tồn kho ở đây: tồn kho chỉ bị trừ khi bấm "Lưu phiếu" (ExamService.saveExam).
            MedicineModel medicineForBill = new MedicineModel(
                selectedMedicine.getMaThuoc(),
                selectedMedicine.getTenThuoc(),
                selectedMedicine.getCongDung(),
                soLuongCan,
                selectedMedicine.getGiaTien(),
                selectedMedicine.getDonVi(),
                cbSelectedHuongDan.getEditor().getText().trim()
            );

            if (onMedicineSelected != null) {
                onMedicineSelected.accept(medicineForBill);
            }

            Stage stage = (Stage) tfSearch.getScene().getWindow();
            if (stage != null) {
                stage.close();
            }

        } catch (NumberFormatException e) {
            showAlert("Lỗi", "Vui lòng nhập số lượng hợp lệ!", Alert.AlertType.ERROR);
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi", "Có lỗi xảy ra: " + e.getMessage(), Alert.AlertType.ERROR);
        }
    }

    @FXML
    private void handleCancel() {
        Stage stage = (Stage) tfSearch.getScene().getWindow();
        stage.close();
    }

    public void setOnMedicineSelected(Consumer<MedicineModel> callback) {
        this.onMedicineSelected = callback;
    }

    public void setExtraAvailable(ToIntFunction<String> extraAvailable) {
        this.extraAvailable = extraAvailable == null ? maThuoc -> 0 : extraAvailable;
        if (selectedMedicine != null) {
            updateSelectedMedicineInfo();
        }
    }

    /** So luong toi da con ke duoc cho thuoc nay tren phieu dang mo. */
    private int maxQuantity(MedicineModel medicine) {
        return medicine.getSoLuong() + extraAvailable.applyAsInt(medicine.getMaThuoc());
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private void showAlert(String title, String content, Alert.AlertType type) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
} 