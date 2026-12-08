@echo off
rem Undo 7_tv_optimize.bat: re-enable the packages and restore the original animation values.
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set O=%cd%\test\tv_restore_log.txt
set S="%ADB%" -s %TV%
echo === %DATE% %TIME% === > "%O%"
"%ADB%" connect %TV% >> "%O%" 2>&1
%S% shell settings put global window_animation_scale 1.0 >> "%O%" 2>&1
%S% shell settings put global transition_animation_scale 1.0 >> "%O%" 2>&1
%S% shell settings put global animator_duration_scale 0.6 >> "%O%" 2>&1
for %%P in (tv.anoki.acr.anokiacroptin com.google.android.feedback com.android.tv.feedbackconsent com.google.android.play.games) do (
  %S% shell pm enable %%P >> "%O%" 2>&1
)
echo === BITTI === >> "%O%"
