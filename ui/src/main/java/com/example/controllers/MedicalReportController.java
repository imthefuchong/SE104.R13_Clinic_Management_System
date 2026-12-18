package com.example.controllers;

import com.example.DAO.BillDAO;
import com.example.DAO.DonThuocDAO;
import com.example.DAO.MedicalReportDAO;
import com.example.model.*;
import com.example.service.ExamService;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.layout.GridPane;
import javafx.stage.Modality;
import javafx.stage.Stage;
import java.io.File;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.awt.Desktop;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.printing.PDFPageable;
import java.awt.print.PrinterJob;

/**
 * UC10 - Lap phieu kham, UC11 - Lap don thuoc, UC09 - Thanh toan hoa don.
 *
 * Don thuoc chi nam trong bo nho (danhSachThuoc) cho toi khi bam "Luu phieu";
 * ExamService.saveExam ghi phieu + don thuoc + hoa don va tru ton kho trong mot transaction.
 * Dong cua so khi chua luu thi khong co gi bi ghi, ton kho khong doi.
 *
 * Quyen: Bac si, Admin lap/sua phieu; Y ta, Quan ly chi xem. Y ta, Admin bam "Thanh toan".
 * Hoa don da thanh toan thi phieu chi con xem.
 */
public class MedicalReportController implements MedicineDataChangeListener {

    @FXML private TextField tfMaPhieuKham, tfMaBenhNhan, tfHoTen, tfNgaySinh, tfGioiTinh,
            tfSoDienThoai, tfTenBacSi, tfLyDoKham, tfNgayLap;
    @FXML private TextArea txtChanDoan;
    @FXML private ComboBox<String> cbLoaiBenhDuDoan;
    @FXML private ComboBox<String> cbChanDoan;
    @FXML private TextField tfNgayHoaDon, tfTienThuoc, tfTienKham, tfTongTien;
    @FXML private Label lblTrangThaiHoaDon;
    @FXML private TableView<MedicineModel> tableThuocHoaDon;
    @FXML private TableColumn<MedicineModel, String> colSTT;
    @FXML private TableColumn<MedicineModel, String> colTenThuoc;
    @FXML private TableColumn<MedicineModel, String> colLieuDung;
    @FXML private TableColumn<MedicineModel, Integer> colSoLuong;
    @FXML private TableColumn<MedicineModel, String> colGhiChu;
    @FXML private Button btnThemThuoc, btnLuuPhieu, btnInPhieu, btnXuatPdf, btnThanhToan;
    @FXML private Button btnSuaThuoc, btnXoaThuoc;

    private final ObservableList<MedicineModel> danhSachThuoc = FXCollections.observableArrayList();
    private final DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Phieu dang mo; maPhieuKham == null nghia la phieu moi chua luu. */
    private MedicalReportModel report;
    /** Hoa don cua phieu (null neu phieu chua luu). */
    private BillModel bill;
    /** So luong tung thuoc da duoc luu trong don (da tru kho), dung de tinh so con duoc ke khi sua. */
    private final Map<String, Integer> savedQuantities = new HashMap<>();
    private double tienKham;
    private boolean editable;
    private Runnable onSaved;

    @FXML
    private void initialize() {
        setupMedicineTable();

        cbLoaiBenhDuDoan.getItems().addAll("Cảm cúm", "Viêm xoang", "Đau dạ dày", "Tăng huyết áp", "Viêm họng");
        cbChanDoan.getItems().addAll("Viêm đường hô hấp trên", "Cảm sốt siêu vi", "Rối loạn tiêu hóa", "Đau đầu căng thẳng");

        setupButtons();
        // Chua co du lieu thi khoa het, cho toi khi initNewReport / loadMedicalReportByMaKhamBenh
        applyPermission();
    }

    public void setOnSaved(Runnable onSaved) {
        this.onSaved = onSaved;
    }

    // ===================== Nap du lieu =====================

