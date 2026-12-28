; Inno Setup 6. The app updates itself by running a newer installer with /SILENT /CLOSEAPPLICATIONS /RELAUNCH
[Setup]
AppId={{6E0C4B1D-5C0F-4B8B-9A55-6F3B0A1E7D42}
AppName=SmartTube Desktop
AppVersion={#AppVersion}
VersionInfoVersion={#Number}
AppPublisher=SmartTube Desktop
AppPublisherURL=https://github.com/HomelabEngineer/SmartTubeTouch
DefaultDirName={localappdata}\Programs\SmartTube Desktop
; For this user only, so updates need no administrator
PrivilegesRequired=lowest
DisableProgramGroupPage=yes
DisableDirPage=auto
UninstallDisplayIcon={app}\SmartTube Desktop.exe
SetupIconFile=icon.ico
OutputDir={#Out}
OutputBaseFilename=SmartTubeDesktop_{#AppVersion}_windows-setup
Compression=lzma2/normal
SolidCompression=yes
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
WizardStyle=modern
CloseApplications=force

[InstallDelete]
; Nothing from the previous version may stay
Type: filesandordirs; Name: "{app}\app"
Type: filesandordirs; Name: "{app}\runtime"
Type: filesandordirs; Name: "{app}\tools"

[Files]
Source: "{#Source}\*"; DestDir: "{app}"; Flags: recursesubdirs createallsubdirs ignoreversion

[Tasks]
Name: desktopicon; Description: "Create a desktop shortcut"

[Icons]
Name: "{autoprograms}\SmartTube Desktop"; Filename: "{app}\SmartTube Desktop.exe"
Name: "{autodesktop}\SmartTube Desktop"; Filename: "{app}\SmartTube Desktop.exe"; Tasks: desktopicon

[Run]
Filename: "{app}\SmartTube Desktop.exe"; Description: "Start SmartTube Desktop"; Flags: nowait postinstall skipifsilent
Filename: "{app}\SmartTube Desktop.exe"; Flags: nowait; Check: IsRelaunch

[Code]
function IsRelaunch: Boolean;
var
  I: Integer;
begin
  Result := False;
  for I := 1 to ParamCount do
    if CompareText(ParamStr(I), '/RELAUNCH') = 0 then
      Result := True;
end;
