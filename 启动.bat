@echo off
title Travel Planner - http://127.0.0.1:8080
cd /d "%~dp0"

set "JAVABIN=java"
if exist "%JAVA_HOME%\bin\java.exe" set "JAVABIN=%JAVA_HOME%\bin\java.exe"
if not exist "%JAVA_HOME%\bin\java.exe" if exist "E:\Program Files\Java\jdk-21.0.11\bin\java.exe" set "JAVABIN=E:\Program Files\Java\jdk-21.0.11\bin\java.exe"

echo.
echo   Travel Planner is starting...
echo   Open http://127.0.0.1:8080 in your browser.
echo.
echo   Admin : admin / admin123
echo   User  : demo  / demo123
echo.
echo   Keep this window open. Close it to stop the server.
echo   (Demo mode: data resets to the sample data every time you start.)
echo.

"%JAVABIN%" "-Dfile.encoding=UTF-8" -jar "target\travel-planner-1.0.0.jar" "--spring.datasource.url=jdbc:h2:mem:travel;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"

echo.
echo Server stopped.
pause
