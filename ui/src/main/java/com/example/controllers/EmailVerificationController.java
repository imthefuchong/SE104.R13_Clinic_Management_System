package com.example.controllers;

import com.example.DAO.StaffDAO;
import com.example.service.EmailService;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import javax.mail.MessagingException;
import java.io.IOException;
import java.security.SecureRandom;
import java.time.Instant;

public class EmailVerificationController {
    private static final long OTP_TTL_SECONDS = 300; // 5 phút theo đặc tả UC13
    private static final SecureRandom RANDOM = new SecureRandom();

    @FXML private TextField emailField;
    @FXML private TextField maNhanVienField;
    @FXML private Button btnXacNhan;

    private static String currentOTP;
    private static String currentEmail;
    private static String currentUsername;
    private static Instant otpExpiresAt;
    private static boolean otpVerified;

    @FXML
    private void handleSendOTP() {
        String email = emailField.getText() == null ? "" : emailField.getText().trim();
        String loginOrId = maNhanVienField.getText() == null ? "" : maNhanVienField.getText().trim();

        if (email.isEmpty() || loginOrId.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Vui lòng nhập đầy đủ tên đăng nhập (hoặc mã NV) và email.");
            return;
        }

        String matchedUsername;
        try {
            matchedUsername = StaffDAO.findUsernameByLoginAndEmail(loginOrId, email);
        } catch (RuntimeException exception) {
            showAlert(Alert.AlertType.ERROR, "Không thể kết nối cơ sở dữ liệu: " + exception.getMessage());
            return;
        }

        if (matchedUsername == null) {
            showAlert(Alert.AlertType.WARNING, "Tên đăng nhập và email không khớp với thông tin nhân viên.");
            return;
        }

        issueOTP(matchedUsername, email);

        btnXacNhan.setText("Đang gửi...");
        btnXacNhan.setDisable(true);

        new Thread(() -> {
            try {
                if (!EmailService.isConfigured()) {
                    Platform.runLater(() -> {
                        btnXacNhan.setText("Gửi lại mã");
                        btnXacNhan.setDisable(false);
                        showAlert(Alert.AlertType.INFORMATION,
                                "Chưa cấu hình SMTP (SMTP_USER/SMTP_PASS). Mã OTP kiểm thử (hiệu lực 5 phút): " + currentOTP);
                        openOTPDialog();
                    });
                    return;
                }

                EmailService.sendOTP(email, currentOTP);

                Platform.runLater(() -> {
                    btnXacNhan.setText("Gửi lại mã");
                    btnXacNhan.setDisable(false);
                    showAlert(Alert.AlertType.INFORMATION,
                            "Đã gửi mã OTP đến email " + email + ". Mã có hiệu lực trong 5 phút.");
                    openOTPDialog();
                });

            } catch (MessagingException e) {
                e.printStackTrace();
                Platform.runLater(() -> {
                    showAlert(Alert.AlertType.ERROR, "Không thể gửi email xác thực: " + e.getMessage());
                    btnXacNhan.setText("Gửi mã xác nhận");
                    btnXacNhan.setDisable(false);
                });
            }
        }).start();
    }

    public static void issueOTP(String username, String email) {
        currentOTP = String.format("%06d", RANDOM.nextInt(1_000_000));
        currentUsername = username;
        currentEmail = email;
        otpExpiresAt = Instant.now().plusSeconds(OTP_TTL_SECONDS);
        otpVerified = false;
    }

    public static boolean isOTPExpired() {
        return otpExpiresAt == null || Instant.now().isAfter(otpExpiresAt);
    }

    /** Cho phép kiểm thử trường hợp OTP hết hạn. */
    public static void setOtpExpiresAtForTest(Instant instant) {
        otpExpiresAt = instant;
    }

    public static boolean verifyOTP(String input) {
        if (input == null || currentOTP == null || isOTPExpired()) {
            return false;
        }
        if (currentOTP.equals(input.trim())) {
            otpVerified = true;
            return true;
        }
        return false;
    }

    public static boolean isOTPVerified() {
        return otpVerified && !isOTPExpired();
    }

    public static void clearSession() {
        currentOTP = null;
        currentEmail = null;
        currentUsername = null;
        otpExpiresAt = null;
        otpVerified = false;
    }

    private void openOTPDialog() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/OTP_verification.fxml"));
            Parent root = loader.load();

            Stage stage = new Stage();
            stage.setTitle("Xác minh OTP");
            stage.setScene(new Scene(root));
            stage.setResizable(false);
            stage.show();

            ((Stage) emailField.getScene().getWindow()).close();
        } catch (IOException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Không thể mở giao diện xác minh OTP.");
        }
    }

    public static String getCurrentOTP() {
        return currentOTP;
    }

    public static String getCurrentID() {
        return currentUsername;
    }

    public static String getCurrentEmail() {
        return currentEmail;
    }

    private void showAlert(Alert.AlertType type, String message) {
        Alert alert = new Alert(type);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
