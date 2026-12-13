@echo off
title KusaiClient
cd /d "%~dp0"
where java >nul 2>nul
if errorlevel 1 (
  echo Java is not installed.
  echo Install Java 21 from https://adoptium.net  ^(Temurin 21^), then run this again.
  pause
  exit /b
)
echo Your Java version:
java -version
echo.
echo Starting KusaiClient...
java -jar "KusaiClient.jar"
if errorlevel 1 (
  echo.
  echo KusaiClient could not start. Take a screenshot of this window and send it.
  echo If it says "UnsupportedClassVersionError", your Java is too old: install Java 21.
  pause
)
