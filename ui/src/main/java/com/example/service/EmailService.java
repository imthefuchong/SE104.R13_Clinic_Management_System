package com.example.service;

import javax.mail.*;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;
import java.io.InputStream;
import java.util.Properties;

public class EmailService {
    private static final String USERNAME;
    private static final String PASSWORD;
    private static final String SMTP_HOST;
    private static final String SMTP_PORT;

    static {
        Properties config = new Properties();
        try (InputStream input = EmailService.class.getResourceAsStream("/email.properties")) {
            if (input != null) {
                config.load(input);
            }
        } catch (Exception e) {
            System.err.println("Không thể đọc email.properties: " + e.getMessage());
        }

        // Ưu tiên biến môi trường (không commit mật khẩu email lên GitHub)
        String envUser = System.getenv("SMTP_USER");
        String envPass = System.getenv("SMTP_PASS");
        USERNAME = (envUser != null && !envUser.isBlank()) ? envUser.trim() : trimOrNull(config.getProperty("email.username"));
        PASSWORD = (envPass != null && !envPass.isBlank()) ? envPass.trim() : trimOrNull(config.getProperty("email.password"));
        String host = config.getProperty("email.host");
        String port = config.getProperty("email.port");
        SMTP_HOST = (host != null && !host.isBlank()) ? host.trim() : "smtp.gmail.com";
        SMTP_PORT = (port != null && !port.isBlank()) ? port.trim() : "587";
    }

    private static String trimOrNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    public static boolean isConfigured() {
        return USERNAME != null && !USERNAME.isBlank()
                && PASSWORD != null && !PASSWORD.isBlank()
                && !USERNAME.contains("your_email")
                && !PASSWORD.contains("your_app_password");
    }

    public static void sendOTP(String toEmail, String otp) throws MessagingException {
        if (!isConfigured()) {
            throw new MessagingException("Chưa cấu hình tài khoản SMTP (biến môi trường SMTP_USER / SMTP_PASS hoặc file email.properties).");
        }
        Properties props = new Properties();
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.host", SMTP_HOST);
        props.put("mail.smtp.port", SMTP_PORT);

        Session session = Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(USERNAME, PASSWORD);
            }
        });

        Message message = new MimeMessage(session);
        message.setFrom(new InternetAddress(USERNAME));
        message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(toEmail));
        message.setSubject("Mã xác thực OTP - Khôi phục mật khẩu");
        message.setText("Mã OTP khôi phục mật khẩu của bạn là: " + otp + "\nMã có hiệu lực trong 5 phút.");

        Transport.send(message);
    }
}
