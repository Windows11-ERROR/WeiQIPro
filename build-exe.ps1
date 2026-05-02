#Requires -Version 2.0
<#
.SYNOPSIS    Weiqi Project EXE Build Tool v9 (Inno Setup Edition)
.DESCRIPTION Maven clean package -> jlink -> Inno Setup Windows installer.
             Auto-searches dependencies via PATH/where, shows dialog if missing.
             Compatible with Windows 7 SP1 / PowerShell 2.0+ / .NET 3.5+
.NOTES      Requires JDK 17+, Maven or mvnw, Inno Setup 6 (ISCC.exe)
.EXAMPLE     powershell -ExecutionPolicy Bypass -File build-exe.ps1
#>

$ErrorActionPreference = 'Stop'
$ProjectDir = $PSScriptRoot
if (-not $ProjectDir) { $ProjectDir = Get-Location }
$ProjectDir = [IO.Path]::GetFullPath($ProjectDir)

$PropsFile     = Join-Path -Path $ProjectDir -ChildPath 'package-resources\package.properties'
$IssTemplate   = Join-Path -Path $ProjectDir -ChildPath 'package-resources\installer.iss'
$ResourceDir   = Join-Path -Path $ProjectDir -ChildPath 'package-resources'
$OutputDir     = Join-Path -Path $ProjectDir -ChildPath 'installer-output'
$IcoPath       = Join-Path -Path $ProjectDir -ChildPath 'src\main\resources\image\icon.ico'
$RuntimeImage  = Join-Path -Path $ProjectDir -ChildPath 'target\app'
$TargetJar     = Join-Path -Path $ProjectDir -ChildPath 'target\WeiQi-1.0-SNAPSHOT.jar'

# ═══════════════════════════════════════════════════════════════════════════════
#   UI HELPERS
# ═══════════════════════════════════════════════════════════════════════════════

function Write-Banner {
    param([string]$Title)
    $len = [Math]::Max($Title.Length + 4, 40)
    Write-Host ('=' * $len) -ForegroundColor Cyan
    Write-Host ('  {0}' -f $Title) -ForegroundColor Cyan
    Write-Host ('=' * $len) -ForegroundColor Cyan
}

function Show-MissingToolDialog {
    param(
        [string]$ToolName,
        [string]$Message,
        [string]$DownloadUrl
    )
    $msg = ("{0}`n`n{1}`n`nClick OK to open download page.`nClick Cancel to exit." -f $ToolName, $Message)
    Add-Type -AssemblyName System.Windows.Forms -ErrorAction SilentlyContinue
    $result = [System.Windows.Forms.MessageBox]::Show(
        $msg, ('Weiqi Build - Missing: {0}' -f $ToolName), 'OKCancel', 'Warning'
    )
    if ($result -eq 'OK') {
        $opened = $false
        try { & explorer.exe $DownloadUrl 2>$null; if ($?) { $opened = $true } } catch {}
        if (-not $opened) { try { & cmd /c ('start "" "{0}"' -f $DownloadUrl); $opened = $true } catch {} }
        if (-not $opened) { try { Start-Process $DownloadUrl -ErrorAction Stop; $opened = $true } catch {} }
        if (-not $opened) {
            Write-Host ("  Could not open browser. Please go to: {0}" -f $DownloadUrl) -ForegroundColor Yellow
        }
    }
}

