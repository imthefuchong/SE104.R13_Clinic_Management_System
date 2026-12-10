package com.example.controllers;

import com.example.model.AppointmentRow;
import com.example.model.Role;
import com.example.model.UserContext;
import com.example.service.AppointmentService;
import com.example.service.ExamService;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Modality;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.net.URL;
import java.time.LocalDate;
import java.util.function.Function;

public class AppointmentController {

    @FXML private Label lblExamDate;

    @FXML
    private TableView<AppointmentRow> tblAppointments;

    @FXML private TableColumn<AppointmentRow, String> colOrder;
    @FXML private TableColumn<AppointmentRow, String> colPatientId;
    @FXML private TableColumn<AppointmentRow, String> colFullName;
    @FXML private TableColumn<AppointmentRow, String> colGender;
    @FXML private TableColumn<AppointmentRow, String> colBirthYear;
    @FXML private TableColumn<AppointmentRow, String> colAddress;
    @FXML private TableColumn<AppointmentRow, String> colStatus;
    @FXML private Button btnMedicalReport;

    private LocalDate examDate = LocalDate.now();

    @FXML
    private void initialize() {
        colOrder.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(String.valueOf(
                        cell.getTableView().getItems().indexOf(cell.getValue()) + 1)));
        colOrder.setSortable(false);
        colOrder.setReorderable(false);
        configureColumn(colPatientId, AppointmentRow::maBenhNhan);
        configureColumn(colFullName, AppointmentRow::hoTen);
        configureColumn(colGender, AppointmentRow::gioiTinh);
        configureColumn(colBirthYear, AppointmentRow::namSinh);
        configureColumn(colAddress, AppointmentRow::diaChi);
        configureColumn(colStatus, AppointmentRow::status);

        configureStatusCells();

