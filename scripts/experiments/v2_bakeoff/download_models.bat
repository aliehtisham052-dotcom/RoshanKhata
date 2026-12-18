@echo off
rem Step 2 (needs internet): fetches ONE model set; it prints the exact URLs first and waits for your yes. Example: download_models.bat distilbert
cd /d "%~dp0"
set PYTHONUTF8=1
.venv\Scripts\python.exe -X utf8 -I download_models.py %*
