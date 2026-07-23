@ECHO OFF
SETLOCAL EnableDelayedExpansion

REM mvnw.cmd - Maven Wrapper for Windows
REM Downloads Apache Maven 3.9.9 on first run if not already cached.

SET MVN_VER=3.9.9
SET MVN_NAME=apache-maven-%MVN_VER%
SET MVN_CACHE=%USERPROFILE%\.m2\wrapper\dists\%MVN_NAME%
SET MVN_HOME=%MVN_CACHE%\%MVN_NAME%
SET MVN_EXE=%MVN_HOME%\bin\mvn.cmd

REM -- Resolve JAVA_HOME if not set --

IF "%JAVA_HOME%"=="" (
    SET VSCODE_JDK=%USERPROFILE%\.vscode\extensions\redhat.java-1.55.0-win32-x64\jre\21.0.11-win32-x86_64
    IF EXIST "!VSCODE_JDK!\bin\javac.exe" (
        SET JAVA_HOME=!VSCODE_JDK!
        ECHO [mvnw] Using VS Code bundled JDK 21: !JAVA_HOME!
    ) ELSE (
        ECHO [mvnw] ERROR: JAVA_HOME not set and no JDK 17+ found.
        ECHO [mvnw] Spring Boot 3 requires Java 17 or newer.
        EXIT /B 1
    )
)

REM -- Download Maven if not cached --

IF NOT EXIST "%MVN_EXE%" (
    ECHO [mvnw] Downloading Maven %MVN_VER%...
    IF NOT EXIST "%MVN_CACHE%" MKDIR "%MVN_CACHE%"

    SET MVN_ZIP=%MVN_CACHE%\%MVN_NAME%-bin.zip
    SET MVN_URL=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/%MVN_VER%/%MVN_NAME%-bin.zip

    powershell -NoProfile -Command "Invoke-WebRequest -Uri '!MVN_URL!' -OutFile '!MVN_ZIP!' -UseBasicParsing"
    IF NOT EXIST "!MVN_ZIP!" (
        ECHO [mvnw] ERROR: Download failed. Check your internet connection.
        EXIT /B 1
    )

    powershell -NoProfile -Command "Expand-Archive -Path '!MVN_ZIP!' -DestinationPath '!MVN_CACHE!' -Force"
    DEL "!MVN_ZIP!"
    ECHO [mvnw] Maven %MVN_VER% installed.
)

REM -- Run Maven --

"%MVN_EXE%" %*