        tblAppointments.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY
        );

        // UC10: nhấp đúp vào bệnh nhân để lập hoặc xem phiếu khám
        tblAppointments.setRowFactory(table -> {
            javafx.scene.control.TableRow<AppointmentRow> row = new javafx.scene.control.TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    openMedicalReport(row.getItem());
                }
            });
            return row;
        });

        refreshList();
        updateDateLabel();
    }

    @FXML
    private void handleOpenMedicalReport() {
        AppointmentRow selected = tblAppointments.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showMessage("Vui lòng chọn một bệnh nhân trong danh sách.");
            return;
        }
        openMedicalReport(selected);
    }

    /**
     * Bệnh nhân "Đang chờ": bác sĩ/admin lập phiếu mới (y tá không lập được).
     * Bệnh nhân "Đã khám": mở phiếu đã lập; y tá/admin thanh toán hóa đơn tại đây.
     */
    private void openMedicalReport(AppointmentRow row) {
        Role role = UserContext.getInstance().getRole();
        if (!row.daKham()) {
            if (!ExamService.canEditReport(role)) {
                showMessage("Bệnh nhân chưa được khám. Chỉ bác sĩ hoặc quản trị viên mới lập được phiếu khám.");
                return;
            }
            if (examDate.isAfter(LocalDate.now())) {
                showMessage("Chưa đến ngày khám, chưa thể lập phiếu khám.");
                return;
            }
        }
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/medical_report.fxml"));
            Parent root = loader.load();
            MedicalReportController controller = loader.getController();
            controller.setOnSaved(this::refreshList);
            if (row.daKham()) {
                controller.loadMedicalReportByMaKhamBenh(row.maKhamBenh());
            } else {
                controller.initNewReport(row.maKhamBenh());
            }

            Stage dialog = new Stage();
            dialog.initOwner(tblAppointments.getScene().getWindow());
            dialog.initModality(Modality.WINDOW_MODAL);
            dialog.setTitle("Phiếu khám bệnh - " + row.hoTen());
            var bounds = Screen.getPrimary().getVisualBounds();
            dialog.setScene(new Scene(root,
                    Math.min(900, bounds.getWidth() - 60),
                    Math.min(760, bounds.getHeight() - 60)));
            dialog.showAndWait();
            refreshList();
        } catch (Exception exception) {
            exception.printStackTrace();
            showMessage("Chưa mở được phiếu khám. Xem lỗi chi tiết trong Terminal.");
        }
    }

    private void configureColumn(
            TableColumn<AppointmentRow, String> column,
            Function<AppointmentRow, String> valueProvider
    ) {
        column.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(
                        valueProvider.apply(cell.getValue())
                )
        );

        column.setSortable(false);
        column.setReorderable(false);
    }

    private void configureStatusCells() {
        colStatus.setCellFactory(column ->
                new TableCell<AppointmentRow, String>() {

                    private final Circle dot = new Circle(4);
                    private final Label label = new Label();
                    private final HBox content =
                            new HBox(8, dot, label);

                    {
                        content.setAlignment(Pos.CENTER_LEFT);
                        label.getStyleClass().add("status-text");
                    }

                    @Override
                    protected void updateItem(
                            String status,
                            boolean empty
                    ) {
                        super.updateItem(status, empty);

                        setText(null);

                        if (empty || status == null) {
                            setGraphic(null);
                            return;
                        }

                        label.setText(status);

                        dot.setFill(
                                "Đã khám".equals(status)
                                        ? Color.web("#559CE0")
                                        : Color.web("#68BC58")
                        );

                        setGraphic(content);
                    }
                }
        );
    }

    /** Tai lai danh sach kham cua ngay dang xem tu co so du lieu. */
    private void refreshList() {
        tblAppointments.setItems(FXCollections.observableArrayList(
                AppointmentService.getDailyList(examDate)));
        tblAppointments.refresh();
    }

    public void setExamDate(LocalDate date) {
        if (date != null) {
            examDate = date;
        }

        updateDateLabel();
        if (tblAppointments != null) {
            refreshList();
        }
    }

    private void updateDateLabel() {
        String weekday = switch (examDate.getDayOfWeek()) {
            case MONDAY -> "Thứ Hai";
            case TUESDAY -> "Thứ Ba";
            case WEDNESDAY -> "Thứ Tư";
            case THURSDAY -> "Thứ Năm";
            case FRIDAY -> "Thứ Sáu";
            case SATURDAY -> "Thứ Bảy";
            case SUNDAY -> "Chủ Nhật";
        };

        lblExamDate.setText(
                weekday + ", "
                + String.format("%02d", examDate.getDayOfMonth())
                + " tháng " + examDate.getMonthValue()
                + " năm " + examDate.getYear()
        );
    }

    @FXML
    private void handleAddPatient() {
        if (!canEditList()) {
            showMessage("Chỉ quản trị viên và y tá mới được lập danh sách khám.");
            return;
        }
        try {
            URL resource = getClass().getResource(
                    "/views/appointment_detail.fxml"
            );

            if (resource == null) {
                throw new IllegalStateException(
                        "Không tìm thấy appointment_detail.fxml"
                );
            }

            FXMLLoader loader = new FXMLLoader(resource);
            Parent root = loader.load();

            AppointmentDetailController controller =
                    loader.getController();

            controller.setExamDate(examDate);
            controller.setOnSaved(this::refreshList);

            ScrollPane scrollPane = new ScrollPane(root);
            scrollPane.setFitToWidth(true);
            scrollPane.setHbarPolicy(
                    ScrollPane.ScrollBarPolicy.NEVER
            );
            scrollPane.setStyle(
                    "-fx-background: white;"
                    + "-fx-background-color: white;"
            );

            Stage dialog = new Stage();

            dialog.initOwner(
                    tblAppointments.getScene().getWindow()
            );
            dialog.initModality(Modality.WINDOW_MODAL);
            dialog.setTitle("Tiếp nhận bệnh nhân");

            var bounds = Screen.getPrimary()
                    .getVisualBounds();

            dialog.setScene(
                    new Scene(
                            scrollPane,
                            Math.min(640, bounds.getWidth() - 60),
                            Math.min(720, bounds.getHeight() - 100)
                    )
            );

            dialog.showAndWait();

        } catch (Exception exception) {
            exception.printStackTrace();

            showMessage(
                    "Chưa mở được hộp thoại tiếp nhận. "
                    + "Xem lỗi chi tiết trong Terminal."
            );
        }
    }

    @FXML
    private void handleRemovePatient() {
        if (!canEditList()) {
            showMessage("Chỉ quản trị viên và y tá mới được chỉnh sửa danh sách khám.");
            return;
        }
        AppointmentRow selected = tblAppointments.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showMessage("Vui lòng chọn một bệnh nhân trong danh sách.");
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Bỏ bệnh nhân " + selected.hoTen() + " khỏi danh sách khám?");
        confirm.initOwner(tblAppointments.getScene().getWindow());
        confirm.setHeaderText(null);
        confirm.showAndWait().ifPresent(result -> {
            if (result == javafx.scene.control.ButtonType.OK) {
                String error = AppointmentService.removeFromDailyList(selected);
                if (error != null) {
                    showMessage(error);
                }
                refreshList();
            }
        });
    }

    /** UC08: quan tri vien va y ta duoc lap/chinh sua danh sach; bac si, quan ly chi xem. */
    private boolean canEditList() {
        Role role = UserContext.getInstance().getRole();
        return role == Role.ADMIN || role == Role.NURSE;
    }

    private void showMessage(String message) {
        Alert alert = new Alert(
                Alert.AlertType.INFORMATION
        );

        alert.initOwner(
                tblAppointments.getScene().getWindow()
        );
        alert.setTitle("Thông báo");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
