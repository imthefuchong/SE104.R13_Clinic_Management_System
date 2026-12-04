-- Du lieu mau. Mat khau tat ca tai khoan mau: 123456 (luu dang SHA-256, xem PasswordUtil.java)
INSERT INTO Role VALUES ('ADMIN','Quản trị viên'),('DOCTOR','Bác sĩ'),('NURSE','Y tá'),('MANAGER','Quản lý');

INSERT INTO NhanVien (MaNhanVien,Ho,Ten,RoleID,Luong,NgaySinh,GioiTinh,CCCD,DiaChi,SDT,Email,TenDangNhap,MatKhau,TrangThaiTaiKhoan) VALUES
('NV0001','Nguyễn Văn','An','ADMIN',15000000,'1985-03-12','Nam','079085000001','Q1, TP.HCM','0901000001','admin@clinic.vn','admin01','8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92','Hoạt động'),
('NV0002','Trần Thị','Bình','DOCTOR',25000000,'1988-07-21','Nữ','079088000002','Q3, TP.HCM','0901000002','bacsi1@clinic.vn','bacs01','8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92','Hoạt động'),
('NV0003','Lê Văn','Cường','NURSE',10000000,'1995-01-05','Nam','079095000003','Q5, TP.HCM','0901000003','yta1@clinic.vn','yta01','8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92','Hoạt động'),
('NV0004','Phạm Thị','Dung','MANAGER',18000000,'1990-11-30','Nữ','079090000004','Q7, TP.HCM','0901000004','ql1@clinic.vn','ql01','8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92','Hoạt động'),
('NV0005','Võ Thị','Hà','DOCTOR',25000000,'1987-05-17','Nữ','079087000005','Thủ Đức, TP.HCM','0901000005','bacsi2@clinic.vn','bacs02','8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92','Đã khóa'),
('NV0006','Hoàng Văn','Em','NURSE',10000000,'1996-09-09','Nam','079096000006','Q10, TP.HCM','0901000006','yta2@clinic.vn',NULL,NULL,NULL);

INSERT INTO QuiDinh VALUES ('MAX_PATIENT_PER_DAY',40),('DEFAULT_TIEN_KHAM',30000);

INSERT INTO BenhNhan VALUES
('BN0001','Nguyễn Văn','Minh','1990-02-14','0912000001','Nam','Q1, TP.HCM'),
('BN0002','Trần Thị','Lan','1985-06-30','0912000002','Nữ','Q2, TP.HCM'),
('BN0003','Lê Hoàng','Nam','2001-12-01','0912000003','Nam','Q4, TP.HCM');

INSERT INTO Thuoc VALUES
('T0001','Paracetamol 500mg','Giảm đau, hạ sốt',500,2000,'Viên','Uống 1 viên mỗi 6 giờ','2027-12-31','Còn hàng'),
('T0002','Amoxicillin 500mg','Kháng sinh',300,5000,'Viên','Uống 1 viên x 3 lần/ngày','2027-06-30','Còn hàng'),
('T0003','Vitamin C 500mg','Bổ sung vitamin',800,1500,'Viên','Uống 1 viên mỗi ngày','2028-01-31','Còn hàng');
