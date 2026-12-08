@echo off
rem Installs ONLY dk.anttube.one as a normal app. No other app, data, launcher or setting is touched.
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
if not exist test mkdir test
set LOG=%cd%\test\test_log.txt
set S="%ADB%" -s %TV%
echo === %DATE% %TIME% === > "%LOG%"
"%ADB%" connect %TV% >> "%LOG%" 2>&1
%S% shell getprop ro.product.model >> "%LOG%"
%S% shell getprop ro.build.version.release >> "%LOG%"
%S% shell getprop ro.product.cpu.abi >> "%LOG%"
%S% install -r release\AntTubeOne-2.4.apk >> "%LOG%" 2>&1
%S% logcat -c
echo --- cold start >> "%LOG%"
%S% shell am force-stop %PK%
%S% shell am start -W -n %PK%/.MainActivity --es theme original >> "%LOG%" 2>&1
timeout /t 4 /nobreak >nul
for %%T in (original blade play cinema signal glass) do (
  echo --- theme %%T >> "%LOG%"
  %S% shell am start -n %PK%/.MainActivity --es theme %%T >nul 2>&1
  timeout /t 3 /nobreak >nul
  %S% exec-out screencap -p > test\theme_%%T.png
  %S% shell dumpsys gfxinfo %PK% reset >nul
  %S% shell input keyevent 22
  %S% shell input keyevent 22
  %S% shell input keyevent 22
  %S% shell input keyevent 20
  %S% shell input keyevent 21
  %S% shell input keyevent 19
  timeout /t 1 /nobreak >nul
  %S% exec-out screencap -p > test\theme_%%T_nav.png
  %S% shell dumpsys gfxinfo %PK% | findstr /i "Total.frames Janky.frames: 50th.percentile 90th.percentile" >> "%LOG%"
  %S% shell dumpsys meminfo %PK% | findstr /i /c:"TOTAL PSS" /c:"TOTAL:" >> "%LOG%"
)
echo --- control center >> "%LOG%"
%S% shell input keyevent 82
timeout /t 2 /nobreak >nul
%S% shell input keyevent 21
%S% shell input keyevent 21
timeout /t 1 /nobreak >nul
%S% exec-out screencap -p > test\theme_picker.png
%S% shell input keyevent 4
%S% shell am start -n %PK%/.MainActivity --es open cc --es section system >nul 2>&1
timeout /t 2 /nobreak >nul
%S% exec-out screencap -p > test\control_center.png
%S% shell input keyevent 22
%S% shell input keyevent 20
%S% shell input keyevent 20
timeout /t 1 /nobreak >nul
%S% exec-out screencap -p > test\control_center_nav.png
%S% shell input keyevent 4
%S% shell input keyevent 4
echo --- warm start >> "%LOG%"
%S% shell input keyevent 3
timeout /t 2 /nobreak >nul
%S% shell am start -W -n %PK%/.MainActivity >> "%LOG%" 2>&1
timeout /t 2 /nobreak >nul
echo --- ANTTUBE_PERF >> "%LOG%"
%S% logcat -d -s ANTTUBE_PERF >> "%LOG%"
echo --- crash >> "%LOG%"
%S% logcat -d -b crash -t 80 >> "%LOG%"
%S% shell pidof %PK% >> "%LOG%"
echo === BITTI === >> "%LOG%"
