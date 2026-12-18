param([string]$JdkPath = '')
$ErrorActionPreference = 'Stop'
if (-not $JdkPath) { $JdkPath = Split-Path (Split-Path (Get-Command javac).Source) }
$compiler = Join-Path $JdkPath 'bin\javac.exe'
$jarTool = Join-Path $JdkPath 'bin\jar.exe'
$classes = Join-Path $PSScriptRoot ('.build/classes-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $classes -Force | Out-Null
$gson = Join-Path $PSScriptRoot 'lib\gson-2.11.0.jar'
$sources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'src\main\java') -Recurse -Filter '*.java' | ForEach-Object FullName)
& $compiler -encoding UTF-8 --release 17 --add-modules jdk.httpserver -cp $gson -d $classes @sources
if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed.' }
$web = New-Item -ItemType Directory -Path (Join-Path $classes 'web')
foreach ($asset in 'index.html','app.js','i18n.js','style.css') {
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot "src/main/resources/web/$asset") -Destination $web.FullName
}
$manifest = Join-Path $PSScriptRoot '.build\MANIFEST.MF'
@('Manifest-Version: 1.0', 'Main-Class: app.hoh2.Main', 'Class-Path: lib/gson-2.11.0.jar', '') | Set-Content -LiteralPath $manifest -Encoding ascii
& $jarTool --create --file (Join-Path $PSScriptRoot 'HoH2SaveEditor.jar') --manifest $manifest -C $classes .
if ($LASTEXITCODE -ne 0) { throw 'JAR packaging failed.' }
# Remove only the fresh compiler output for this build.
if ((Split-Path $classes -Parent) -eq (Join-Path $PSScriptRoot '.build') -and (Split-Path $classes -Leaf) -match '^classes-[0-9a-f]{32}$') {
    Remove-Item -LiteralPath $classes -Recurse -Force
}
Write-Output 'Built HoH2SaveEditor.jar. Run: java -jar HoH2SaveEditor.jar'
