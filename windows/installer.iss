#define MyAppName "Block Blazer 2D"
#define MyAppVersion "1.0.0"
#define MyAppExeName "BlockBlazer.exe"

[Setup]
AppId={{B48C17F3-3F2A-4D8F-8A41-91F5D64F1024}
AppName={#MyAppName}
AppVersion={#MyAppVersion}
DefaultDirName={autopf}\Block Blazer 2D
DefaultGroupName={#MyAppName}
AllowNoIcons=yes
OutputDir=out
OutputBaseFilename=BlockBlazer-Setup-win-x64
SetupIconFile=BlockBlazer.Win\app.ico
Compression=lzma2
SolidCompression=yes
WizardStyle=modern
PrivilegesRequired=lowest

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

[Files]
Source: "publish\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{group}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"
Name: "{autodesktop}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"; Tasks: desktopicon

[Run]
Filename: "{app}\{#MyAppExeName}"; Description: "{cm:LaunchProgram,{#StringChange(MyAppName, '&', '&&')}}"; Flags: nowait postinstall skipifsilent
