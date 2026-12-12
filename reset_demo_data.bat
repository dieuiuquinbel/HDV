@echo off
setlocal EnableExtensions
cd /d "%~dp0"
chcp 65001 > nul
title Reset Du Lieu Demo - ESportKing
color 0B

echo ==========================================================
echo   DANG LAM SACH TOAN BO DON HANG, GIAO DICH ^& TIEN VI...
echo ==========================================================
echo.

:: 0. Doc cau hinh mat khau tu .env neu co
set "MYSQL_PWD=123456"
if exist ".env" (
    for /f "usebackq eol=# tokens=1* delims==" %%A in (".env") do (
        if /i "%%A"=="MYSQL_ROOT_PASSWORD" set "MYSQL_PWD=%%B"
        if /i "%%A"=="SPRING_DATASOURCE_PASSWORD" set "MYSQL_PWD=%%B"
        if /i "%%A"=="DB_PASSWORD" set "MYSQL_PWD=%%B"
    )
)

:: 1. Tim duong dan mysql.exe
set "MYSQL_CMD="
for %%I in (mysql.exe) do set "MYSQL_CMD=%%~$PATH:I"

if not defined MYSQL_CMD (
    if exist "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" (
        set "MYSQL_CMD=C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
    ) else if exist "C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe" (
        set "MYSQL_CMD=C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe"
    ) else (
        for /f "delims=" %%F in ('powershell -NoProfile -Command "(Get-ChildItem -Path 'C:\Program Files\MySQL' -Recurse -Filter 'mysql.exe' -ErrorAction SilentlyContinue | Select-Object -First 1).FullName"') do set "MYSQL_CMD=%%F"
    )
)

if not defined MYSQL_CMD (
    echo [LOI] Khong tim thay mysql.exe tren he thong!
    exit /b 1
)

echo [+] Su dung MySQL tai: "%MYSQL_CMD%"

:: Dung backend truoc khi reset de khong co yeu cau ghi du lieu song song.
powershell -NoProfile -Command "if (Get-NetTCPConnection -State Listen -ErrorAction SilentlyContinue | Where-Object { $_.LocalPort -ge 8080 -and $_.LocalPort -le 8085 }) { exit 1 }"
if %ERRORLEVEL% neq 0 (
    echo [LOI] Hay dung cac backend 8080-8085 truoc khi reset.
    exit /b 1
)

:: Giu ID tai khoan mac dinh; khong tai su dung ID da xoa cho tai khoan moi.
set "SQL_CLEAN=SET FOREIGN_KEY_CHECKS = 0; TRUNCATE TABLE booking_db.service_requests; TRUNCATE TABLE booking_db.user_vouchers; TRUNCATE TABLE booking_db.user_favorites; TRUNCATE TABLE booking_db.booking_price_lines; TRUNCATE TABLE booking_db.booking_slots; TRUNCATE TABLE booking_db.active_slot_locks; TRUNCATE TABLE booking_db.booking_idempotency; TRUNCATE TABLE booking_db.bookings; TRUNCATE TABLE payment_db.payment_attempts; TRUNCATE TABLE payment_db.payment_reconciliations; TRUNCATE TABLE payment_db.refunds; TRUNCATE TABLE payment_db.payment_transactions; TRUNCATE TABLE payment_db.wallet_transactions; TRUNCATE TABLE payment_db.wallets; TRUNCATE TABLE notification_db.notifications; TRUNCATE TABLE user_db.otps; DELETE FROM user_db.users WHERE email NOT IN ('admin', 'staff1', 'staff2', 'staff3', 'customer'); UPDATE user_db.users SET token_version = token_version + 1; INSERT INTO payment_db.wallets (user_id, balance, status) SELECT id, 0.00, 'ACTIVE' FROM user_db.users WHERE email = 'customer'; SET FOREIGN_KEY_CHECKS = 1;"

"%MYSQL_CMD%" --host=127.0.0.1 -u root -e "%SQL_CLEAN%"
if %ERRORLEVEL% neq 0 (
    echo [LOI] Khong the thuc thi SQL lam sach du lieu! Kiem tra lai mat khau MySQL trong .env.
    exit /b 1
)

echo.
echo [+] Ket qua xac minh sau khi reset:
"%MYSQL_CMD%" --host=127.0.0.1 -u root -e "SELECT COUNT(*) AS 'Don dat (bookings)' FROM booking_db.bookings; SELECT COUNT(*) AS 'Giao dich (payments)' FROM payment_db.payment_transactions; SELECT COUNT(*) AS 'Thong bao (notifications)' FROM notification_db.notifications; SELECT COUNT(*) AS 'Yeu cau phuc vu' FROM booking_db.service_requests; SELECT id, email, role FROM user_db.users ORDER BY id; SELECT user_id, balance AS 'So du vi' FROM payment_db.wallets;"
if %ERRORLEVEL% neq 0 exit /b 1

echo.
echo [OK] DA RESET SACH TOAN BO DU LIEU! SAN SANG DAT LAI TU DON #1!
