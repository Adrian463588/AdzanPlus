; AdzanNotif Desktop NSIS Installer Script (Windows)
Unicode True
!include "MUI2.nsh"
!include "LogicLib.nsh"
!include "StrFunc.nsh"
${StrStr}

!ifndef APP_NAME
  !define APP_NAME "AdzanNotif Desktop"
!endif
!ifndef APP_VERSION
  !define APP_VERSION "2.3.2"
!endif
!ifndef SOURCE_DIR
  !define SOURCE_DIR "..\..\build\compose\binaries\main\app\AdzanNotif Desktop"
!endif
!ifndef OUT_FILE
  !define OUT_FILE "..\..\build\compose\binaries\main\nsis\AdzanNotif-Desktop-${APP_VERSION}-setup.exe"
!endif
!ifndef ICON_FILE
  !define ICON_FILE "..\..\src\main\resources\icons\app_icon.ico"
!endif

Name "${APP_NAME} ${APP_VERSION}"
OutFile "${OUT_FILE}"
InstallDir "$LOCALAPPDATA\Programs\${APP_NAME}"
InstallDirRegKey HKCU "Software\AdzanNotifDesktop" "InstallDir"
RequestExecutionLevel user
SetCompressor /SOLID lzma

!define MUI_ICON "${ICON_FILE}"
!define MUI_UNICON "${ICON_FILE}"
!define MUI_ABORTWARNING
!define MUI_FINISHPAGE_RUN "$INSTDIR\AdzanNotif Desktop.exe"
!define MUI_FINISHPAGE_RUN_TEXT "Launch ${APP_NAME}"

!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH

!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES

!insertmacro MUI_LANGUAGE "English"

Function .onInit
  ; Never default an install over a Gradle build output or repository root working tree.
  ${StrStr} $0 "$INSTDIR" "\build\compose\"
  ${If} $0 != ""
  ${OrIf} ${FileExists} "$INSTDIR\..\settings.gradle.kts"
    StrCpy $INSTDIR "$LOCALAPPDATA\Programs\${APP_NAME}"
  ${EndIf}
FunctionEnd

Section "Install"
  ; Release any file locks held by a background tray instance before replacing binaries and .cfg.
  nsExec::ExecToStack 'taskkill /F /IM "AdzanNotif Desktop.exe"'
  Pop $0
  Pop $1
  Sleep 300

  SetOutPath "$INSTDIR"
  SetOverwrite on
  RMDir /r "$INSTDIR\app"
  RMDir /r "$INSTDIR\runtime"
  File /r "${SOURCE_DIR}\*.*"
  File "/oname=AdzanNotif Desktop.ico" "${ICON_FILE}"

  WriteUninstaller "$INSTDIR\Uninstall.exe"

  ; Remove legacy/duplicate shortcuts before creating icon-backed Start Menu and Desktop shortcuts.
  Delete "$SMPROGRAMS\${APP_NAME}.lnk"
  Delete "$SMPROGRAMS\AdzanNotif\${APP_NAME}.lnk"
  Delete "$DESKTOP\${APP_NAME}.lnk"

  SetOutPath "$INSTDIR"
  CreateDirectory "$SMPROGRAMS\AdzanNotif"
  CreateShortCut "$SMPROGRAMS\AdzanNotif\${APP_NAME}.lnk" "$INSTDIR\AdzanNotif Desktop.exe" "" "$INSTDIR\AdzanNotif Desktop.ico" 0
  CreateShortCut "$SMPROGRAMS\AdzanNotif\Uninstall ${APP_NAME}.lnk" "$INSTDIR\Uninstall.exe" "" "$INSTDIR\AdzanNotif Desktop.ico" 0
  CreateShortCut "$DESKTOP\${APP_NAME}.lnk" "$INSTDIR\AdzanNotif Desktop.exe" "" "$INSTDIR\AdzanNotif Desktop.ico" 0

  WriteRegStr HKCU "Software\AdzanNotifDesktop" "InstallDir" "$INSTDIR"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\AdzanNotifDesktop" "DisplayName" "${APP_NAME}"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\AdzanNotifDesktop" "DisplayVersion" "${APP_VERSION}"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\AdzanNotifDesktop" "Publisher" "AdzanNotif"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\AdzanNotifDesktop" "InstallLocation" "$INSTDIR"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\AdzanNotifDesktop" "DisplayIcon" "$INSTDIR\AdzanNotif Desktop.ico"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\AdzanNotifDesktop" "UninstallString" "$\"$INSTDIR\Uninstall.exe$\""
  WriteRegDWORD HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\AdzanNotifDesktop" "NoModify" 1
  WriteRegDWORD HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\AdzanNotifDesktop" "NoRepair" 1

  ; Notify Windows Shell so Explorer, Desktop, and Start Menu display the updated icons immediately.
  System::Call 'shell32::SHChangeNotify(i 0x08000000, i 0, i 0, i 0)'
SectionEnd

Section "Uninstall"
  nsExec::ExecToStack 'taskkill /F /IM "AdzanNotif Desktop.exe"'
  Pop $0
  Pop $1
  Sleep 300

  Delete "$DESKTOP\${APP_NAME}.lnk"
  Delete "$SMPROGRAMS\${APP_NAME}.lnk"
  Delete "$SMPROGRAMS\AdzanNotif\${APP_NAME}.lnk"
  Delete "$SMPROGRAMS\AdzanNotif\Uninstall ${APP_NAME}.lnk"
  RMDir "$SMPROGRAMS\AdzanNotif"

  RMDir /r "$INSTDIR\app"
  RMDir /r "$INSTDIR\runtime"
  Delete "$INSTDIR\AdzanNotif Desktop.exe"
  Delete "$INSTDIR\AdzanNotif Desktop.ico"
  Delete "$INSTDIR\Uninstall.exe"
  RMDir "$INSTDIR"

  DeleteRegKey HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\AdzanNotifDesktop"
  DeleteRegKey HKCU "Software\AdzanNotifDesktop"

  System::Call 'shell32::SHChangeNotify(i 0x08000000, i 0, i 0, i 0)'
SectionEnd
