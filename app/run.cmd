@echo off
setlocal
cd /d "%~dp0"
set "MMM_JAVA=java"
if exist "%JAVA_HOME%\bin\java.exe" set "MMM_JAVA=%JAVA_HOME%\bin\java.exe"
if exist "%~dp0tools\jdk21\bin\java.exe" set "MMM_JAVA=%~dp0tools\jdk21\bin\java.exe"
if exist "%~dp0src\main\java\mmm\ClientLauncher.java" if exist "%~dp0..\shared\src\main\java" (
  "%MMM_JAVA%" --source 21 "%~dp0src\main\java\mmm\ClientLauncher.java" "%~dp0.." %*
  if errorlevel 1 pause
  exit /b
)
if not exist "%~dp0build\MMM.jar" (
  powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0build.ps1"
  if errorlevel 1 (pause & exit /b 1)
)
"%MMM_JAVA%" -jar "%~dp0build\MMM.jar" %*
if errorlevel 1 pause
