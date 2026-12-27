@echo off
rem ============================================================================
rem  Apollon Neu starten
rem
rem    start.cmd               Turnierbetrieb: Server starten und Browser öffnen
rem    start.cmd neu           vorher neu bauen (nach Änderungen am Code)
rem    start.cmd entwicklung   zusätzlich "ng serve" mit Neuladen bei Änderungen (Port 4200)
rem
rem  Der Server läuft in einem eigenen Fenster. Fenster schließen beendet ihn.
rem  Jede Eingabe ist sofort gespeichert.
rem
rem  Optional:
rem    set APOLLON_OPTIONEN=--apollon.datenverzeichnis=C:\Test   eigene Datenbank
rem    set APOLLON_OHNE_BROWSER=1                                 keinen Browser öffnen
rem ============================================================================
chcp 65001 >nul
setlocal
cd /d "%~dp0"
title Apollon Neu

set "JAR=apollon-server\target\apollon-neu.jar"
set "SERVER=http://localhost:8080"
set "PRUEF=%SERVER%/api/wizard/turnier/typen"
set "URL=%SERVER%"
set "MODUS=%~1"

set "JAVA=java"
if defined JAVA_HOME set "JAVA=%JAVA_HOME%\bin\java.exe"
"%JAVA%" -version >nul 2>&1
if errorlevel 1 (
    echo Java wurde nicht gefunden. Apollon Neu braucht Java 25, zum Beispiel Eclipse Temurin.
    pause
    exit /b 1
)
rem Mit einem älteren Java startet Apollon nicht und meldet nur "UnsupportedClassVersionError"
set "JAVA_NR=0"
for /f "tokens=3" %%V in ('""%JAVA%" -version 2>&1 | findstr /c:" version ""') do for /f "delims=.-" %%N in ("%%~V") do set "JAVA_NR=%%N"
if %JAVA_NR% lss 25 (
    echo Gefunden wurde Java %JAVA_NR%. Apollon Neu braucht Java 25, zum Beispiel Eclipse Temurin.
    echo Ist es schon installiert, bitte JAVA_HOME auf seinen Ordner setzen und dieses Fenster neu öffnen.
    pause
    exit /b 1
)

rem ---- Läuft Apollon schon? Dann nur den Browser öffnen -------------------------
curl -s -f -o nul "%PRUEF%" >nul 2>&1
if not errorlevel 1 (
    if /i "%MODUS%"=="neu" (
        echo Apollon Neu läuft noch. Zum Neubauen bitte erst das Server-Fenster schließen.
        pause
        exit /b 1
    )
    echo Apollon Neu läuft bereits.
    goto oberflaeche
)

rem ---- Bauen, wenn nötig -------------------------------------------------------
set "BAUEN="
if /i "%MODUS%"=="neu" set "BAUEN=1"
if not exist "%JAR%" set "BAUEN=1"
if defined BAUEN (
    echo Apollon Neu wird gebaut. Beim ersten Mal dauert das einige Minuten.
    rem clean ist nötig: sonst übernimmt Spring Boot Änderungen in anderen Modulen nicht ins fertige JAR
    call "%~dp0mvnw.cmd" -B -q clean package -DskipTests
    if errorlevel 1 (
        echo Das Bauen ist fehlgeschlagen. Die Meldungen stehen oben.
        pause
        exit /b 1
    )
)

rem ---- Server starten ----------------------------------------------------------
echo Apollon Neu wird gestartet ...
start "Apollon Neu Server (Fenster schließen beendet Apollon)" "%JAVA%" -jar "%JAR%" %APOLLON_OPTIONEN%

call :warten "%PRUEF%" 90
if errorlevel 1 (
    echo Der Server ist nicht gestartet. Bitte die Meldungen im Server-Fenster lesen.
    echo Häufige Ursache: Ein anderes Programm belegt bereits Port 8080.
    pause
    exit /b 1
)

:oberflaeche
rem ---- Entwicklung: ng serve dazu ----------------------------------------------
if /i not "%MODUS%"=="entwicklung" goto browser
curl -s -f -o nul http://localhost:4200 >nul 2>&1
if not errorlevel 1 goto ngbereit
if not exist "apollon-web\node_modules" (
    echo Pakete für die Oberfläche werden installiert ...
    pushd apollon-web
    call npm install --no-audit --no-fund
    popd
)
start "Apollon Neu Oberfläche (ng serve)" /d "%~dp0apollon-web" cmd /k npm start
echo Die Oberfläche wird übersetzt ...
call :warten "http://localhost:4200" 120
if errorlevel 1 (
    echo ng serve ist nicht gestartet. Bitte die Meldungen im Fenster "ng serve" lesen.
    pause
    exit /b 1
)
:ngbereit
set "URL=http://localhost:4200"

:browser
if not "%APOLLON_OHNE_BROWSER%"=="1" start "" "%URL%"
echo.
echo Apollon Neu ist bereit: %URL%
echo Die Adresse für Handys und Tablets im WLAN steht im Server-Fenster.
rem kurz stehen lassen, dann schließt sich dieses Fenster
ping -n 6 127.0.0.1 >nul
exit /b 0

rem ---- Wartet, bis eine Adresse antwortet. %1 = Adresse, %2 = Sekunden ---------
:warten
set /a "REST=%~2"
:warten_schleife
curl -s -f -o nul "%~1" >nul 2>&1
if not errorlevel 1 exit /b 0
set /a "REST-=1"
if %REST% leq 0 exit /b 1
ping -n 2 127.0.0.1 >nul
goto warten_schleife
