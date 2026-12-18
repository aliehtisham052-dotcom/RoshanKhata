@echo off
rem Step 4: the whole bake-off in one command. Offline: nothing is sent anywhere. Example: run_all.bat --exam C:\v2exam\exam.tsv
cd /d "%~dp0"
set HF_HUB_OFFLINE=1
set TRANSFORMERS_OFFLINE=1
set HF_HUB_DISABLE_TELEMETRY=1
set DO_NOT_TRACK=1
set PYTHONUTF8=1
.venv\Scripts\python.exe -X utf8 -I run_all.py %*
