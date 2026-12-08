@echo off
rem Shared paths. Default: Android SDK/JDK/ADB bundled with Unity. Point SDK/JAVA_HOME at your own Android SDK if you have one.
set "UA=C:\Program Files\Unity\Hub\Editor\6000.6.9f1\Editor\Data\PlaybackEngines\AndroidPlayer"
set "SDK=%UA%\SDK"
set "ADB=%SDK%\platform-tools\adb.exe"
if not defined JAVA_HOME if exist "%UA%\OpenJDK\bin\java.exe" set "JAVA_HOME=%UA%\OpenJDK"
rem Your TV's IP address (Settings > Network) and ADB port
set TV=192.168.1.100:5555
set PK=dk.anttube.one
