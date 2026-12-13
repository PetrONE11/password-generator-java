@echo off
setlocal
for /f "tokens=2 delims=:" %%C in ('chcp') do set "OLD_CP=%%C"
chcp 65001 >nul
set "RESULT=1"
if not exist "%~dp0password-generator.jar" (
    echo Рядом с файлом запуска не найден password-generator.jar.
    goto finish
)
where java >nul 2>&1
if errorlevel 1 (
    echo Не удалось найти Java. Установите Java 11 или новее.
    goto finish
)
java -jar "%~dp0password-generator.jar" %*
set "RESULT=%ERRORLEVEL%"
:finish
if "%~1"=="" if not "%RESULT%"=="0" (
    echo.
    echo Нажмите любую клавишу для выхода.
    pause >nul
)
if defined OLD_CP chcp %OLD_CP% >nul
exit /b %RESULT%
