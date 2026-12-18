@echo off
rem Step 1 (needs internet, pip only): makes a private Python room (.venv) inside this folder and installs the packages.
cd /d "%~dp0"
python --version || (echo Python nahi mila. Pehle Python 3.12 install karein. & exit /b 1)
if not exist .venv python -m venv .venv
.venv\Scripts\python.exe -m pip install --upgrade pip
.venv\Scripts\python.exe -m pip install -r requirements.txt || (echo PACKAGES INSTALL NAHI HUE & exit /b 1)
.venv\Scripts\python.exe -m pip install -r requirements-llama.txt || echo [llama-cpp-python wheel nahi mila: koi baat nahi, route B (llama-server) use hoga, README dekhein]
echo Setup khatam.
