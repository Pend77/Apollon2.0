@echo off
rem ============================================================================
rem  Baut das Installationspaket von Apollon Neu fuer Windows.
rem
rem  Ergebnis: installer\ausgabe\ApollonNeu-<Version>-Windows.zip
rem    ApollonNeu\        Programm mit eingebautem Java (kein Java auf dem Laptop noetig)
rem    installieren.cmd   kopiert das Programm, legt Verknuepfungen an, gibt Port 8080 frei
rem    deinstallieren.cmd entfernt das Programm, die Turnierdaten bleiben
rem    LIESMICH.txt, LICENSE.txt, QUELLTEXTE.txt (Adressen der Quelltexte von Java und von Bibliotheken unter LGPL, MPL, EPL)
rem    ApollonNeu\lizenzen  Lizenztexte der Bibliotheken
rem
rem  Voraussetzung zum Bauen: JDK 25 von Eclipse Temurin, JAVA_HOME zeigt darauf. Node laedt der Maven-Build selbst.
rem  Andere JDK lehnt das Skript ab: Im Paket liegt das Java, mit dem gebaut wird, und lizenzen.md nennt Temurin.
rem ============================================================================
chcp 65001 >nul
setlocal
cd /d "%~dp0.."

set "VERSION=0.1.0"
set "AUSGABE=installer\ausgabe"

rem Module fuer das eingebaute Java. Ausdruecklich genannt, weil Temurin 25 keine jmods mehr mitbringt und jpackage dann
rem nicht mehr selbst alles aufnimmt. Pflicht, weil sonst erst beim Anwender etwas fehlt:
rem   jdk.crypto.mscapi  Zertifikate aus Windows fuer KI und Hochladen (KiZertifikate)
rem   java.net.http      Verbindung zur KI
rem   jdk.localedata     deutsche Wochentage und Monate in Drucksachen
rem   jdk.charsets       Windows-Zeichensaetze in CSV und .mdb
set "PFLICHTMODULE=java.net.http jdk.charsets jdk.crypto.mscapi jdk.localedata"
set "MODULE=java.se,java.net.http,jdk.accessibility,jdk.charsets,jdk.crypto.cryptoki,jdk.crypto.ec,jdk.crypto.mscapi,jdk.jfr,jdk.localedata,jdk.management,jdk.management.agent,jdk.naming.dns,jdk.net,jdk.nio.mapmode,jdk.security.auth,jdk.security.jgss,jdk.unsupported,jdk.xml.dom,jdk.zipfs"

if not defined JAVA_HOME (
    echo JAVA_HOME ist nicht gesetzt. Zum Bauen wird das JDK 25 von Eclipse Temurin gebraucht, JAVA_HOME bitte darauf setzen.
    exit /b 1
)
set "JDK=%JAVA_HOME%"
if "%JDK:~-1%"=="\" set "JDK=%JDK:~0,-1%"
set "JPACKAGE=%JDK%\bin\jpackage.exe"
if not exist "%JPACKAGE%" (
    echo In "%JDK%" liegt kein JDK mit jpackage. Zum Bauen wird das JDK 25 von Eclipse Temurin gebraucht.
    exit /b 1
)
findstr /b /c:"IMPLEMENTOR=\"Eclipse Adoptium\"" "%JDK%\release" >nul 2>&1 && findstr /b /r /c:"JAVA_VERSION=\"25[.\"]" "%JDK%\release" >nul 2>&1
if errorlevel 1 (
    echo "%JDK%" ist nicht das JDK 25 von Eclipse Temurin. Gefunden:
    findstr /b "IMPLEMENTOR= JAVA_VERSION=" "%JDK%\release"
    echo Bitte JAVA_HOME auf Temurin 25 setzen. Das Paket enthaelt dieses Java, und dessen Lizenz muss zu lizenzen.md passen.
    exit /b 1
)

rem Die Adresse des Quelltextes gilt nur fuer genau diese Version von Java
set "JAVA_GENAU="
for /f "tokens=2 delims==" %%V in ('findstr /b "SEMANTIC_VERSION=" "%JDK%\release"') do set "JAVA_GENAU=%%~V"
findstr /e /c:"Temurin) %JAVA_GENAU%" "installer\vorlage\QUELLTEXTE.txt" >nul
if errorlevel 1 (
    echo Gebaut wuerde mit Temurin %JAVA_GENAU%, installer\vorlage\QUELLTEXTE.txt nennt eine andere Version.
    echo Bitte dort Version und Adressen von Java anpassen und die Adressen aufrufen.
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
    --add-modules "%MODULE%" ^
    --jlink-options "--strip-debug --no-header-files --no-man-pages" ^
    --dest "%AUSGABE%\paket"
if errorlevel 1 (
    echo jpackage ist fehlgeschlagen.
    exit /b 1
)
for %%M in (%PFLICHTMODULE%) do (
    findstr /r /c:"MODULES=.*[ \"]%%M[ \"]" "%AUSGABE%\paket\ApollonNeu\runtime\release" >nul
    if errorlevel 1 (
        echo Im eingebauten Java fehlt das Modul %%M.
        exit /b 1
    )
)
rem Lizenztexte von Java, muessen mitgeliefert werden
if not exist "%AUSGABE%\paket\ApollonNeu\runtime\legal\java.base\LICENSE" (
    echo Im eingebauten Java fehlt der Ordner legal mit den Lizenztexten.
    exit /b 1
)

copy /y "installer\vorlage\installieren.cmd" "%AUSGABE%\paket\" >nul
copy /y "installer\vorlage\deinstallieren.cmd" "%AUSGABE%\paket\" >nul
copy /y "installer\vorlage\LIESMICH.txt" "%AUSGABE%\paket\" >nul
copy /y "installer\vorlage\QUELLTEXTE.txt" "%AUSGABE%\paket\" >nul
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
