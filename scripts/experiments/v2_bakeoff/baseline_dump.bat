@echo off
rem Baseline (contender 1) on Windows, no Git Bash needed: compiles the shipped engine and reads the exam with it.
rem   baseline_dump.bat CASES.tsv BOOK.tsv OUT.tsv [--java PATH] [--kotlin-lib DIR]      (run_all.bat calls the same launcher by itself)
rem   baseline_dump.bat check                                                            (only looks for Java 17+ and the Gradle lib folder)
cd /d "%~dp0"
set PYTHONUTF8=1
if exist .venv\Scripts\python.exe (set PY=.venv\Scripts\python.exe) else (set PY=python)
if /i "%~1"=="check" (
  "%PY%" -X utf8 -I ..\..\shared_harness\run_win.py check %2 %3 %4 %5
) else (
  "%PY%" -X utf8 -I ..\..\shared_harness\run_win.py baseline %*
)
