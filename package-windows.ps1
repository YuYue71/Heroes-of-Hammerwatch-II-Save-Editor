param([string]$JdkPath = '', [string]$OutputRoot = '')
$ErrorActionPreference = 'Stop'
if (-not $JdkPath) { $JdkPath = Split-Path (Split-Path (Get-Command javac).Source) }
$jdkMetadata = Get-Content -LiteralPath (Join-Path $JdkPath 'release') -Raw
if ($jdkMetadata -notmatch 'IMPLEMENTOR="Eclipse Adoptium"' -or $jdkMetadata -notmatch 'JAVA_VERSION="17\.') { throw 'Use an Eclipse Temurin JDK 17 to match the portable runtime notices.' }
$version = '0.5.1'
if (-not $OutputRoot) {
    $base = if ((Split-Path $PSScriptRoot -Leaf) -eq 'Repo') { Split-Path $PSScriptRoot -Parent } else { $PSScriptRoot }
    $OutputRoot = Join-Path $base 'Releases'
}
$destination = Join-Path $OutputRoot "v$version"
if (Test-Path -LiteralPath $destination) { throw "Output already exists: $destination. Choose a clean output directory before packaging again." }
$stage = Join-Path $PSScriptRoot ('.build\package-' + [guid]::NewGuid().ToString('N'))
$inputDirectory = Join-Path $stage 'input'
$runtime = Join-Path $stage 'runtime'
New-Item -ItemType Directory -Path $inputDirectory, $destination -Force | Out-Null
& (Join-Path $PSScriptRoot 'build.ps1') -JdkPath $JdkPath
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'HoH2SaveEditor.jar') -Destination $inputDirectory
$libs = New-Item -ItemType Directory -Path (Join-Path $inputDirectory 'lib')
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'lib/gson-2.11.0.jar') -Destination $libs.FullName
& (Join-Path $JdkPath 'bin\jlink.exe') --add-modules java.base,java.desktop,jdk.httpserver,java.logging,java.sql --strip-debug --no-header-files --no-man-pages --compress=2 --output $runtime
if ($LASTEXITCODE -ne 0) { throw 'Runtime creation failed.' }
& (Join-Path $JdkPath 'bin\jpackage.exe') --type app-image --name HoH2SaveEditor --app-version $version --input $inputDirectory --main-jar HoH2SaveEditor.jar --main-class app.hoh2.Main --runtime-image $runtime --dest $destination --description 'Heroes of Hammerwatch II local save editor' --vendor 'YuYueSama'
if ($LASTEXITCODE -ne 0) { throw 'Windows app-image creation failed.' }
$application = Join-Path $destination 'HoH2SaveEditor'
$licenses = New-Item -ItemType Directory -Path (Join-Path $application 'licenses')
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'licenses/GSON-LICENSE.txt') -Destination $licenses.FullName
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'LICENSE'), (Join-Path $PSScriptRoot 'THIRD_PARTY_NOTICES.md') -Destination $application
Copy-Item -LiteralPath (Join-Path $JdkPath 'release') -Destination (Join-Path $application 'licenses\TEMURIN-JDK-RELEASE.txt')
if (Test-Path -LiteralPath (Join-Path $JdkPath 'NOTICE')) { Copy-Item -LiteralPath (Join-Path $JdkPath 'NOTICE') -Destination (Join-Path $application 'runtime\NOTICE') }
@('Heroes of Hammerwatch II Save Editor 0.5.1', '', 'Extract the entire folder before running HoH2SaveEditor.exe.', 'Keep app, runtime, licenses, LICENSE and THIRD_PARTY_NOTICES.md together.', 'Close the game before editing. Use the stop button when finished.', 'See the project README for installation and limitations.') | Set-Content -LiteralPath (Join-Path $application 'README.txt') -Encoding utf8
Write-Output "Created $application. Distribute the complete folder as a ZIP."