    /**
     * UC10 - Lap phieu kham tu mot dong trong danh sach kham.
     * Neu luot kham da co phieu thi mo phieu do.
     */
    public void initNewReport(String maKhamBenh) {
        if (com.example.DAO.HenKhamBenhDAO.hasMedicalReport(maKhamBenh)) {
            loadMedicalReportByMaKhamBenh(maKhamBenh);
            return;
        }
        MedicalReportModel draft = MedicalReportDAO.getDraftForAppointment(maKhamBenh);
        if (draft == null) {
            showAlert("Lỗi", "Không tìm thấy lượt khám " + maKhamBenh + ".", Alert.AlertType.ERROR);
            return;
        }
        UserContext user = UserContext.getInstance();
        if (user.getRole() == Role.DOCTOR && user.getUserId() != null) {
            // Bac si dang dang nhap la nguoi kham
            if (!user.getUserId().equals(draft.getMaBacSi())) {
                draft.setMaBacSi(user.getUserId());
                StaffModel doctor = com.example.DAO.StaffDAO.getByID(user.getUserId());
                draft.setTenBacSi(doctor != null ? doctor.getFullName() : user.getUsername());
            }
        }
        draft.setNgayLap(LocalDateTime.now());
        draft.setTienKham(ExamService.getTienKham());
        report = draft;
        bill = null;
        savedQuantities.clear();
        danhSachThuoc.clear();
        showReport();
    }

    // Load phiếu khám bệnh từ database dựa vào mã khám bệnh (lượt khám đã có phiếu)
    public void loadMedicalReportByMaKhamBenh(String maKhamBenh) {
        try {
            MedicalReportModel loaded = MedicalReportDAO.getCompleteMedicalReportByMaKhamBenh(maKhamBenh);
            if (loaded == null) {
                showAlert("Lỗi", "Không tìm thấy phiếu khám bệnh với mã: " + maKhamBenh, Alert.AlertType.ERROR);
                return;
            }
            setData(loaded, BillDAO.getBillByPhieuKham(loaded.getMaPhieuKham()));
        } catch (Exception ex) {
            ex.printStackTrace();
            showAlert("Lỗi", "Không thể load phiếu khám bệnh: " + ex.getMessage(), Alert.AlertType.ERROR);
        }
    }

    public void setData(MedicalReportModel report, BillModel bill) {
        this.report = report;
        this.bill = bill;
        List<MedicineModel> items = report.getMaPhieuKham() == null
                ? List.of()
                : DonThuocDAO.getItemsByPhieuKham(report.getMaPhieuKham());
        danhSachThuoc.setAll(items);
        savedQuantities.clear();
        for (MedicineModel item : items) {
            savedQuantities.merge(item.getMaThuoc(), item.getSoLuong(), Integer::sum);
        }
        showReport();
    }

    /** Giu lai cho ExamHistoryController (K7 se thay bang du lieu that). Chi hien thi, khong luu duoc. */
    public void loadDemoReport() {
        report = null;
        bill = null;
        tfMaPhieuKham.setText("PK-DEMO");
        tfNgayLap.setText(LocalDate.now().format(fmt));
        tfMaBenhNhan.setText("BN-DEMO");
        tfHoTen.setText("Bệnh nhân mẫu 01");
        tfNgaySinh.setText("01/01/2000");
        tfGioiTinh.setText("Nam");
        tfSoDienThoai.setText("0900000001");
        tfTenBacSi.setText("Bác sĩ mẫu");
        tfLyDoKham.setText("Triệu chứng minh họa");
        cbLoaiBenhDuDoan.setValue("Loại bệnh 1");
        cbChanDoan.setValue("Chẩn đoán minh họa");
        tienKham = ExamService.DEFAULT_TIEN_KHAM;
        danhSachThuoc.clear();
        updateTongTien();
        applyPermission();
    }

