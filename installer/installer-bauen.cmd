@echo off
rem ============================================================================
rem  Baut das Installationspaket von Apollon Neu fuer Windows.
rem
rem  Ergebnis: installer\ausgabe\ApollonNeu-<Version>-Windows.zip
rem    ApollonNeu\        Programm mit eingebautem Java (kein Java auf dem Laptop noetig)
rem    installieren.cmd   kopiert das Programm, legt Verknuepfungen an, gibt Port 8080 frei
rem    deinstallieren.cmd entfernt das Programm, die Turnierdaten bleiben
rem    LIESMICH.txt, LICENSE.txt
rem    ApollonNeu\lizenzen  Lizenztexte der Bibliotheken
rem
rem  Voraussetzung zum Bauen: JDK 21 (mit jpackage). Node laedt der Maven-Build selbst.
rem ============================================================================
chcp 65001 >nul
setlocal
cd /d "%~dp0.."

set "VERSION=0.1.0"
set "AUSGABE=installer\ausgabe"

set "JPACKAGE=jpackage"
if defined JAVA_HOME set "JPACKAGE=%JAVA_HOME%\bin\jpackage.exe"
"%JPACKAGE%" --version >nul 2>&1
if errorlevel 1 (
    echo jpackage wurde nicht gefunden. Zum Bauen wird ein JDK 21 gebraucht, JAVA_HOME bitte darauf setzen.
    exit /b 1
)

echo 1/4 Programm bauen und testen ...
rem voller Pfad: Windows sucht je nach Einstellung nicht im aktuellen Ordner
call "%~dp0..\mvnw.cmd" -B -q clean verify
if errorlevel 1 (
    echo Bauen oder Tests fehlgeschlagen.
    exit /b 1
)

echo 2/4 Alte Ausgabe entfernen ...
if exist "%AUSGABE%" rmdir /s /q "%AUSGABE%"
mkdir "%AUSGABE%\staging"
mkdir "%AUSGABE%\paket"
copy /y "apollon-server\target\apollon-neu.jar" "%AUSGABE%\staging\" >nul

echo 3/4 Programmordner mit eingebautem Java erzeugen (jpackage) ...
"%JPACKAGE%" --type app-image ^
    --name ApollonNeu ^
    --app-version %VERSION% ^
    --vendor "Apollon Neu" ^
    --description "Auswertung von Bogenturnieren" ^
    --icon "installer\apollon.ico" ^
    --input "%AUSGABE%\staging" ^
    --main-jar apollon-neu.jar ^
    --win-console ^
    --java-options "-Dapollon.browser-oeffnen=true" ^
    --java-options "-Dfile.encoding=UTF-8" ^
    --java-options "-Xmx1g" ^
    --jlink-options "--strip-debug --no-header-files --no-man-pages" ^
    --dest "%AUSGABE%\paket"
if errorlevel 1 (
    echo jpackage ist fehlgeschlagen.
    exit /b 1
)

copy /y "installer\vorlage\installieren.cmd" "%AUSGABE%\paket\" >nul
copy /y "installer\vorlage\deinstallieren.cmd" "%AUSGABE%\paket\" >nul
copy /y "installer\vorlage\LIESMICH.txt" "%AUSGABE%\paket\" >nul
copy /y "LICENSE" "%AUSGABE%\paket\LICENSE.txt" >nul

rem Lizenztexte der Bibliotheken neben das Programm legen, installieren.cmd kopiert sie mit
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0lizenzen-sammeln.ps1" -Jar "%AUSGABE%\staging\apollon-neu.jar" -Ziel "%AUSGABE%\paket\ApollonNeu\lizenzen"
if errorlevel 1 (
    echo Die Lizenztexte liessen sich nicht sammeln.
    exit /b 1
)

echo 4/4 ZIP packen ...
rem Virenscanner sperren frisch erzeugte Dateien kurz, deshalb mehrere Versuche. Ohne fertiges ZIP gilt das Bauen als gescheitert.
powershell -NoProfile -Command ^
  "Add-Type -AssemblyName System.IO.Compression.FileSystem;" ^
  "$zip = Join-Path (Resolve-Path '%AUSGABE%') 'ApollonNeu-%VERSION%-Windows.zip'; $quelle = (Resolve-Path '%AUSGABE%\paket').Path;" ^
  "for ($i = 1; $i -le 5; $i++) { try { if (Test-Path $zip) { Remove-Item $zip }; [IO.Compression.ZipFile]::CreateFromDirectory($quelle, $zip); break } catch { Write-Host ('Versuch ' + $i + ': ' + $_.Exception.Message); Start-Sleep -Seconds 3 } };" ^
  "if (Test-Path $zip) { exit 0 } else { exit 1 }"
if errorlevel 1 (
    echo Das ZIP liess sich nicht erstellen.
    exit /b 1
)
rmdir /s /q "%AUSGABE%\staging"

echo.
echo Fertig: %AUSGABE%\ApollonNeu-%VERSION%-Windows.zip
echo Auf dem Turnier-Laptop entpacken und installieren.cmd doppelklicken.
exit /b 0
