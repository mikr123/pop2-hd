@echo off
rem Builds and starts pop2-hd from the project. The game's folder is "game"; if the original's files are not
rem there yet, the window for the installation appears.
rem Examples:  run.bat    run.bat --window    run.bat NAME.GAM    run.bat --level 25
cd /d "%~dp0"
call gradlew.bat -q installDist
if errorlevel 1 goto failed
call build\install\pop2-hd\bin\pop2-hd.bat --game-dir "%~dp0game" %*
if errorlevel 1 goto failed
goto :eof
:failed
pause
