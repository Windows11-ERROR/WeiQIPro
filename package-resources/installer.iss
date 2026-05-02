

#define AppName "{{APP_NAME}}"
#define AppVersion "{{APP_VERSION}}"
#define AppVendor "{{APP_VENDOR}}"
#define ExeName "{{EXE_NAME}}"
#define SourceDir "{{SOURCE_DIR}}"
#define OutputDir "{{OUTPUT_DIR}}"
#define IconPath "{{ICON_PATH}}"
#define MainModule "{{MAIN_MODULE}}"
#define JarFile "{{JAR_FILE}}"

[Setup]
AppName={#AppName}
AppVersion={#AppVersion}
AppVerName={#AppName} {#AppVersion}
AppPublisher={#AppVendor}
DefaultDirName={autopf}\{#AppName}
DefaultGroupName={#AppName}
AllowNoIcons=yes
; 安装目录选择（允许用户自定义）
AlwaysShowDirOnReadyPage=yes
DirExistsWarning=no
; 输出设置
OutputBaseFilename={#ExeName}
OutputDir={#OutputDir}
SetupIconFile={#IconPath}
; 安装程序外观
WizardStyle=modern
Compression=lzma2/ultra64
SolidCompression=yes
LZMAUseSeparateProcess=yes
PrivilegesRequired=lowest
ArchitecturesAllowed=x64
ArchitecturesInstallIn64BitMode=x64
UninstallDisplayIcon={app}\jre\bin\javaw.exe
VersionInfoCompany={#AppVendor}
VersionInfoDescription={#AppName} Installer
VersionInfoVersion={#AppVersion}

[Languages]
Name: "chinesesimplified"; MessagesFile: "compiler:Languages\ChineseSimplified.isl"
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"; Flags: checkedonce

[Dirs]
Name: "{app}\jre"; Flags: uninsneveruninstall

[Files]
; 运行时镜像 (jlink 生成的)
Source: "{#SourceDir}\app\bin\*"; DestDir: "{app}\jre\bin"; Flags: ignoreversion recursesubdirs createallsubdirs; Permissions: everyone-modify
Source: "{#SourceDir}\app\lib\*"; DestDir: "{app}\jre\lib"; Flags: ignoreversion recursesubdirs createallsubdirs; Permissions: everyone-modify
Source: "{#SourceDir}\app\conf\*"; DestDir: "{app}\jre\conf"; Flags: ignoreversion recursesubdirs createallsubdirs; Permissions: everyone-modify
Source: "{#SourceDir}\app\legal\*"; DestDir: "{app}\jre\legal"; Flags: ignoreversion recursesubdirs createallsubdirs
; 应用 JAR
Source: "{#JarFile}"; DestDir: "{app}"; Flags: ignoreversion

[Icons]
; 开始菜单快捷方式 (直接调用 javaw.exe，无黑窗口)
Name: "{group}\{#AppName}"; Filename: "{app}\jre\bin\javaw.exe"; Parameters: "-m {#MainModule}"; WorkingDir: "{app}"; IconFilename: "{#IconPath}"
Name: "{group}\卸载{#AppName}"; Filename: "{uninstallexe}"
; 桌面快捷方式 (通过 Tasks 选择)
Name: "{autodesktop}\{#AppName}"; Filename: "{app}\jre\bin\javaw.exe"; Parameters: "-m {#MainModule}"; WorkingDir: "{app}"; IconFilename: "{#IconPath}"; Tasks: desktopicon

[InstallDelete]
Type: filesandordirs; Name: "{app}\_jvm"
