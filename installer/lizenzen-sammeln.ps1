# Sammelt die Lizenztexte und Hinweise aller mitgelieferten Bibliotheken aus apollon-neu.jar.
#
# Aufruf: lizenzen-sammeln.ps1 -Jar <apollon-neu.jar> -Ziel <Ordner>
#
# Kopiert wird, was in den Bibliotheken selbst steckt. Bringt eine keinen Text mit, kommt er aus dem Ordner lizenztexte,
# dort liegt er unverändert aus dem Quellprojekt (Herkunft in HERKUNFT.txt). Fehlt er auch dort, bricht das Skript ab.
param([Parameter(Mandatory)][string]$Jar, [Parameter(Mandatory)][string]$Ziel)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression, System.IO.Compression.FileSystem

$NAME = '(licen[sc]e|notice|copying|copyright|authors)|(^|[^a-z])(l?gpl|mpl|epl|edl|ofl|bsd)([^a-z]|$)'
$KEIN_TEXT = '\.(class|java|xsb|properties|ttf)$'
$GEHOLT = Join-Path $PSScriptRoot 'lizenztexte'

function Copy-Eintrag($Eintrag, [string]$Datei) {
    New-Item -ItemType Directory -Force (Split-Path $Datei) | Out-Null
    [IO.Compression.ZipFileExtensions]::ExtractToFile($Eintrag, $Datei, $true)
}

$Jar = (Resolve-Path $Jar).Path
$Ziel = [IO.Path]::GetFullPath($Ziel)
$mit = @(); $ohne = @(); $eigene = 0
$aussen = [IO.Compression.ZipFile]::OpenRead($Jar)
try {
    foreach ($bibliothek in ($aussen.Entries | Where-Object { $_.FullName -match '^BOOT-INF/lib/.+\.jar$' } | Sort-Object Name)) {
        $speicher = New-Object IO.MemoryStream
        $strom = $bibliothek.Open()
        try { $strom.CopyTo($speicher) } finally { $strom.Dispose() }
        $innen = New-Object IO.Compression.ZipArchive($speicher)
        try {
            if ($bibliothek.Name -like 'apollon-web-*') {
                # Oberfläche: Apollon selbst, Angular und RxJS, Flaggen, Liste aller Lizenzen
                $quellen = @{ 'static/anleitung/LICENSE' = 'Apollon Neu\LICENSE.txt'; 'static/anleitung/lizenzen.md' = 'lizenzen.md'
                    'static/3rdpartylicenses.txt' = 'Oberfläche\3rdpartylicenses.txt'; 'static/flaggen/LIZENZ.txt' = 'Flaggen\LIZENZ.txt' }
                foreach ($q in $quellen.Keys) {
                    $eintrag = $innen.GetEntry($q)
                    if ($null -eq $eintrag) { throw "In $($bibliothek.Name) fehlt $q." }
                    Copy-Eintrag $eintrag (Join-Path $Ziel $quellen[$q])
                    $eigene++
                }
                continue
            }
            if ($bibliothek.Name -like 'apollon-*') { continue }
            $texte = @($innen.Entries | Where-Object { $_.Name -and $_.Name -notmatch $KEIN_TEXT -and
                    ($_.Name -match $NAME -or $_.FullName -match '^META-INF/licen[sc]es?/') })
            if ($texte.Count -eq 0) {
                $kurz = [IO.Path]::GetFileNameWithoutExtension($bibliothek.Name)
                $ordner = Join-Path $GEHOLT $kurz
                if (-not (Test-Path $ordner)) { throw "$kurz bringt keinen Lizenztext mit, und in installer\lizenztexte fehlt er auch." }
                foreach ($d in Get-ChildItem $ordner -File) {
                    $datei = Join-Path $Ziel ("Bibliotheken\$kurz\" + $d.Name)
                    if (-not $d.Extension) { $datei += '.txt' }
                    New-Item -ItemType Directory -Force (Split-Path $datei) | Out-Null
                    Copy-Item $d.FullName $datei -Force
                }
                $ohne += $bibliothek.Name
                continue
            }
            foreach ($t in $texte) {
                $pfad = ($t.FullName -replace '^META-INF/', '') -replace '/', '\'
                if ($pfad -match '(^|\\)\.\.(\\|$)') { throw "Ungültiger Pfad $($t.FullName)" }
                if (-not [IO.Path]::GetExtension($pfad)) { $pfad += '.txt' }
                Copy-Eintrag $t (Join-Path $Ziel ('Bibliotheken\' + [IO.Path]::GetFileNameWithoutExtension($bibliothek.Name) + '\' + $pfad))
            }
            $mit += $bibliothek.Name
        } finally { $innen.Dispose() }
    }
} finally { $aussen.Dispose() }
if ($eigene -ne 4 -or $mit.Count -eq 0) { throw 'In apollon-neu.jar wurden keine Lizenztexte gefunden.' }

Copy-Item (Join-Path $GEHOLT 'HERKUNFT.txt') (Join-Path $Ziel 'HERKUNFT.txt') -Force
Copy-Item (Join-Path $PSScriptRoot 'vorlage\QUELLTEXTE.txt') (Join-Path $Ziel 'QUELLTEXTE.txt') -Force

$zeilen = @('Lizenzen in Apollon Neu', '=======================', '',
    'Apollon Neu selbst steht unter MIT-0 (Ordner "Apollon Neu").',
    'Bibliotheken, Schriften und andere fremde Teile behalten ihre eigenen Lizenzen.',
    'Welche Lizenz jede Bibliothek angibt, steht in lizenzen.md.', '',
    'Oberfläche      Angular, RxJS, tslib', 'Flaggen         flag-icons', 'Bibliotheken    je Bibliothek die Lizenztexte',
    'Schrift         Liberation Sans, Text unter Bibliotheken im Ordner openpdf-fonts-extra',
    'Java            Texte im Programmordner unter runtime\legal',
    'Quelltexte      Adressen in QUELLTEXTE.txt', '',
    "Bibliotheken mit eigenem Text: $($mit.Count)", '', "Text aus dem Quellprojekt geholt (Herkunft in HERKUNFT.txt): $($ohne.Count)") + ($ohne | ForEach-Object { "  $_" })
[IO.File]::WriteAllLines((Join-Path $Ziel 'UEBERSICHT.txt'), [string[]]$zeilen, (New-Object Text.UTF8Encoding($true)))
Write-Host "Lizenztexte: $($mit.Count) Bibliotheken mit Text, $($ohne.Count) aus dem Quellprojekt ergänzt."
