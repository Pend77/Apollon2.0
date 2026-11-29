@echo off
rem ============================================================================
rem  Apollon Neu entfernen. Die Turnierdaten in %USERPROFILE%\ApollonNeu\daten bleiben erhalten.
rem    deinstallieren.cmd                   aus %LOCALAPPDATA%\Programs\ApollonNeu
rem    deinstallieren.cmd "D:\ApollonNeu"   aus einem eigenen Ordner
rem ============================================================================
chcp 65001 >nul
setlocal EnableExtensions
title Apollon Neu entfernen

set "ZIEL=%LOCALAPPDATA%\Programs\ApollonNeu"
if not "%~1"=="" set "ZIEL=%~f1"

if not exist "%ZIEL%\ApollonNeu.exe" (
    echo In "%ZIEL%" ist kein Apollon Neu installiert.
    goto ende
)

choice /c JN /m "Apollon Neu aus %ZIEL% entfernen? Die Turnierdaten bleiben erhalten"
if errorlevel 2 goto ende

powershell -NoProfile -Command "try { $c = New-Object Net.Sockets.TcpClient; $c.Connect('localhost', 8080); $c.Close(); exit 0 } catch { exit 1 }"
if not errorlevel 1 (
    echo Apollon Neu läuft noch. Bitte erst das Fenster von Apollon Neu schließen.
    goto ende
)

for %%O in ("%USERPROFILE%\Desktop" "%APPDATA%\Microsoft\Windows\Start Menu\Programs") do (
    if exist "%%~O\Apollon Neu.lnk" del "%%~O\Apollon Neu.lnk"
)
powershell -NoProfile -Command "try { Start-Process netsh -Verb RunAs -Wait -WindowStyle Hidden -ArgumentList 'advfirewall firewall delete rule name=\"Apollon Neu\"' } catch { }"
rmdir /s /q "%ZIEL%"

echo Apollon Neu ist entfernt.
echo Die Turnierdaten liegen weiter in %USERPROFILE%\ApollonNeu\daten

:ende
pause
