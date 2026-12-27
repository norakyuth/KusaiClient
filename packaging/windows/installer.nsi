Unicode true
!include "MUI2.nsh"

!define APP "KusaiClient"
!define VERSION "1.0.12"
!define UNINST_KEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\${APP}"

Name "${APP}"
OutFile "KusaiClient-Setup.exe"
InstallDir "$LOCALAPPDATA\Programs\${APP}"
InstallDirRegKey HKCU "Software\${APP}" "InstallDir"
RequestExecutionLevel user
SetCompressor /SOLID lzma
BrandingText "${APP} ${VERSION}"

VIProductVersion "1.0.12.0"
VIAddVersionKey "ProductName" "${APP}"
VIAddVersionKey "FileDescription" "${APP} Setup"
VIAddVersionKey "FileVersion" "${VERSION}"
VIAddVersionKey "ProductVersion" "${VERSION}"
VIAddVersionKey "LegalCopyright" "KusaiClient"

!define MUI_ICON "stage\KusaiClient.ico"
!define MUI_UNICON "stage\KusaiClient.ico"
!define MUI_ABORTWARNING
!define MUI_WELCOMEPAGE_TITLE "Welcome to KusaiClient"
!define MUI_WELCOMEPAGE_TEXT "This will install KusaiClient, your Minecraft client.$\r$\n$\r$\nJava is included, so you do not need to install anything else.$\r$\n$\r$\nClick Next to continue."
!define MUI_FINISHPAGE_RUN "$INSTDIR\runtime\bin\javaw.exe"
!define MUI_FINISHPAGE_RUN_PARAMETERS "-jar $\"$INSTDIR\KusaiClient.jar$\""
!define MUI_FINISHPAGE_RUN_TEXT "Start KusaiClient now"

!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "English"

; Closes KusaiClient (and Minecraft started from it) if it is still running, because Windows
; will not let Setup replace files a running program is using.
!macro CloseKusai UN
Function ${UN}CloseKusai
  StrCpy $0 "$$d='$INSTDIR\runtime\'; $$p = Get-Process | Where-Object { $$_.Path -and $$_.Path.StartsWith($$d, 'OrdinalIgnoreCase') }"
  nsExec::ExecToStack 'powershell.exe -NoProfile -NonInteractive -ExecutionPolicy Bypass -Command "$0; if ($$p) { exit 3 } else { exit 0 }"'
  Pop $1
  Pop $2
  StrCmp $1 "3" 0 done
  MessageBox MB_OKCANCEL|MB_ICONINFORMATION "KusaiClient is still open (maybe Minecraft too).$\r$\n$\r$\nSetup will close it now so it can update. Click OK to continue." IDOK kill
  Abort
  kill:
  nsExec::ExecToStack 'powershell.exe -NoProfile -NonInteractive -ExecutionPolicy Bypass -Command "$0; $$p | Stop-Process -Force; Start-Sleep -Milliseconds 1500"'
  Pop $1
  Pop $2
  done:
FunctionEnd
!macroend
!insertmacro CloseKusai ""
!insertmacro CloseKusai "un."

Section "Install"
  Call CloseKusai
  SetOutPath "$INSTDIR"
  ; replace an older copy cleanly
  RMDir /r "$INSTDIR\runtime"
  File "stage\KusaiClient.jar"
  File "stage\KusaiClient.ico"
  File /r "stage\runtime"
  WriteUninstaller "$INSTDIR\Uninstall.exe"

  CreateDirectory "$SMPROGRAMS\${APP}"
  CreateShortcut "$SMPROGRAMS\${APP}\${APP}.lnk" "$INSTDIR\runtime\bin\javaw.exe" '-jar "$INSTDIR\KusaiClient.jar"' "$INSTDIR\KusaiClient.ico" 0
  CreateShortcut "$SMPROGRAMS\${APP}\Uninstall ${APP}.lnk" "$INSTDIR\Uninstall.exe"
  CreateShortcut "$DESKTOP\${APP}.lnk" "$INSTDIR\runtime\bin\javaw.exe" '-jar "$INSTDIR\KusaiClient.jar"' "$INSTDIR\KusaiClient.ico" 0

  WriteRegStr HKCU "Software\${APP}" "InstallDir" "$INSTDIR"
  WriteRegStr HKCU "${UNINST_KEY}" "DisplayName" "${APP}"
  WriteRegStr HKCU "${UNINST_KEY}" "DisplayVersion" "${VERSION}"
  WriteRegStr HKCU "${UNINST_KEY}" "Publisher" "KusaiClient"
  WriteRegStr HKCU "${UNINST_KEY}" "DisplayIcon" "$INSTDIR\KusaiClient.ico"
  WriteRegStr HKCU "${UNINST_KEY}" "InstallLocation" "$INSTDIR"
  WriteRegStr HKCU "${UNINST_KEY}" "UninstallString" '"$INSTDIR\Uninstall.exe"'
  WriteRegDWORD HKCU "${UNINST_KEY}" "NoModify" 1
  WriteRegDWORD HKCU "${UNINST_KEY}" "NoRepair" 1
SectionEnd

Section "Uninstall"
  Call un.CloseKusai
  Delete "$DESKTOP\${APP}.lnk"
  RMDir /r "$SMPROGRAMS\${APP}"
  RMDir /r "$INSTDIR\runtime"
  Delete "$INSTDIR\KusaiClient.jar"
  Delete "$INSTDIR\KusaiClient.ico"
  Delete "$INSTDIR\Uninstall.exe"
  RMDir "$INSTDIR"
  DeleteRegKey HKCU "${UNINST_KEY}"
  DeleteRegKey HKCU "Software\${APP}"
  ; your worlds, accounts and settings in %APPDATA%\.kusai are kept
SectionEnd
