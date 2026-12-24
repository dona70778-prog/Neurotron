@echo off
setlocal
cd /d "%~dp0"
if "%~1"=="" (
 if not exist modello.gguf (echo Trascina un file GGUF su questo comando oppure copia modello.gguf in questa cartella. & pause & exit /b 1)
 llama-server.exe -m modello.gguf --host 127.0.0.1 --port 18081 --alias neurotron -c 16384 -t 4 -tb 4 --jinja --no-webui
) else (
 llama-server.exe -m "%~1" --host 127.0.0.1 --port 18081 --alias neurotron -c 16384 -t 4 -tb 4 --jinja --no-webui
)
pause
