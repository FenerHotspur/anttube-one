@echo off
chcp 65001 >nul
call "%~dp0_env.bat"
cd /d "%~dp0\.."
set LOG=%cd%\build_log.txt
echo === %DATE% %TIME% === > "%LOG%"
echo JAVA_HOME=%JAVA_HOME% >> "%LOG%"
"%JAVA_HOME%\bin\java.exe" -version >> "%LOG%" 2>&1
set CSDK=
for /f "delims=" %%d in ('dir /b /ad "%SDK%\platforms" 2^>nul') do set "CSDK=%%d"
set CSDK=%CSDK:android-=%
for /f "tokens=1 delims=." %%v in ("%CSDK%") do set CSDK=%%v
if exist "%SDK%\platforms\android-34" set CSDK=34
set BT=
for /f "delims=" %%d in ('dir /b /ad "%SDK%\build-tools" 2^>nul') do set "BT=%%d"
echo platforms: >> "%LOG%" & dir /b "%SDK%\platforms" >> "%LOG%" 2>&1
echo build-tools: >> "%LOG%" & dir /b "%SDK%\build-tools" >> "%LOG%" 2>&1
echo using compileSdk=%CSDK% buildTools=%BT% >> "%LOG%"
set "SDKP=%SDK:\=/%"
echo sdk.dir=%SDKP%> local.properties
call gradlew.bat --no-daemon assembleRelease -Pcsdk=%CSDK% -Pbtools=%BT% >> "%LOG%" 2>&1
if errorlevel 1 (echo BUILD FAILED >> "%LOG%" & echo === BITTI === >> "%LOG%" & exit /b 1)
if not exist release mkdir release
copy /y app\build\outputs\apk\release\app-release.apk release\AntTubeOne-2.4.apk >> "%LOG%"
echo BUILD OK >> "%LOG%"
echo === BITTI === >> "%LOG%"
