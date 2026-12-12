@echo off
REM ===================================================================
REM Chia se ESportKing ra Internet qua Cloudflare Quick Tunnel (HTTPS)
REM Tu dong build frontend neu chua co, chay serve-web.mjs (port 4173)
REM va mo link https://*.trycloudflare.com cong khai
REM ===================================================================
chcp 65001 >nul
cd /d "%~dp0"
title ESPORTKING - CHIA SE ONLINE (CLOUDFLARE TUNNEL)

if not exist "logs" mkdir logs

if not exist "frontend\dist\index.html" (
    echo [THONG BAO] Chua co ban build frontend, dang chay npm run build...
    cd frontend
    call npm run build
    cd ..
)

REM Kiem tra cong 4173 (serve-web.mjs)
netstat -ano | findstr :4173 | findstr LISTENING >nul 2>&1
if %ERRORLEVEL% neq 0 (
    echo [THONG BAO] Dang khoi dong Web Server ban build tren cong 4173...
    start "" /B node scripts\serve-web.mjs > logs\serve-web.log 2>&1
    timeout /t 2 /nobreak >nul
)

set "CF_BIN=cloudflared"
where cloudflared >nul 2>&1
if %ERRORLEVEL% neq 0 (
    if exist "logs\cloudflared.exe" (
        set "CF_BIN=logs\cloudflared.exe"
    ) else (
        echo [THONG BAO] Dang tai cloudflared.exe...
        powershell -NoProfile -Command "Invoke-WebRequest -Uri 'https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-windows-amd64.exe' -OutFile 'logs\cloudflared.exe'"
        set "CF_BIN=logs\cloudflared.exe"
    )
)

echo.
echo ===================================================================
echo   DANG MO LINK HTTPS CONG KHAI CHO ESPORTKING (http://127.0.0.1:4173)
echo   Giu cua so nay mo khi dang demo. Nhan Ctrl+C de tat chia se.
echo ===================================================================
echo.
"%CF_BIN%" tunnel --url http://127.0.0.1:4173 --protocol http2 --edge-ip-version 4 --no-autoupdate
pause
