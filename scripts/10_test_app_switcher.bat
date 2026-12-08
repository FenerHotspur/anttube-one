@echo off
rem Build v2.4 and test the App Switcher on the TV over ADB. Installs/opens only normal apps; changes no settings
rem except granting ANTTUBE ONE "Usage access" (undo: adb shell appops set dk.anttube.one GET_USAGE_STATS default).
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
if not exist test mkdir test
if exist test\SW_DONE.txt del test\SW_DONE.txt
set L=%cd%\test\switcher_log.txt
set S="%ADB%" -s %TV%
call "%~dp01_build.bat"
if errorlevel 1 (echo BUILD FAILED> test\SW_DONE.txt & exit /b 1)
echo === %DATE% %TIME% === > "%L%"
"%ADB%" connect %TV% >> "%L%" 2>&1
%S% install -r release\AntTubeOne-2.4.apk >> "%L%" 2>&1
%S% logcat -c
echo --- grant usage access >> "%L%"
%S% shell appops set %PK% GET_USAGE_STATS allow >> "%L%" 2>&1
%S% shell appops get %PK% GET_USAGE_STATS >> "%L%" 2>&1
echo --- open 4 apps THROUGH ANTTUBE ONE (same as OK on a tile) >> "%L%"
for %%P in (com.google.android.youtube.tv org.videolan.vlc com.alphainventor.filemanager com.android.tv.settings) do (
  %S% shell am start -n %PK%/.MainActivity >nul 2>&1
  timeout /t 2 /nobreak >nul
  %S% shell am start -n %PK%/.MainActivity --es open_app %%P >nul 2>&1
  timeout /t 5 /nobreak >nul
)
call :focus "after opening apps"
echo --- 1 hold MENU in ANTTUBE ONE >> "%L%"
%S% shell am start -n %PK%/.MainActivity >nul 2>&1
timeout /t 3 /nobreak >nul
%S% shell input keyevent --longpress 82
timeout /t 3 /nobreak >nul
call :focus "after hold MENU"
call :shot sw_1_open
echo --- 2 RIGHT >> "%L%"
%S% shell input keyevent 22
timeout /t 1 /nobreak >nul
call :shot sw_2_right
echo --- 3 UP = remove from list >> "%L%"
%S% shell input keyevent 19
timeout /t 2 /nobreak >nul
call :shot sw_3_removed
echo --- 4 OK = switch to selected app >> "%L%"
%S% shell input keyevent 23
timeout /t 4 /nobreak >nul
call :focus "after OK"
call :shot sw_4_switched
echo --- 5 reopen switcher from ANTTUBE ONE >> "%L%"
%S% shell am start -n %PK%/.MainActivity >nul 2>&1
timeout /t 3 /nobreak >nul
%S% shell input keyevent --longpress 82
timeout /t 3 /nobreak >nul
call :shot sw_5_reopen
echo --- 6 hold OK = App info / Force stop page >> "%L%"
%S% shell input keyevent --longpress 23
timeout /t 3 /nobreak >nul
call :focus "after hold OK"
call :shot sw_6_appinfo
%S% shell input keyevent 4
timeout /t 2 /nobreak >nul
call :focus "after BACK from App info"
echo --- 7 DOWN + OK = Close All >> "%L%"
%S% shell "dumpsys window | grep mCurrentFocus | grep -q AppSwitcherActivity" || (echo SWITCHER NOT IN FRONT - stopping >> "%L%" & goto :end)
%S% shell input keyevent 20
timeout /t 1 /nobreak >nul
call :shot sw_7_bar
%S% shell input keyevent 23
timeout /t 3 /nobreak >nul
call :shot sw_8_closeall
echo --- 8 BACK exits >> "%L%"
%S% shell input keyevent 4
timeout /t 2 /nobreak >nul
call :focus "after BACK"
echo --- 9 open from the TV app list entry >> "%L%"
%S% shell am start -n %PK%/.AppSwitcherActivity >nul 2>&1
timeout /t 3 /nobreak >nul
call :shot sw_9_direct
%S% shell input keyevent 4
timeout /t 2 /nobreak >nul
:end
echo --- perf + crash >> "%L%"
%S% logcat -d -s ANTTUBE_PERF >> "%L%"
%S% logcat -d -b crash -t 80 >> "%L%"
echo === BITTI === >> "%L%"
echo --- Glass with uniform tiles >> "%L%"
%S% shell am start -n %PK%/.MainActivity --es theme glass >nul 2>&1
timeout /t 4 /nobreak >nul
call :shot tiles_glass_home
%S% shell input keyevent 20
timeout /t 2 /nobreak >nul
call :shot tiles_glass_drawer
%S% shell input keyevent 19
timeout /t 1 /nobreak >nul
call "%~dp04_benchmark.bat" release\AntTubeOne-2.4.apk v2.4
echo DONE %DATE% %TIME%> test\SW_DONE.txt
exit /b 0

:shot
%S% exec-out screencap -p > test\%~1.png
exit /b 0
:focus
echo [%~1] >> "%L%"
%S% shell "dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'" >> "%L%" 2>&1
exit /b 0
