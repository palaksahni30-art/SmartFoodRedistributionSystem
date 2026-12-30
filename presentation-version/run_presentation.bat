@echo off
title Smart Food Redistribution Network - Java Presentation Demo
cd /d "%~dp0"

echo ========================================================
echo   Smart Food Redistribution Network - Java Presentation
echo ========================================================
echo Compiling SmartFoodRedistribution.java...

javac -encoding UTF-8 SmartFoodRedistribution.java

if %ERRORLEVEL% NEQ 0 (
    echo.
    echo [ERROR] Compilation failed!
    pause
    exit /b %ERRORLEVEL%
)

echo.
echo Compilation successful. Running Java presentation demo...
echo.

java SmartFoodRedistribution
echo.
pause
