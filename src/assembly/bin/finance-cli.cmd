@echo off
setlocal
if defined JAVA_HOME (
    "%JAVA_HOME%\bin\java.exe" -jar "%~dp0finance-cli.jar" %*
) else (
    java -jar "%~dp0finance-cli.jar" %*
)
exit /b %errorlevel%
