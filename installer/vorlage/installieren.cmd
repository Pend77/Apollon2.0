@echo off
rem ============================================================================
rem  Apollon Neu installieren (oder auf eine neue Version aktualisieren)
rem
rem    installieren.cmd                     nach %LOCALAPPDATA%\Programs\ApollonNeu
rem    installieren.cmd "D:\ApollonNeu"     in einen eigenen Ordner
rem
rem  Optionen (nach dem Ordner): /ohneVerknuepfungen  /ohneFirewall
rem
rem  Java ist im Programm enthalten, es muss nichts vorher installiert werden.
rem  Die Turnierdaten liegen getrennt in %USERPROFILE%\ApollonNeu\daten und bleiben bei
rem  einer neuen Version erhalten.
rem ============================================================================
chcp 65001 >nul
setlocal EnableExtensions
title Apollon Neu installieren

set "QUELLE=%~dp0ApollonNeu"
set "ZIEL=%LOCALAPPDATA%\Programs\ApollonNeu"
set "VERKNUEPFUNGEN=1"
set "FIREWALL=1"

:argumente
if "%~1"=="" goto argumente_fertig
if /i "%~1"=="/ohneVerknuepfungen" (set "VERKNUEPFUNGEN=0" & shift & goto argumente)
if /i "%~1"=="/ohneFirewall" (set "FIREWALL=0" & shift & goto argumente)
set "ZIEL=%~f1"
shift
goto argumente
:argumente_fertig

if not exist "%QUELLE%\ApollonNeu.exe" (
    echo Der Ordner ApollonNeu fehlt neben diesem Skript. Bitte das ZIP vollständig entpacken.
    goto fehler
)

rem Sicherung: nie in einen fremden Ordner spiegeln. Erlaubt ist ein leerer Ordner oder eine frühere Installation.
if exist "%ZIEL%\" if not exist "%ZIEL%\ApollonNeu.exe" (
    dir /b "%ZIEL%" 2>nul | findstr "." >nul && (
        echo Der Ordner "%ZIEL%" ist nicht leer und enthält kein Apollon Neu.
        echo Bitte einen leeren oder neuen Ordner angeben.
        goto fehler
    )
)

rem Läuft Apollon noch? Dann sind die Dateien gesperrt.
powershell -NoProfile -Command "try { $c = New-Object Net.Sockets.TcpClient; $c.Connect('localhost', 8080); $c.Close(); exit 0 } catch { exit 1 }"
if not errorlevel 1 (
    echo Apollon Neu läuft noch. Bitte erst das Fenster von Apollon Neu schließen und dann noch einmal installieren.
    goto fehler
)

echo Apollon Neu wird nach "%ZIEL%" kopiert ...
robocopy "%QUELLE%" "%ZIEL%" /MIR /NFL /NDL /NJH /NJS /NP >nul
if errorlevel 8 (
    echo Das Kopieren ist fehlgeschlagen.
    goto fehler
)

if "%VERKNUEPFUNGEN%"=="1" (
    echo Verknüpfungen auf dem Desktop und im Startmenü ...
    powershell -NoProfile -Command ^
      "$s = New-Object -ComObject WScript.Shell;" ^
      "foreach ($ort in @([Environment]::GetFolderPath('Desktop'), [Environment]::GetFolderPath('Programs'))) {" ^
      "  $v = $s.CreateShortcut((Join-Path $ort 'Apollon Neu.lnk'));" ^
      "  $v.TargetPath = '%ZIEL%\ApollonNeu.exe'; $v.WorkingDirectory = '%ZIEL%';" ^
      "  $v.Description = 'Apollon Neu, Auswertung von Bogenturnieren'; $v.Save() }"
)

if "%FIREWALL%"=="1" (
    echo Port 8080 für Tablets und Handys im WLAN freigeben. Windows fragt dafür nach Administratorrechten ...
    powershell -NoProfile -Command ^
      "try { Start-Process netsh -Verb RunAs -Wait -WindowStyle Hidden -ArgumentList 'advfirewall firewall delete rule name=\"Apollon Neu\"'; Start-Process netsh -Verb RunAs -Wait -WindowStyle Hidden -ArgumentList 'advfirewall firewall add rule name=\"Apollon Neu\" dir=in action=allow protocol=TCP localport=8080 profile=private,domain'; exit 0 } catch { exit 1 }"
    if errorlevel 1 (
        echo Die Freigabe wurde nicht erteilt. Tablets erreichen den Laptop dann eventuell nicht.
        echo Später noch einmal installieren.cmd starten oder beim ersten Start "Zugriff zulassen" wählen.
    )
)

echo.
echo Apollon Neu ist installiert.
echo   Programm: %ZIEL%
echo   Daten:    %USERPROFILE%\ApollonNeu\daten
echo Start über die Verknüpfung "Apollon Neu" auf dem Desktop.
echo.
if "%APOLLON_STILL%"=="1" exit /b 0
pause
exit /b 0

:fehler
if "%APOLLON_STILL%"=="1" exit /b 1
pause
exit /b 1
