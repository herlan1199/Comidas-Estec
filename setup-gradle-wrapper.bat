@echo off
where gradle >nul 2>nul
if errorlevel 1 (
  echo Gradle is not installed or is not in PATH.
  echo Install Gradle temporarily, then run this file again.
  exit /b 1
)
gradle wrapper --gradle-version 8.9 --distribution-type bin
if errorlevel 1 exit /b %ERRORLEVEL%
echo Gradle Wrapper generated successfully.
