param([string]$JavaHome = $env:JAVA_HOME, [string]$SdkRoot = $env:ANDROID_HOME)
$ErrorActionPreference = 'Stop'
if (-not $JavaHome) { $JavaHome = 'C:\Program Files (x86)\Android\openjdk\jdk-17.0.14' }
if (-not $SdkRoot) { $SdkRoot = 'C:\Program Files (x86)\Android\android-sdk' }
$env:JAVA_HOME = $JavaHome
$buildRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot 'build'))
$buildDir = [IO.Path]::GetFullPath((Join-Path $buildRoot 'apk'))
$toolDir = Join-Path $SdkRoot 'build-tools/35.0.0'
$platformJar = Join-Path $SdkRoot 'platforms/android-35/android.jar'
foreach ($requiredPath in @($JavaHome, $toolDir, $platformJar)) {
    if (-not (Test-Path -LiteralPath $requiredPath)) { throw "Missing dependency: $requiredPath" }
}
foreach ($name in @('classes','generated','dex')) {
    $outputDir = [IO.Path]::GetFullPath((Join-Path $buildDir $name))
    if (-not $outputDir.StartsWith($buildDir + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) { throw 'Invalid build output path' }
    # Clean compiler outputs so deleted source files cannot survive in later APKs.
    if (Test-Path -LiteralPath $outputDir) { Remove-Item -LiteralPath $outputDir -Recurse -Force }
    New-Item -ItemType Directory -Force -Path $outputDir | Out-Null
}
function Check-Tool([string]$step) { if ($LASTEXITCODE -ne 0) { throw "$step failed ($LASTEXITCODE)" } }
& (Join-Path $toolDir 'aapt2.exe') compile --dir (Join-Path $PSScriptRoot 'res') -o (Join-Path $buildDir 'resources.zip')
Check-Tool 'Resource compilation'
& (Join-Path $toolDir 'aapt2.exe') link -o (Join-Path $buildDir 'unsigned.apk') --manifest (Join-Path $PSScriptRoot 'AndroidManifest.xml') -I $platformJar --java (Join-Path $buildDir 'generated') --extra-packages com.eschao.android.widget.pageflip -A (Join-Path $PSScriptRoot 'assets') --min-sdk-version 26 --target-sdk-version 35 (Join-Path $buildDir 'resources.zip')
Check-Tool 'Resource linking'
$sources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'src'),(Join-Path $PSScriptRoot 'third-party/pageflip/src'),(Join-Path $buildDir 'generated') -Recurse -Filter '*.java' | Select-Object -ExpandProperty FullName)
$markdownJars = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'third-party/commonmark/lib') -Filter '*.jar' | Select-Object -ExpandProperty FullName)
if ($markdownJars.Count -ne 4) { throw 'Missing CommonMark dependencies' }
$bootClassPath = $platformJar + ';' + (Join-Path $toolDir 'core-lambda-stubs.jar')
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -source 8 -target 8 -bootclasspath $bootClassPath -classpath ($markdownJars -join ';') -d (Join-Path $buildDir 'classes') @sources
Check-Tool 'Java compilation'
& (Join-Path $JavaHome 'bin/jar.exe') cf (Join-Path $buildDir 'classes.jar') -C (Join-Path $buildDir 'classes') .
Check-Tool 'Class archive'
& (Join-Path $JavaHome 'bin/java.exe') -cp (Join-Path $toolDir 'lib/d8.jar') com.android.tools.r8.D8 --lib $platformJar --min-api 26 --output (Join-Path $buildDir 'dex') (Join-Path $buildDir 'classes.jar') @markdownJars
Check-Tool 'Dex compilation'
& (Join-Path $JavaHome 'bin/jar.exe') uf (Join-Path $buildDir 'unsigned.apk') -C (Join-Path $buildDir 'dex') classes.dex
Check-Tool 'Dex packaging'
& (Join-Path $toolDir 'zipalign.exe') -f 4 (Join-Path $buildDir 'unsigned.apk') (Join-Path $buildDir 'aligned.apk')
Check-Tool 'Alignment'
$keyPath = Join-Path $PSScriptRoot 'build/prototype-debug.jks'
if (-not (Test-Path -LiteralPath $keyPath)) {
    & (Join-Path $JavaHome 'bin/keytool.exe') -genkeypair -keystore $keyPath -storepass android -keypass android -alias prototype -keyalg RSA -keysize 2048 -validity 3650 -dname 'CN=Fold Reader Prototype'
    Check-Tool 'Debug signing key'
}
$apkPath = Join-Path $PSScriptRoot 'build/fold-reader-prototype.apk'
& (Join-Path $JavaHome 'bin/java.exe') -jar (Join-Path $toolDir 'lib/apksigner.jar') sign --ks $keyPath --ks-key-alias prototype --ks-pass pass:android --key-pass pass:android --out $apkPath (Join-Path $buildDir 'aligned.apk')
Check-Tool 'Signing'
& (Join-Path $JavaHome 'bin/java.exe') -jar (Join-Path $toolDir 'lib/apksigner.jar') verify --verbose $apkPath
Check-Tool 'Signature verification'
Get-Item -LiteralPath $apkPath | Select-Object FullName,Length | Format-List
Get-FileHash -LiteralPath $apkPath -Algorithm SHA256 | Format-List
