@echo off
setlocal
cd /d "%~dp0"
echo Unofficial Aeronautics for Fabric 1.21.11 - requires Java 21
echo This downloads pinned upstream resources for local use. Do not redistribute them.
choice /M "Do you have permission to use these resources and want to install them"
if errorlevel 2 exit /b 1
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "PATH=%JAVA_HOME%\bin;%PATH%"
java -jar Install.jar --authorized-assets
if errorlevel 1 (
  echo Installation failed. Check Java 21 and the error above.
  pause
  exit /b 1
)
explorer "%~dp0installed\mods"
pause
