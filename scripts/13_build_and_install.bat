@echo off
rem Build and install ANTTUBE ONE only (no tests).
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
if exist test\INSTALL_DONE.txt del test\INSTALL_DONE.txt
call "%~dp01_build.bat"
if errorlevel 1 (echo BUILD FAILED> test\INSTALL_DONE.txt & exit /b 1)
"%ADB%" connect %TV% >nul 2>&1
"%ADB%" -s %TV% install -r release\AntTubeOne-2.4.apk > test\INSTALL_DONE.txt 2>&1
"%ADB%" -s %TV% shell am start -n %PK%/.AppSwitcherActivity >nul 2>&1
timeout /t 4 /nobreak >nul
"%ADB%" -s %TV% exec-out screencap -p > test\sw_final.png
"%ADB%" -s %TV% shell input keyevent 4
