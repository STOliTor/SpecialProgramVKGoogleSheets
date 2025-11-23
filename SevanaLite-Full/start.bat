@echo off
chcp 65001 >nul
title SevanaLite
echo Starting SevanaLite...

echo Checking JRE...
if not exist "jre\bin\java.exe" (
    echo ERROR: JRE not found
    pause
    exit /b 1
)

echo Starting application...
jre\bin\java -Dspring.main.web-application-type=none -jar SevanaLite-0.0.1-SNAPSHOT.jar

echo.
echo Application closed.
pause
