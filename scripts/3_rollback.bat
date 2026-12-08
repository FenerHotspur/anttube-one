@echo off
rem Removes ONLY ANTTUBE ONE. TV launcher, AntTube, KarincaTube, Karli Ekran, Plex and all data stay untouched.
call "%~dp0_env.bat"
"%ADB%" connect %TV% >nul 2>&1
"%ADB%" -s %TV% uninstall %PK% > "%~dp0..\rollback_log.txt" 2>&1
