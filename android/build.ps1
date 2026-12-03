# APK 빌드(Gradle 없이 SDK 도구 직접 사용). 먼저 setup-tools.ps1 한 번.
# 결과: 바탕화면\대경선_시간표\대경선시간표.apk
$ErrorActionPreference = "Stop"
$T = "$env:USERPROFILE\android-tools"
$BT = "$T\sdk\build-tools\34.0.0"
$JAR = "$T\sdk\platforms\android-34\android.jar"
$env:JAVA_HOME = "$T\jdk"; $env:Path = "$T\jdk\bin;$env:Path"
function Invoke-Tool { & $args[0] @($args | Select-Object -Skip 1); if ($LASTEXITCODE) { throw "실패: $($args[0])" } }

Set-Location $PSScriptRoot
Remove-Item build -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory build\gen, build\classes, build\test, build\assets | Out-Null

# 1) 시간 계산 자체 점검
Invoke-Tool javac -encoding UTF-8 -d build\test src\kr\daegyeong\timetable\Schedule.java test\ScheduleCheck.java
Invoke-Tool java -cp build\test kr.daegyeong.timetable.ScheduleCheck

# 2) 리소스 + 웹 앱 묶기
Copy-Item ..\index.html build\assets\
Invoke-Tool "$BT\aapt2.exe" compile --dir res -o build\res.zip
Invoke-Tool "$BT\aapt2.exe" link -I $JAR --manifest AndroidManifest.xml -A build\assets --java build\gen `
    --min-sdk-version 29 --target-sdk-version 34 --version-code 3 --version-name 1.2 -o build\app.apk build\res.zip

# 3) 코드 → dex
$src = (Get-ChildItem src, build\gen -Recurse -Filter *.java).FullName
Invoke-Tool javac -encoding UTF-8 -source 8 -target 8 -bootclasspath $JAR -nowarn -d build\classes @src
Invoke-Tool jar cf build\classes.jar -C build\classes .
Invoke-Tool "$BT\d8.bat" --lib $JAR --min-api 29 --output build build\classes.jar
Push-Location build; Invoke-Tool "$BT\aapt.exe" add app.apk classes.dex; Pop-Location

# 4) 정렬 + 서명(디버그 키: 같은 PC에서 다시 빌드해야 기존 앱 위에 업데이트 설치됨)
$KS = "$env:USERPROFILE\.android\debug.keystore"
if (-not (Test-Path $KS)) {
    New-Item -ItemType Directory -Force (Split-Path $KS) | Out-Null
    Invoke-Tool keytool -genkeypair -keystore $KS -storepass android -alias androiddebugkey -keypass android `
        -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
}
Invoke-Tool "$BT\zipalign.exe" -p -f 4 build\app.apk build\app-aligned.apk
$OUT = "$env:USERPROFILE\Desktop\대경선_시간표\대경선시간표.apk"
Invoke-Tool "$BT\apksigner.bat" sign --ks $KS --ks-pass pass:android --out $OUT build\app-aligned.apk
"완료: $OUT"