    private void showReport() {
        tfMaPhieuKham.setText(report.getMaPhieuKham() == null ? "" : report.getMaPhieuKham());
        tfNgayLap.setText(report.getNgayLap() == null ? "" : report.getNgayLap().toLocalDate().format(fmt));
        tfMaBenhNhan.setText(report.getMaBenhNhan());
        tfHoTen.setText(report.getHoTen());
        tfNgaySinh.setText(report.getNgaySinh() == null ? "" : report.getNgaySinh().format(fmt));
        tfGioiTinh.setText(report.getGioiTinh());
        tfSoDienThoai.setText(report.getSoDienThoai());
        tfTenBacSi.setText(report.getTenBacSi());
        tfLyDoKham.setText(report.getLyDoKham());
        setComboText(cbLoaiBenhDuDoan, report.getKetQuaKham());
        setComboText(cbChanDoan, report.getChanDoan());
        txtChanDoan.setText(report.getChanDoan());

        tienKham = report.getTienKham() != null ? report.getTienKham() : ExamService.getTienKham();
        if (bill != null && bill.getNgayLapDon() != null) {
            tfNgayHoaDon.setText(bill.getNgayLapDon().format(fmt));
        } else {
            tfNgayHoaDon.clear();
        }
        updateTongTien();
        applyPermission();
    }

    // ===================== Bang don thuoc =====================

