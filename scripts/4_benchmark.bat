@echo off
rem A/B benchmark on the TV. Installs ONLY dk.anttube.one (the given APK), nothing else is touched.
rem Usage: scripts\4_benchmark.bat release\AntTubeOne-2.0.apk v2.0   ->  test\bench_v2.0.txt
rem Same keys, same order, same pauses for every version, so the numbers are comparable.
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
if "%~2"=="" (echo usage: 4_benchmark.bat path\to.apk label & exit /b 1)
if not exist test mkdir test
set LOG=%cd%\test\bench_%~2.txt
set S="%ADB%" -s %TV%
echo === %~2 %DATE% %TIME% === > "%LOG%"
"%ADB%" connect %TV% >> "%LOG%" 2>&1
%S% install -r -d "%~1" >> "%LOG%" 2>&1
%S% shell dumpsys package %PK% | findstr /c:"versionName" >> "%LOG%"
%S% logcat -c
echo --- cold start x5 >> "%LOG%"
for /L %%i in (1,1,5) do (
  %S% shell am force-stop %PK%
  timeout /t 2 /nobreak >nul
  %S% shell am start -W -n %PK%/.MainActivity --es theme original | findstr /c:"TotalTime" >> "%LOG%"
  timeout /t 4 /nobreak >nul
)
for %%T in (original blade play cinema signal glass) do (
  %S% shell am start -n %PK%/.MainActivity --es theme %%T >nul 2>&1
  timeout /t 4 /nobreak >nul
  %S% shell dumpsys gfxinfo %PK% reset >nul
  for /L %%r in (1,1,3) do (
    %S% shell input keyevent 22 22 22 20 21 19
    timeout /t 1 /nobreak >nul
  )
  timeout /t 1 /nobreak >nul
  echo --- theme %%T >> "%LOG%"
  %S% shell dumpsys gfxinfo %PK% | findstr /c:"Total frames rendered" /c:"Janky frames:" /c:"50th percentile" /c:"90th percentile" /c:"95th percentile" /c:"99th percentile" /c:"Number Missed Vsync" /c:"Number Slow UI thread" /c:"Number Slow issue draw commands" /c:"Number Frame deadline missed:" >> "%LOG%"
  %S% shell dumpsys meminfo %PK% | findstr /c:"TOTAL PSS" >> "%LOG%"
)
echo --- warm start x3 >> "%LOG%"
for /L %%i in (1,1,3) do (
  %S% shell input keyevent 3
  timeout /t 3 /nobreak >nul
  %S% shell am start -W -n %PK%/.MainActivity | findstr /c:"TotalTime" >> "%LOG%"
  timeout /t 2 /nobreak >nul
)
echo --- idle cpu (app in front, 10 s, no keys) >> "%LOG%"
timeout /t 10 /nobreak >nul
%S% shell "top -b -n 1 | grep anttube" >> "%LOG%" 2>&1
echo --- ANTTUBE_PERF >> "%LOG%"
%S% logcat -d -s ANTTUBE_PERF >> "%LOG%"
echo --- crash >> "%LOG%"
%S% logcat -d -b crash -t 80 >> "%LOG%"
echo === BITTI === >> "%LOG%"
