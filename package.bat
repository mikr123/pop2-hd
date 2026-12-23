@echo off
rem Builds the Windows program with its own Java: build\exe\pop2-hd
cd /d "%~dp0"
call gradlew.bat packageExe
if not errorlevel 1 echo Finished: "%~dp0build\exe\pop2-hd\pop2-hd.exe"
pause
