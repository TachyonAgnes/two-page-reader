param(
    [Parameter(Mandatory = $true)][string]$Serial,
    [string]$JavaHome = $env:JAVA_HOME,
    [string]$SdkRoot = $env:ANDROID_HOME,
    [string]$Adb
)
$ErrorActionPreference = 'Stop'
if (-not $JavaHome) { $JavaHome = 'C:\Program Files (x86)\Android\openjdk\jdk-17.0.14' }
if (-not $SdkRoot) { $SdkRoot = 'C:\Program Files (x86)\Android\android-sdk' }
if (-not $Adb) { $Adb = Join-Path $SdkRoot 'platform-tools/adb.exe' }
$env:JAVA_HOME = $JavaHome

$testBuild = Join-Path $PSScriptRoot 'build/pinch-device'
$classBuild = Join-Path $testBuild 'classes'
$platform = Join-Path $SdkRoot 'platforms/android-35'
$androidJar = Join-Path $platform 'android.jar'
$uiJar = Join-Path $platform 'uiautomator.jar'
$baseJar = Join-Path $platform 'optional/android.test.base.jar'
$d8 = Join-Path $SdkRoot 'build-tools/35.0.0/d8.bat'
$javac = Join-Path $JavaHome 'bin/javac.exe'
$testSource = Join-Path $PSScriptRoot 'tests/FloatingLensPinchDevice.java'
$testClass = Join-Path $classBuild 'io/github/tachyonagnes/foldreader/test/FloatingLensPinchDevice.class'
$testJar = Join-Path $testBuild 'foldreader-pinch-tests.jar'
foreach ($required in @($javac, $Adb, $androidJar, $uiJar, $baseJar, $d8)) {
    if (-not (Test-Path -LiteralPath $required)) { throw "Missing dependency: $required" }
}
New-Item -ItemType Directory -Force -Path $classBuild | Out-Null
& $javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -classpath "$androidJar;$uiJar;$baseJar" -d $classBuild $testSource
if ($LASTEXITCODE -ne 0) { throw 'Pinch test compilation failed' }
& $d8 --min-api 26 --lib $androidJar --classpath $uiJar --output $testJar $testClass
if ($LASTEXITCODE -ne 0) { throw 'Pinch test dexing failed' }
& $Adb -s $Serial push $testJar /data/local/tmp/foldreader-pinch-tests.jar
if ($LASTEXITCODE -ne 0) { throw 'Pinch test upload to the device failed' }

# Open a floating magnifier in the reader before running this test.
$output = & $Adb -s $Serial shell uiautomator runtest /system/framework/android.test.base.jar /system/framework/android.test.runner.jar foldreader-pinch-tests.jar -c io.github.tachyonagnes.foldreader.test.FloatingLensPinchDevice | Out-String
if ($LASTEXITCODE -ne 0 -or $output -notmatch 'OK \(1 test\)' -or $output -match 'FAILURES|shortMsg') {
    throw $output
}
Write-Output 'PASS floating magnifier pinch zoom, bounds, limits, and saved magnification'
