@echo off
setlocal
set APP_HOME=%~dp0
set WRAPPER_JAR=%APP_HOME%gradle\wrapper\gradle-wrapper.jar
if not exist "%WRAPPER_JAR%" (
  echo ERROR: gradle-wrapper.jar is missing.
  echo Run setup-gradle-wrapper.bat with Gradle installed, or execute:
  echo   gradle wrapper --gradle-version 8.9 --distribution-type bin
  exit /b 1
)
if not defined JAVA_HOME goto findJavaFromPath
set JAVA_EXE=%JAVA_HOME%\bin\java.exe
if exist "%JAVA_EXE%" goto execute
:findJavaFromPath
set JAVA_EXE=java.exe
:execute
"%JAVA_EXE%" %JAVA_OPTS% %GRADLE_OPTS% -classpath "%WRAPPER_JAR%" org.gradle.wrapper.GradleWrapperMain %*
exit /b %ERRORLEVEL%
