@echo off
title Smart Food Redistribution Network - Java Backend
cd /d "%~dp0"

echo ========================================================
echo   Smart Food Redistribution Network - Java Backend
echo ========================================================
echo Compiling Java source files...

if not exist bin mkdir bin

javac -encoding UTF-8 -cp "lib\gson.jar" -d bin src\com\smartfood\*.java src\com\smartfood\models\*.java src\com\smartfood\interfaces\*.java src\com\smartfood\datastructures\*.java src\com\smartfood\services\*.java src\com\smartfood\server\*.java src\com\smartfood\exceptions\*.java src\com\smartfood\utils\*.java

if %ERRORLEVEL% NEQ 0 (
    echo.
    echo [ERROR] Compilation failed!
    pause
    exit /b %ERRORLEVEL%
)

echo.
echo Compilation successful. Starting Java HTTP server on http://127.0.0.1:8080 ...
echo Open your browser to http://127.0.0.1:8080
echo.

java -cp "bin;lib\gson.jar" com.smartfood.Main 8080
pause
