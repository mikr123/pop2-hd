@echo off
rem Two-player game on one computer, to try it out: the first window offers the game, the second one joins.
cd /d "%~dp0"
call gradlew.bat -q installDist
if errorlevel 1 goto failed
start "Host" build\install\pop2-hd\bin\pop2-hd.bat --game-dir "%~dp0game" --window --host 23232
timeout /t 5 /nobreak > nul
start "Guest" build\install\pop2-hd\bin\pop2-hd.bat --game-dir "%~dp0game" --window --join 127.0.0.1:23232
goto :eof
:failed
pause
