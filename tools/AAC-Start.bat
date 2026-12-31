@echo off
setlocal
chcp 65001 >nul
title 그림키보드 - Android 15
set "PY=%ProgramFiles%\Python312\python.exe"
if not exist "%PY%" set "PY=python.exe"
"%PY%" -I -X utf8 "%~dp0..\work\repo\tools\aac_start.py" "%~dp0..\work"
if errorlevel 1 pause
endlocal
