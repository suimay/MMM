@echo off
setlocal
if not "%~1"=="" set "MMM_SERVER_URL=%~1"
if exist "%~dp0app\run.cmd" (
  call "%~dp0app\run.cmd" --connect
) else (
  call "%~dp0run.cmd" --connect
)
