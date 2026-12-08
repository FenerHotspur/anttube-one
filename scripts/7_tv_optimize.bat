@echo off
rem SAFE, REVERSIBLE TV tuning for the Thomson TV. Undo everything: scripts\8_tv_restore.bat
rem Nothing is uninstalled. Packages are only disabled for user 0 (pm disable-user), settings only changed via "settings put".
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
if not exist test mkdir test
set O=%cd%\test\tv_optimize_log.txt
set S="%ADB%" -s %TV%
echo === %DATE% %TIME% === > "%O%"
"%ADB%" connect %TV% >> "%O%" 2>&1
echo --- BEFORE >> "%O%"
%S% shell cat /proc/meminfo | findstr /c:"MemAvailable" /c:"SwapFree" >> "%O%"
echo --- animations 0.5x (was 1.0 / 1.0 / 0.6) >> "%O%"
%S% shell settings put global window_animation_scale 0.5 >> "%O%" 2>&1
%S% shell settings put global transition_animation_scale 0.5 >> "%O%" 2>&1
%S% shell settings put global animator_duration_scale 0.5 >> "%O%" 2>&1
echo --- disable: tracking / feedback / unused games >> "%O%"
for %%P in (tv.anoki.acr.anokiacroptin com.google.android.feedback com.android.tv.feedbackconsent com.google.android.play.games) do (
  echo %%P >> "%O%"
  %S% shell pm disable-user --user 0 %%P >> "%O%" 2>&1
)
echo --- free RAM now: stop background apps (they start again normally when opened) >> "%O%"
for %%P in (com.cricfytv.sports com.alphainventor.filemanager com.amazon.amazonvideo.livingroom com.google.android.tts) do (
  %S% shell am force-stop %%P >> "%O%" 2>&1
)
%S% shell am kill-all >> "%O%" 2>&1
timeout /t 5 /nobreak >nul
echo --- AFTER >> "%O%"
%S% shell cat /proc/meminfo | findstr /c:"MemAvailable" /c:"SwapFree" >> "%O%"
%S% shell settings get global window_animation_scale >> "%O%"
%S% shell settings get global transition_animation_scale >> "%O%"
%S% shell settings get global animator_duration_scale >> "%O%"
%S% shell pm list packages -d >> "%O%"
echo === BITTI === >> "%O%"
