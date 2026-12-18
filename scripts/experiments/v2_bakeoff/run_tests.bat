@echo off
rem Unit tests of the pack (invented data only, no model, no network).
cd /d "%~dp0"
set PYTHONUTF8=1
.venv\Scripts\python.exe -m unittest discover -s . -p "test_*.py"
