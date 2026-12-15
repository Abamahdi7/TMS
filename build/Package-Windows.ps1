param(
    [Parameter(Mandatory)] [string] $Destination,
    [switch] $Offline,
    [string] $ProjectDirectory
)

$ErrorActionPreference = 'Stop'
$project = if ($ProjectDirectory) { (Resolve-Path -LiteralPath $ProjectDirectory).Path } else { Split-Path -Parent $PSScriptRoot }
$output = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($Destination)
New-Item -ItemType Directory -Force $output | Out-Null
$setup = Join-Path $output 'TMS Beta Setup.exe'
if (Test-Path -LiteralPath $setup) { throw "Installer already exists at $setup" }

$maven = (Get-Command mvn.cmd -ErrorAction Stop).Source
$jpackage = Join-Path $env:JAVA_HOME 'bin/jpackage.exe'
$jar = Join-Path $env:JAVA_HOME 'bin/jar.exe'
$null = Get-Command candle.exe, light.exe -ErrorAction Stop
Push-Location $project
try {
    $version = ([xml](Get-Content -LiteralPath 'pom.xml' -Raw)).project.version
    $icon = Join-Path $project 'src/main/resources/com/tms/view/branding/tms.ico'
    $work = Join-Path $project ('target/windows-' + [guid]::NewGuid().ToString('N'))
    $inputDir = Join-Path $work 'input'
    $database = Join-Path $inputDir 'database'
    New-Item -ItemType Directory -Force $database | Out-Null
    $classpath = Join-Path $work 'classpath.txt'
    $mavenFlags = @('-B', '-ntp')
    if ($Offline) { $mavenFlags += '-o' }
    & $maven @mavenFlags test org.apache.maven.plugins:maven-dependency-plugin:3.7.0:build-classpath "-DincludeScope=runtime" "-Dmdep.outputFile=$classpath"
    if ($LASTEXITCODE) { throw "Maven exited with code $LASTEXITCODE" }

    foreach ($dependency in (Get-Content -LiteralPath $classpath -Raw).Trim().Split([IO.Path]::PathSeparator)) {
        if ($dependency -notmatch 'javafx-' -or $dependency -match '-win\.jar$') {
            Copy-Item -LiteralPath $dependency -Destination $inputDir
        }
    }
    Copy-Item -Path 'src/main/resources/db/*.sql','src/main/resources/db/SETUP.md' -Destination $database
    @(
        'url=jdbc:mysql://127.0.0.1:3306/tms?serverTimezone=UTC'
        'user=tms_app'
        'password=REPLACE_WITH_YOUR_MYSQL_PASSWORD'
    ) | Set-Content -LiteralPath (Join-Path $database 'database.properties.example') -Encoding ASCII

    & $jar --create --file (Join-Path $inputDir 'tms.jar') -C target/classes .
    if ($LASTEXITCODE) { throw "JAR creation exited with code $LASTEXITCODE" }
    $name = 'TMS (Beta)'
    $modules = 'java.desktop,java.sql,java.naming,java.prefs,java.logging,java.management,java.xml,java.scripting,jdk.unsupported,jdk.crypto.ec'
    $imageArgs = @(
        '--type','app-image','--name',$name,'--app-version',$version,'--icon',$icon,'--dest',$work,
        '--input',$inputDir,'--main-jar','tms.jar','--main-class','com.tms.WindowsLauncher',
        '--add-modules',$modules
    )
    & $jpackage @imageArgs
    if ($LASTEXITCODE) { throw "Application image creation exited with code $LASTEXITCODE" }

    $installerArgs = @(
        '--type','exe','--name',$name,'--app-version',$version,'--vendor','TMS','--icon',$icon,
        '--app-image',(Join-Path $work $name),'--dest',$work,'--win-per-user-install','--win-dir-chooser',
        '--win-menu','--win-menu-group',$name,'--win-shortcut','--win-upgrade-uuid','c4a0bdad-f4f2-4ea0-b4c2-e2f6e39ba5d6'
    )
    & $jpackage @installerArgs
    if ($LASTEXITCODE) { throw "Installer creation exited with code $LASTEXITCODE" }
    Move-Item -LiteralPath (Join-Path $work "$name-$version.exe") -Destination $setup
    Write-Output $setup
} finally {
    Pop-Location
}