    private void setupMedicineTable() {
        tableThuocHoaDon.setItems(danhSachThuoc);
        colSTT.setCellValueFactory(row -> new ReadOnlyStringWrapper(""));
        colSTT.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : Integer.toString(getIndex() + 1));
            }
        });
        colTenThuoc.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("tenThuoc"));
        colLieuDung.setCellValueFactory(row -> new ReadOnlyStringWrapper(row.getValue().getHuongDanSuDung()));
        colSoLuong.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("soLuong"));
        colGhiChu.setCellValueFactory(row -> new ReadOnlyStringWrapper(
                String.format("%,.0f đ x %d", row.getValue().getGiaTien(), row.getValue().getSoLuong())));

        // Xoa thuoc khoi don: chuot phai hoac phim Delete
        tableThuocHoaDon.setRowFactory(table -> {
            TableRow<MedicineModel> row = new TableRow<>();
            MenuItem remove = new MenuItem("Xóa khỏi đơn thuốc");
            remove.setOnAction(e -> removeMedicine(row.getItem()));
            ContextMenu menu = new ContextMenu(remove);
            row.contextMenuProperty().bind(javafx.beans.binding.Bindings
                    .when(row.emptyProperty()).then((ContextMenu) null).otherwise(menu));
            return row;
        });
        tableThuocHoaDon.getSelectionModel().selectedItemProperty()
                .addListener((obs, oldItem, newItem) -> updateMedicineButtons());
        tableThuocHoaDon.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2
                    && tableThuocHoaDon.getSelectionModel().getSelectedItem() != null) {
                handleEditMedicine();
            }
        });
        tableThuocHoaDon.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.DELETE || event.getCode() == KeyCode.BACK_SPACE) {
                removeMedicine(tableThuocHoaDon.getSelectionModel().getSelectedItem());
            }
        });
    }

    /** Nut Sua/Xem/Xoa chi dung duoc khi da chon mot dong thuoc trong don. */
    private void updateMedicineButtons() {
        boolean hasSelection = tableThuocHoaDon.getSelectionModel().getSelectedItem() != null;
        btnSuaThuoc.setDisable(!hasSelection);
        btnXoaThuoc.setDisable(!hasSelection);
    }

    /** Xoa thuoc da chon khoi don (sau khi xac nhan). */
    @FXML
    private void handleDeleteMedicine() {
        MedicineModel selected = tableThuocHoaDon.getSelectionModel().getSelectedItem();
        if (selected == null || !editable) {
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Xóa thuốc \"" + selected.getTenThuoc() + "\" khỏi đơn thuốc?");
        confirm.setHeaderText(null);
        confirm.setTitle("Xác nhận xóa");
        confirm.showAndWait().ifPresent(result -> {
            if (result == ButtonType.OK) {
                removeMedicine(selected);
            }
        });
    }

    /**
     * Xem chi tiet mot thuoc trong don; neu phieu con duoc phep sua thi cho doi so luong va huong dan dung.
     * So luong toi da = ton kho + phan da luu trong don cu - phan cac dong khac dang ke.
     */
    @FXML
    private void handleEditMedicine() {
        MedicineModel selected = tableThuocHoaDon.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert("Thông báo", "Vui lòng chọn một thuốc trong đơn.", Alert.AlertType.INFORMATION);
            return;
        }
        int index = danhSachThuoc.indexOf(selected);
        int max = Math.max(selected.getSoLuong(), availableToAdd(selected.getMaThuoc()) + selected.getSoLuong());

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(editable ? "Sửa thuốc trong đơn" : "Chi tiết thuốc trong đơn");
        if (tableThuocHoaDon.getScene() != null) {
            dialog.initOwner(tableThuocHoaDon.getScene().getWindow());
        }

        String unit = selected.getDonVi() == null ? "" : selected.getDonVi();
        Spinner<Integer> spQuantity = new Spinner<>(1, Math.max(1, max), selected.getSoLuong());
        spQuantity.setEditable(true);
        spQuantity.setDisable(!editable);
        ComboBox<String> cbGuide = new ComboBox<>();
        cbGuide.setEditable(true);
        cbGuide.setMaxWidth(Double.MAX_VALUE);
        cbGuide.getItems().addAll("Uống sau ăn", "Uống trước ăn", "Uống 1-2 viên khi đau, tối đa 6 viên/ngày");
        String guide = selected.getHuongDanSuDung() == null ? "" : selected.getHuongDanSuDung();
        if (!guide.isBlank() && !cbGuide.getItems().contains(guide)) {
            cbGuide.getItems().add(0, guide);
        }
        cbGuide.setValue(guide);
        cbGuide.setDisable(!editable);
        Label lblTotal = new Label();
        Label lblError = new Label();
        lblError.setStyle("-fx-text-fill: #DC2626;");
        Runnable refreshTotal = () -> {
            try {
                int qty = Integer.parseInt(spQuantity.getEditor().getText().trim());
                lblTotal.setText(String.format("%,.0f đ", qty * selected.getGiaTien()));
            } catch (NumberFormatException ex) {
                lblTotal.setText("-");
            }
        };
        spQuantity.getEditor().textProperty().addListener((obs, oldText, newText) -> refreshTotal.run());
        refreshTotal.run();

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));
        int row = 0;
        grid.addRow(row++, new Label("Tên thuốc:"), new Label(selected.getTenThuoc()));
        grid.addRow(row++, new Label("Đơn vị:"), new Label(unit));
        grid.addRow(row++, new Label("Đơn giá:"), new Label(String.format("%,.0f đ", selected.getGiaTien())));
        grid.addRow(row++, new Label("Có thể kê tối đa:"), new Label(max + " " + unit));
        grid.addRow(row++, new Label("Số lượng:"), spQuantity);
        grid.addRow(row++, new Label("Thành tiền:"), lblTotal);
        grid.addRow(row++, new Label("Hướng dẫn sử dụng:"), cbGuide);
        grid.add(lblError, 0, row, 2, 1);
        dialog.getDialogPane().setContent(grid);

        if (editable) {
            dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
            ((Button) dialog.getDialogPane().lookupButton(ButtonType.OK)).setText("Lưu thay đổi");
            ((Button) dialog.getDialogPane().lookupButton(ButtonType.CANCEL)).setText("Hủy");
            dialog.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(ActionEvent.ACTION, event -> {
                int qty;
                try {
                    qty = Integer.parseInt(spQuantity.getEditor().getText().trim());
                } catch (NumberFormatException ex) {
                    lblError.setText("Số lượng phải là số nguyên.");
                    event.consume();
                    return;
                }
                if (qty <= 0) {
                    lblError.setText("Số lượng phải lớn hơn 0.");
                    event.consume();
                } else if (qty > max) {
                    lblError.setText("Vượt quá số lượng có thể kê (tối đa " + max + " " + unit + ").");
                    event.consume();
                }
            });
        } else {
            dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        }

        dialog.showAndWait().ifPresent(result -> {
            if (result != ButtonType.OK || !editable || index < 0) {
                return;
            }
            int qty = Integer.parseInt(spQuantity.getEditor().getText().trim());
            String newGuide = cbGuide.getEditor().getText() == null ? "" : cbGuide.getEditor().getText().trim();
            danhSachThuoc.set(index, new MedicineModel(selected.getMaThuoc(), selected.getTenThuoc(),
                    selected.getCongDung(), qty, selected.getGiaTien(), selected.getDonVi(), newGuide));
            tableThuocHoaDon.getSelectionModel().select(index);
            updateTongTien();
        });
    }

    private void removeMedicine(MedicineModel item) {
        if (item == null || !editable) {
            return;
        }
        danhSachThuoc.remove(item);
        updateTongTien();
    }

    /** Them thuoc vao don (chua ghi database). Cung mot thuoc thi cong don so luong. */
    private void addMedicine(MedicineModel medicine) {
        if (!editable || medicine == null) {
            return;
        }
        int available = availableToAdd(medicine.getMaThuoc());
        if (medicine.getSoLuong() <= 0) {
            showAlert("Lỗi", "Số lượng thuốc phải lớn hơn 0.", Alert.AlertType.ERROR);
            return;
        }
        if (available < medicine.getSoLuong()) {
            showAlert("Không đủ thuốc", "Thuốc " + medicine.getTenThuoc() + " chỉ còn có thể kê thêm "
                    + Math.max(0, available) + " " + (medicine.getDonVi() == null ? "" : medicine.getDonVi()) + ".",
                    Alert.AlertType.ERROR);
            return;
        }
        for (int i = 0; i < danhSachThuoc.size(); i++) {
            MedicineModel current = danhSachThuoc.get(i);
            if (current.getMaThuoc().equals(medicine.getMaThuoc())) {
                // Giu don gia da ke truoc do, cong them so luong
                MedicineModel merged = ExamService.mergeItems(List.of(current, medicine)).get(0);
                merged.setGiaTien(current.getGiaTien());
                danhSachThuoc.set(i, merged);
                updateTongTien();
                return;
            }
        }
        danhSachThuoc.add(medicine);
        updateTongTien();
    }

    /**
     * So luong thuoc con duoc ke them = ton kho hien tai + so da luu trong don cu (se duoc hoan lai khi luu)
     * - so dang co trong don tren man hinh. ExamService van kiem tra lai trong transaction khi luu.
     */
    private int availableToAdd(String maThuoc) {
        MedicineModel inStock = com.example.DAO.MedicineDAO.getMedicineById(maThuoc);
        int stock = inStock == null ? 0 : inStock.getSoLuong();
        return stock + extraAvailable(maThuoc);
    }

    /** Phan ngoai ton kho hien tai: so da luu trong don (se hoan lai) tru so dang ke tren man hinh. */
    private int extraAvailable(String maThuoc) {
        int inDraft = danhSachThuoc.stream()
                .filter(t -> t.getMaThuoc().equals(maThuoc))
                .mapToInt(MedicineModel::getSoLuong)
                .sum();
        return savedQuantities.getOrDefault(maThuoc, 0) - inDraft;
    }

    private void updateTongTien() {
        double tienThuoc = ExamService.tienThuoc(danhSachThuoc);
        tfTienKham.setText(String.format("%,.0f", tienKham));
        tfTienThuoc.setText(String.format("%,.0f", tienThuoc));
        tfTongTien.setText(String.format("%,.0f", tienKham + tienThuoc));
    }

    // ===================== Quyen =====================

    private void applyPermission() {
        Role role = UserContext.getInstance().getRole();
        boolean paid = bill != null && BillDAO.isPaid(bill.getTrangThai());
        editable = report != null && ExamService.canEditReport(role) && !paid;

        setShown(btnLuuPhieu, editable);
        setShown(btnThemThuoc, editable);
        setShown(btnXoaThuoc, editable);
        btnSuaThuoc.setText(editable ? "✏ Sửa thuốc" : "🔍 Xem chi tiết");
        updateMedicineButtons();
        tfLyDoKham.setEditable(editable);
        cbLoaiBenhDuDoan.setDisable(!editable);
        cbChanDoan.setDisable(!editable);
        txtChanDoan.setEditable(false);
        tfTienKham.setEditable(false);

        boolean canPay = bill != null && !paid && ExamService.canCollectPayment(role);
        setShown(btnThanhToan, canPay);
        btnInPhieu.setDisable(report == null || report.getMaPhieuKham() == null);

        if (report == null) {
            lblTrangThaiHoaDon.setText("");
        } else if (bill == null) {
            lblTrangThaiHoaDon.setText("Chưa lập (hóa đơn được tạo khi lưu phiếu)");
            lblTrangThaiHoaDon.setStyle("-fx-text-fill: #64748B;");
        } else if (paid) {
            lblTrangThaiHoaDon.setText(bill.getMaHoaDon() + " · " + BillDAO.STATUS_PAID);
            lblTrangThaiHoaDon.setStyle("-fx-text-fill: #16A34A; -fx-font-weight: bold;");
        } else {
            lblTrangThaiHoaDon.setText(bill.getMaHoaDon() + " · " + BillDAO.STATUS_UNPAID);
            lblTrangThaiHoaDon.setStyle("-fx-text-fill: #B45309; -fx-font-weight: bold;");
        }
    }

    private static void setShown(Control control, boolean shown) {
        control.setVisible(shown);
        control.setManaged(shown);
    }

    // ===================== Luu / Thanh toan / In =====================

    private void setupButtons() {
        btnLuuPhieu.setOnAction(event -> handleSave());
        btnThanhToan.setOnAction(event -> handlePay());

        btnInPhieu.setOnAction(eventIn -> {
            try {
                String fileName = "PhieuKham_" + tfMaPhieuKham.getText() + ".pdf";
                File pdfFile = new File(System.getProperty("user.home"), fileName);
                if (pdfFile.exists()) {
                    try {
                        PDDocument document = PDDocument.load(pdfFile);
                        PrinterJob job = PrinterJob.getPrinterJob();
                        job.setPageable(new PDFPageable(document));
                        if (job.printDialog()) {
                            job.print();
                        }

                        document.close();
                    } catch (Exception ex) {
                        // Nếu in lỗi, fallback mở file PDF bằng Edge hoặc mặc định
                        try {
                            String edgePath = "C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe";
                            if (!new File(edgePath).exists()) {
                                edgePath = "C:/Program Files/Microsoft/Edge/Application/msedge.exe";
                            }
                            if (new File(edgePath).exists()) {
                                new ProcessBuilder(edgePath, pdfFile.getAbsolutePath()).start();
                            } else {
                                Desktop.getDesktop().open(pdfFile);
                            }
                        } catch (Exception e2) {
                            showAlert("Lỗi in phiếu", "Không thể in hoặc mở file PDF: " + e2.getMessage(), Alert.AlertType.ERROR);
                        }
                    }
                } else {
                    showAlert("Lỗi in phiếu", "Chưa có file PDF phiếu khám. Hãy xuất PDF trước!", Alert.AlertType.ERROR);
                }
            } catch (Exception ex) {
                ex.printStackTrace();
                showAlert("Lỗi in phiếu", "Không thể in file PDF: " + ex.getMessage(), Alert.AlertType.ERROR);
            }
        });

        btnXuatPdf.setOnAction(eventXuat -> {
            try {
                String fileName = "PhieuKham_" + tfMaPhieuKham.getText() + ".pdf";
                File pdfFile = new File(System.getProperty("user.home"), fileName);

                // 1. Tạo HTML động
                StringBuilder html = new StringBuilder();
                html.append("<html><head>");
                html.append("<style>");
                html.append("body { font-family: 'Times New Roman', serif; }\n");
                html.append("h1 { text-align: center; font-size: 22px; }\n");
                html.append("table { width: 100%; border-collapse: collapse; margin-top: 10px; }\n");
                html.append("th, td { border: 1px solid #333; padding: 6px; text-align: center; }\n");
                html.append("th { background: #eee; }\n");
                html.append(".right { text-align: right; }\n");
                html.append("</style>");
                html.append("</head><body>");
                html.append("<h1>PHIẾU KHÁM BỆNH</h1>");
                html.append("<p><b>Mã phiếu khám:</b> ").append(tfMaPhieuKham.getText()).append("</p>");
                html.append("<p><b>Mã bệnh nhân:</b> ").append(tfMaBenhNhan.getText()).append("</p>");
                html.append("<p><b>Họ tên:</b> ").append(tfHoTen.getText()).append("</p>");
                html.append("<p><b>Ngày sinh:</b> ").append(tfNgaySinh.getText()).append("</p>");
                html.append("<p><b>Giới tính:</b> ").append(tfGioiTinh.getText()).append("</p>");
                html.append("<p><b>Số điện thoại:</b> ").append(tfSoDienThoai.getText()).append("</p>");
                html.append("<p><b>Bác sĩ:</b> ").append(tfTenBacSi.getText()).append("</p>");
                html.append("<p><b>Lý do khám:</b> ").append(tfLyDoKham.getText()).append("</p>");
                html.append("<p><b>Ngày lập:</b> ").append(tfNgayLap.getText()).append("</p>");
                html.append("<p><b>Chẩn đoán:</b> ").append(txtChanDoan.getText()).append("</p>");
                html.append("<h3 style='text-align:center;'>--- DANH SÁCH THUỐC ---</h3>");
                html.append("<table>");
                html.append("<tr><th>Tên thuốc</th><th>Số lượng</th><th>Đơn giá</th></tr>");
                for (MedicineModel thuoc : danhSachThuoc) {
                    html.append("<tr>");
                    html.append("<td>").append(thuoc.getTenThuoc()).append("</td>");
                    html.append("<td>").append(thuoc.getSoLuong()).append("</td>");
                    html.append("<td>").append(String.format("%.0f", thuoc.getGiaTien())).append("</td>");
                    html.append("</tr>");
                }
                html.append("</table>");
                html.append("<p class='right'><b>Tiền thuốc:</b> ").append(tfTienThuoc.getText()).append("</p>");
                html.append("<p class='right'><b>Tiền khám:</b> ").append(tfTienKham.getText()).append("</p>");
                html.append("<p class='right'><b>Tổng tiền:</b> ").append(tfTongTien.getText()).append("</p>");
                html.append("<br><div style='text-align:right;'>");
                html.append("Người lập phiếu: ____________________<br>");
                html.append("Ngày ....... tháng ....... năm .......");
                html.append("</div>");
                html.append("</body></html>");

                // 2. Chuyển HTML sang PDF
                com.itextpdf.html2pdf.HtmlConverter.convertToPdf(html.toString(), new java.io.FileOutputStream(pdfFile));

                showAlert("Xuất PDF thành công", "Đã xuất phiếu khám ra file: " + pdfFile.getAbsolutePath(), Alert.AlertType.INFORMATION);
            } catch (Exception ex) {
                ex.printStackTrace();
                showAlert("Lỗi xuất PDF", "Không thể xuất PDF: " + ex.getMessage(), Alert.AlertType.ERROR);
            }
        });
    }

    private void handleSave() {
        if (!editable || report == null) {
            return;
        }
        String trieuChung = tfLyDoKham.getText() == null ? "" : tfLyDoKham.getText().trim();
        String chanDoan = comboText(cbChanDoan);
        String loaiBenh = comboText(cbLoaiBenhDuDoan);
        if (trieuChung.isEmpty() || chanDoan.isEmpty()) {
            showAlert("Thiếu thông tin", "Vui lòng nhập triệu chứng và chẩn đoán.", Alert.AlertType.WARNING);
            return;
        }
        report.setLyDoKham(trieuChung);
        report.setChanDoan(chanDoan);
        report.setKetQuaKham(loaiBenh);
        UserContext user = UserContext.getInstance();
        if (user.getRole() == Role.DOCTOR && user.getUserId() != null) {
            report.setMaBacSi(user.getUserId());
        }
        boolean isNew = report.getMaPhieuKham() == null;
        try {
            ExamService.saveExam(report, List.copyOf(danhSachThuoc));
        } catch (ExamService.ExamException ex) {
            showAlert("Không lưu được phiếu khám", ex.getMessage(), Alert.AlertType.ERROR);
            return;
        }
        showAlert("Thành công", (isNew ? "Đã lập phiếu khám " : "Đã cập nhật phiếu khám ")
                + report.getMaPhieuKham() + " và hóa đơn.", Alert.AlertType.INFORMATION);
        reloadFromDatabase();
        if (onSaved != null) {
            onSaved.run();
        }
    }

    /** UC09 - Thanh toan hoa don cua phieu dang mo. */
    private void handlePay() {
        if (report == null || report.getMaPhieuKham() == null || bill == null) {
            return;
        }
        BillModel latest = BillDAO.getBillByPhieuKham(report.getMaPhieuKham());
        if (latest == null) {
            showAlert("Lỗi", "Phiếu khám chưa có hóa đơn.", Alert.AlertType.ERROR);
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Thanh toán hóa đơn");
        confirm.setHeaderText(null);
        confirm.setContentText(String.format(
                "Thu tiền hóa đơn %s cho bệnh nhân %s?%nTiền khám: %,.0f đ%nTiền thuốc: %,.0f đ%nTổng cộng: %,.0f đ",
                latest.getMaHoaDon(), report.getHoTen(), latest.getTienKham(),
                ExamService.tienThuoc(latest.getDanhSachThuoc()),
                latest.getTienKham() + ExamService.tienThuoc(latest.getDanhSachThuoc())));
        if (confirm.showAndWait().filter(ButtonType.OK::equals).isEmpty()) {
            return;
        }
        String error = ExamService.payBill(report.getMaPhieuKham());
        if (error != null) {
            showAlert("Không thanh toán được", error, Alert.AlertType.ERROR);
        } else {
            showAlert("Thành công", "Đã thanh toán hóa đơn " + latest.getMaHoaDon() + ".", Alert.AlertType.INFORMATION);
        }
        reloadFromDatabase();
        if (onSaved != null) {
            onSaved.run();
        }
    }

    private void reloadFromDatabase() {
        if (report != null && report.getMaKhamBenh() != null) {
            loadMedicalReportByMaKhamBenh(report.getMaKhamBenh());
        }
    }

    @FXML
    private void openMedicineSelectionDialog() {
        if (!editable) {
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/views/medicine_selection_dialog.fxml")
            );
            Parent root = loader.load();
            MedicineSelectionDialogController controller = loader.getController();
            // So luong toi da cho moi thuoc = ton kho + phan da luu trong don - phan dang ke
            controller.setExtraAvailable(this::extraAvailable);
            controller.setOnMedicineSelected(this::addMedicine);

            Stage dialogStage = new Stage();
            dialogStage.setTitle("Thêm thuốc vào đơn thuốc");
            dialogStage.initModality(Modality.APPLICATION_MODAL);
            if (btnThemThuoc.getScene() != null
                    && btnThemThuoc.getScene().getWindow() != null) {
                dialogStage.initOwner(btnThemThuoc.getScene().getWindow());
            }
            dialogStage.setScene(new Scene(root));
            dialogStage.showAndWait();
        } catch (Exception ex) {
            ex.printStackTrace();
            showAlert("Lỗi", "Không thể mở cửa sổ chọn thuốc: " + ex.getMessage(), Alert.AlertType.ERROR);
        }
    }

    @Override
    public void onDataChanged(MedicineModel updatedMedicine, String action) {
        if ("INSERT".equals(action)) {
            addMedicine(updatedMedicine);
        }
    }

    // ===================== Tien ich =====================

    private static String comboText(ComboBox<String> combo) {
        String text = combo.isEditable() && combo.getEditor() != null
                ? combo.getEditor().getText()
                : combo.getValue();
        return text == null ? "" : text.trim();
    }

    private static void setComboText(ComboBox<String> combo, String value) {
        combo.setValue(value);
        if (combo.isEditable() && combo.getEditor() != null) {
            combo.getEditor().setText(value == null ? "" : value);
        }
    }

    private void showAlert(String title, String content, Alert.AlertType type) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}
