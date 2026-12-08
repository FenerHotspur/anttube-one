@echo off
rem READ-ONLY audit of the Thomson TV. Changes NOTHING on the TV. Output: test\tv_audit*.txt
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
if not exist test mkdir test
set O=%cd%\test\tv_audit.txt
set S="%ADB%" -s %TV%
"%ADB%" connect %TV% > "%O%" 2>&1
echo --- props >> "%O%"
%S% shell getprop ro.product.manufacturer >> "%O%"
%S% shell getprop ro.product.model >> "%O%"
%S% shell getprop ro.product.device >> "%O%"
%S% shell getprop ro.build.fingerprint >> "%O%"
%S% shell getprop ro.build.version.release >> "%O%"
%S% shell getprop ro.board.platform >> "%O%"
%S% shell getprop ro.config.low_ram >> "%O%"
%S% shell getprop dalvik.vm.heapgrowthlimit >> "%O%"
%S% shell cat /proc/meminfo | findstr /c:"MemTotal" /c:"MemAvailable" /c:"SwapTotal" /c:"SwapFree" >> "%O%"
%S% shell nproc >> "%O%"
echo --- animation scales >> "%O%"
%S% shell settings get global window_animation_scale >> "%O%"
%S% shell settings get global transition_animation_scale >> "%O%"
%S% shell settings get global animator_duration_scale >> "%O%"
echo --- other settings >> "%O%"
%S% shell settings get global background_process_limit >> "%O%"
%S% shell settings get global package_verifier_enable >> "%O%"
%S% shell settings get secure screensaver_enabled >> "%O%"
echo --- home launcher >> "%O%"
%S% shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME >> "%O%" 2>&1
echo --- packages enabled system >> "%O%"
%S% shell pm list packages -s -e >> "%O%"
echo --- packages enabled user-installed >> "%O%"
%S% shell pm list packages -3 -e >> "%O%"
echo --- packages already disabled >> "%O%"
%S% shell pm list packages -d >> "%O%"
echo --- top >> "%O%"
%S% shell top -b -n 1 -m 30 >> "%O%" 2>&1
echo --- uptime >> "%O%"
%S% shell uptime >> "%O%"
%S% shell dumpsys meminfo > "%cd%\test\tv_audit_meminfo.txt" 2>&1
%S% shell dumpsys activity services > "%cd%\test\tv_audit_services.txt" 2>&1
%S% shell "dumpsys package | grep -E 'Package \[|versionName=|enabled=|flags=\['" > "%cd%\test\tv_audit_pkgs.txt" 2>&1
echo === BITTI === >> "%O%"
