@echo off
rem SkyDeck offline build. Optional arguments: "JDK_HOME" "VERSION"
setlocal
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0build-offline.ps1" %*
exit /b %ERRORLEVEL%
