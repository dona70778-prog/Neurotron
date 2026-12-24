@echo off
setlocal
cd /d "%~dp0"
where uv >nul 2>nul || (echo Installa uv per avviare OpenUltron. & pause & exit /b 1)
set "UV_PROJECT_ENVIRONMENT=%LOCALAPPDATA%\Neurotron\engine02"
uv sync --project originale --frozen --no-install-project --no-dev --extra desktop --extra ultron-desktop --extra browser --python 3.13
if errorlevel 1 (pause & exit /b 1)
"%UV_PROJECT_ENVIRONMENT%\Scripts\python.exe" -B motore.py
pause
