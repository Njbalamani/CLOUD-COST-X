@echo off
setlocal
set MAVEN_PROJECTBASEDIR=%~dp0
if "%MAVEN_PROJECTBASEDIR:~-1%"=="\" set MAVEN_PROJECTBASEDIR=%MAVEN_PROJECTBASEDIR:~0,-1%
set WRAPPER_JAR="%MAVEN_PROJECTBASEDIR%\.mvn\wrapper\maven-wrapper.jar"
set WRAPPER_PROPERTIES="%MAVEN_PROJECTBASEDIR%\.mvn\wrapper\maven-wrapper.properties"
set MAVEN_USER_HOME=%MAVEN_PROJECTBASEDIR%\.mvn\home
if not exist %WRAPPER_JAR% (
  echo Maven wrapper jar is missing: %WRAPPER_JAR% >&2
  exit /b 1
)
if not exist "%MAVEN_PROJECTBASEDIR%\.tmp" mkdir "%MAVEN_PROJECTBASEDIR%\.tmp"
set TEMP=%MAVEN_PROJECTBASEDIR%\.tmp
set TMP=%MAVEN_PROJECTBASEDIR%\.tmp
java -Dmaven.user.home="%MAVEN_USER_HOME%" -Dmaven.repo.local="%MAVEN_PROJECTBASEDIR%\.mvn\home\repository" -Dmaven.multiModuleProjectDirectory="%MAVEN_PROJECTBASEDIR%" -classpath %WRAPPER_JAR% org.apache.maven.wrapper.MavenWrapperMain %*
exit /b %ERRORLEVEL%
