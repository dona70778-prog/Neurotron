@echo off
setlocal
set "ADB=adb.exe"
if exist "%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" set "ADB=%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe"
"%ADB%" reverse tcp:18761 tcp:18761
if errorlevel 1 (echo Verifica ADB e il debug USB sul telefono. & pause & exit /b 1)
echo Collegamento attivo. Premi un tasto per scollegare.
pause >nul
"%ADB%" reverse --remove tcp:18761
