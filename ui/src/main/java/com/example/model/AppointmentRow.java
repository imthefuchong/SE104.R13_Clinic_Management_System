package com.example.model;

/** Mot dong trong danh sach kham benh trong ngay (UC08). */
public record AppointmentRow(
        String maKhamBenh,
        String maBenhNhan,
        String hoTen,
        String gioiTinh,
        String namSinh,
        String diaChi,
        boolean daKham
) {
    public String status() {
        return daKham ? "Đã khám" : "Đang chờ";
    }
}