function Resolve-RelativeFromProject {
    param([string]$AbsPath)
    if (-not $AbsPath) { return '' }
    $full = [IO.Path]::GetFullPath($AbsPath)
    if ($full.StartsWith($ProjectDir, [StringComparison]::OrdinalIgnoreCase)) {
        $rel = $full.Substring($ProjectDir.Length).TrimStart('\', '/')
        if ($rel) { return $rel } else { return '.' }
    }
    return $full
}

# ═══════════════════════════════════════════════════════════════════════════════
#   TOOL DETECTION (PATH/where auto-search)
# ═══════════════════════════════════════════════════════════════════════════════

function Find-CommandInPath {
    param([string]$CommandName)
    try {
        $output = cmd /c ("where {0} 2>nul" -f $CommandName) 2>$null
        if ($LASTEXITCODE -eq 0 -and $output) { return ($output | Select-Object -First 1).Trim() }
    } catch {}
    return $null
}

function Find-JdkHome {
    # Strategy 1: local depends/jdk-*/bin/java.exe
    $jdkDirs = Get-ChildItem -Path (Join-Path $ProjectDir 'depends') -Directory -Filter 'jdk-*' -ErrorAction SilentlyContinue
    foreach ($d in $jdkDirs) {
        $javaExe = Join-Path $d.FullName 'bin\java.exe'
        if (Test-Path $javaExe) { return [IO.Path]::GetFullPath($d.FullName) }
    }
    # Strategy 2: PATH search
    foreach ($cmd in @('jpackage', 'java')) {
        $found = Find-CommandInPath -CommandName $cmd
        if ($found) {
            $jdkDir = Split-Path (Split-Path $found -Parent) -Parent
            if ($jdkDir -and (Test-Path (Join-Path $jdkDir 'bin\java.exe'))) { return [IO.Path]::GetFullPath($jdkDir) }
        }
    }
    # Strategy 3: JAVA_HOME env var
    if ($env:JAVA_HOME) {
        $jh = [IO.Path]::GetFullPath($env:JAVA_HOME.TrimEnd('\'))
        if (Test-Path (Join-Path $jh 'bin\java.exe')) { return $jh }
    }
    return $null
}

function Find-InnoSetup {
    <#
    .SYNOPSIS  Locate ISCC.exe: local depends/inno/ first, then PATH/registry.
    #>
    # Strategy 1: local depends/inno/ISCC.exe
    $localIscc = Join-Path $ProjectDir 'depends\inno\ISCC.exe'
    if (Test-Path $localIscc) { return [IO.Path]::GetFullPath((Split-Path $localIscc -Parent)) }

    # Strategy 2: PATH search
    $iscc = Find-CommandInPath -CommandName 'ISCC.exe'
    if ($iscc) {
        $dir = Split-Path $iscc -Parent
        if ($dir) { return [IO.Path]::GetFullPath($dir) }
    }

    # Strategy 3: Default Inno Setup 6 install path
    $regPaths = @(
        "${env:ProgramFiles(x86)}\Inno Setup 6",
        "${env:ProgramFiles}\Inno Setup 6"
    )
    foreach ($rp in $regPaths) {
        $cand = Join-Path $rp 'ISCC.exe'
        if (Test-Path $cand) { return [IO.Path]::GetFullPath($rp) }
    }

    return $null
}

function Find-MavenCmd {
    if (Find-CommandInPath -CommandName 'mvn') { return 'mvn' }
    $wrapper = Join-Path $ProjectDir 'mvnw.cmd'
    if (Test-Path $wrapper) { return ('"{0}"' -f [IO.Path]::GetFullPath($wrapper)) }
    return $null
}

# ═══════════════════════════════════════════════════════════════════════════════
#   PROPERTIES READER
# ═══════════════════════════════════════════════════════════════════════════════

function Read-Properties {
    param([string]$Path)
    $props = @{}
    if (-not (Test-Path $Path)) { return $props }
    try { $raw = [System.IO.File]::ReadAllLines($Path, [System.Text.Encoding]::UTF8) }
    catch { $raw = Get-Content $Path -Encoding Default }
    foreach ($line in $raw) {
        $line = $line.Trim()
        if ($line -and -not $line.StartsWith('#') -and $line -match '^([^=]+)=(.*)$') {
            $props[$Matches[1].Trim()] = $Matches[2].Trim()
        }
    }
    return $props
}

# ═══════════════════════════════════════════════════════════════════════════════
#   MAIN BUILD PIPELINE
# ═══════════════════════════════════════════════════════════════════════════════

Write-Banner -Title 'WeiQiPro - Build Tool'

$cfg = Read-Properties -Path $PropsFile

$AppName     = if ($cfg['app.name'])       { $cfg['app.name'] }       else { 'WeiQiPro' }
$AppVersion  = if ($cfg['app.version'])    { $cfg['app.version'] }    else { '1.0' }
$AppVendor   = if ($cfg['app.maintainer']) { $cfg['app.maintainer'] } else { 'GCTech' }
$ModulePath  = 'cn.gcte.weiqibox.weiqi/cn.gcte.weiqibox.weiqi.Main'

$PkgName   = ('{0}-{1}' -f $AppName, $AppVersion)

Write-Host ''
Write-Host ("  Name:    {0}" -f $AppName)
Write-Host ("  Version: {0}" -f $AppVersion)
Write-Host ("  Package: {0}.exe" -f $PkgName)
Write-Host ''
Write-Host '[1/6] Searching dependencies ...'

# --- JDK (required for jlink) ---
$jdkHome = Find-JdkHome
Write-Host ("  [DEBUG] Find-JdkHome => {0}" -f $jdkHome) -ForegroundColor DarkGray
if (-not $jdkHome) {
    Show-MissingToolDialog `
        -ToolName 'JDK 17+' `
        -Message "JDK 17+ is REQUIRED but not found.`n`nPlease put a JDK 17+ folder as depends\jdk-xxx\ and ensure bin\java.exe exists inside." `
        -DownloadUrl 'https://adoptium.net/temurin/releases/?version=17&os=windows&arch=x64'
    exit 1
}
$env:JAVA_HOME = $jdkHome
$env:PATH = '{0};{1}' -f (Join-Path $jdkHome 'bin'), $env:PATH
Write-Host ("  JDK:     {0}" -f (Resolve-RelativeFromProject -AbsPath $jdkHome)) -ForegroundColor Green

# --- Inno Setup (required) ---
$innoDir = Find-InnoSetup
Write-Host ("  [DEBUG] Find-InnoSetup => {0}" -f $innoDir) -ForegroundColor DarkGray
if (-not $innoDir) {
    Show-MissingToolDialog `
        -ToolName 'Inno Setup 6' `
        -Message "Inno Setup 6 (ISCC.exe) is REQUIRED but not found.`n`nPlease do ONE of the following:`n`n  Option A (recommended): Download Inno Setup 6 and copy its entire contents to depends\inno\`n`n  Option B: Install Inno Setup 6 normally so ISCC.exe is on PATH`n`nFor offline builds, use Option A." `
        -DownloadUrl 'https://jrsoftware.org/isdl.php'
    exit 1
}
Write-Host ("  Inno:    {0}" -f (Resolve-RelativeFromProject -AbsPath $innoDir)) -ForegroundColor Green

# --- Maven (required) ---
$mvnCmd = Find-MavenCmd
Write-Host ("  [DEBUG] Find-MavenCmd=> {0}" -f $mvnCmd) -ForegroundColor DarkGray
if (-not $mvnCmd) {
    Show-MissingToolDialog `
        -ToolName 'Maven' `
        -Message "Maven is required but not found." `
        -DownloadUrl 'https://maven.apache.org/download.cgi'
    exit 1
}
$mavenLabel = if ($mvnCmd -match 'mvnw') { 'mvnw (local)' } else { 'system PATH' }
Write-Host ("  Maven:   {0}" -f $mavenLabel) -ForegroundColor Green
Write-Host ''

Push-Location $ProjectDir

# --- Mirror settings for Chinese network ---
$MavenSettingsXml = Join-Path ([System.IO.Path]::GetTempPath()) 'weiqi-build-settings.xml'
@'
<?xml version="1.0" encoding="UTF-8"?>
<settings>
  <mirrors>
    <mirror>
      <id>aliyunmaven</id>
      <mirrorOf>*</mirrorOf>
      <name>Aliyun Public</name>
      <url>https://maven.aliyun.com/repository/public</url>
    </mirror>
  </mirrors>
</settings>
'@ | Set-Content -Path $MavenSettingsXml -Encoding UTF8
$mvnSettingsArg = (' -s "{0}"' -f $MavenSettingsXml)

Write-Host '[2/6] Maven compile & package ...'
try {
    & cmd /c ('{0}{1} clean package -DskipTests' -f $mvnCmd, $mvnSettingsArg) | ForEach-Object { Write-Host ('  {0}' -f $_) }
    if ($LASTEXITCODE -ne 0) { throw 'BUILD_FAILED' }
} catch {
    Write-Host '  [ERROR] Compile failed' -ForegroundColor Red
    Pop-Location; Read-Host '  Press Enter to exit'; exit 1
}
Write-Host '  Done.'

Write-Host ''; Write-Host '[3/6] jlink runtime image ...'
try {
    & cmd /c ('{0}{1} javafx:jlink' -f $mvnCmd, $mvnSettingsArg) | ForEach-Object { Write-Host ('  {0}' -f $_) }
    if ($LASTEXITCODE -ne 0) { throw 'JLINK_FAILED' }
} catch {
    Write-Host '  [ERROR] jlink failed' -ForegroundColor Red
    Pop-Location; Read-Host '  Press Enter to exit'; exit 1
}
Write-Host '  Runtime created: target\app'

Write-Host ''; Write-Host '[4/6] Verify build outputs ...'

# Check required files exist
$errs = @()
if (-not (Test-Path $TargetJar))       { $errs += "Missing JAR: $TargetJar" }
if (-not (Test-Path $IcoPath))         { $errs += "Missing icon: $IcoPath" }
if (-not (Test-Path $RuntimeImage))    { $errs += "Missing runtime: $RuntimeImage" }
if (-not (Test-Path $IssTemplate))     { $errs += "Missing template: $IssTemplate" }

if ($errs.Count -gt 0) {
    foreach ($e in $errs) { Write-Host ("  [ERROR] {0}" -f $e) -ForegroundColor Red }
    Pop-Location; Read-Host '  Press Enter to exit'; exit 1
}
Write-Host '  All outputs verified OK.' -ForegroundColor Green

Write-Host ''; Write-Host '[5/6] Generate Inno Setup script ...'

# Ensure output dir
$absOutputDir = [IO.Path]::GetFullPath($OutputDir)
if (-not (Test-Path $absOutputDir)) { New-Item -ItemType Directory -Path $absOutputDir -Force | Out-Null }

# Read template
$issContent = [System.IO.File]::ReadAllText($IssTemplate, [System.Text.Encoding]::UTF8)

# Replace placeholders with actual values
$replacements = @{
    '{{APP_NAME}}'    = $AppName
    '{{APP_VERSION}}' = $AppVersion
    '{{APP_VENDOR}}'  = $AppVendor
    '{{EXE_NAME}}'    = $PkgName
    '{{SOURCE_DIR}}'  = Join-Path $ProjectDir 'target'
    '{{OUTPUT_DIR}}'  = $absOutputDir
    '{{ICON_PATH}}'   = [IO.Path]::GetFullPath($IcoPath)
    '{{MAIN_MODULE}}' = $ModulePath
    '{{JAR_FILE}}'    = [IO.Path]::GetFullPath($TargetJar)
}
foreach ($key in $replacements.Keys) {
    $issContent = $issContent.Replace($key, $replacements[$key])
}

# Fix icon line that has extra closing brace issue
$issContent = $issContent.Replace('启动围棋.bat};', '启动围棋.bat";')

# Write generated .iss to temp
$tempBase = [System.IO.Path]::GetTempPath()
$generatedIss = Join-Path $tempBase 'weiqi-installer.iss'
[System.IO.File]::WriteAllText($generatedIss, $issContent, (New-Object System.Text.UTF8Encoding $false))
Write-Host ('  Script: {0}' -f $generatedIss) -ForegroundColor DarkGray

Write-Host ''; Write-Host '[6/6] Running Inno Setup compiler ...'

$isccExe = Join-Path $innoDir 'ISCC.exe'
try {
    & cmd /c ('"{0}" "{1}"' -f $isccExe, $generatedIss) | ForEach-Object { Write-Host ('  {0}' -f $_) }
    if ($LASTEXITCODE -ne 0) { throw 'INNO_FAILED' }
} catch {
    Write-Host '  [ERROR] Inno Setup compilation failed' -ForegroundColor Red
    Write-Host '  Generated .iss preserved for debugging:' -ForegroundColor Yellow
    Write-Host ('    {0}' -f $generatedIss) -ForegroundColor Yellow
    Pop-Location; Read-Host '  Press Enter to exit'; exit 1
}

Pop-Location

# Cleanup temp .iss
if (Test-Path $generatedIss) { Remove-Item $generatedIss -Force -ErrorAction SilentlyContinue }

# Show result
$installer = Get-ChildItem -Path $OutputDir -Filter ('{0}*.exe' -f $PkgName) -ErrorAction SilentlyContinue |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1

Write-Host ''
Write-Banner -Title 'BUILD SUCCESS'
if ($installer) {
    Write-Host ('  File: {0}' -f $installer.Name)
    Write-Host ('  Size: {0} MB' -f [Math]::Round($installer.Length / 1MB, 2))
    Write-Host ('  Path: {0}' -f $installer.FullName)
}
Write-Host ('=' * 40)
Read-Host '  Press Enter to exit'
