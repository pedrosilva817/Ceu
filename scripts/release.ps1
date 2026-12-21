<#
Publishes a new version of Céu as a GitHub release, which the app's "Check for updates" picks up.

Usage (from the repository root):
    .\scripts\release.ps1 -Notes "What changed in this version"

Before running: bump appVersionName in app/build.gradle.kts and commit. The release tag is
"v<versionName>". The APK is signed with this machine's debug key, so phones that installed
an APK built on this machine can update it in place. The APK is the optimised release build
(R8, not debuggable), which is much smoother than a debug build.
#>
param(
    [string]$Notes = "",
    [string]$JavaHome = "$env:USERPROFILE\.ceu-build\jdk\jdk-17.0.21.1+2"
)
# Native tools (git, gh, gradle) write progress to stderr, which Windows PowerShell 5.1 turns into
# errors under "Stop"; exit codes are checked explicitly instead.
$ErrorActionPreference = "Continue"
Set-Location (Split-Path $PSScriptRoot -Parent)

$gradle = Get-Content app\build.gradle.kts -Raw
if ($gradle -notmatch 'val appVersionName = "([^"]+)"') { throw "appVersionName not found in app/build.gradle.kts" }
$version = $Matches[1]
$tag = "v$version"

if (git status --porcelain) { throw "Commit your changes before releasing." }
gh release view $tag *> $null
if ($LASTEXITCODE -eq 0) { throw "Release $tag already exists. Bump appVersionName first." }

if (Test-Path $JavaHome) { $env:JAVA_HOME = $JavaHome; $env:Path = "$JavaHome\bin;$env:Path" }
.\gradlew.bat testDebugUnitTest assembleRelease --console=plain -q
if ($LASTEXITCODE -ne 0) { throw "Build failed." }

New-Item -ItemType Directory -Force build\release | Out-Null
$apk = "build\release\ceu-$version.apk"
Copy-Item app\build\outputs\apk\release\app-release.apk $apk -Force

git push
if ($LASTEXITCODE -ne 0) { throw "git push failed." }
if (-not $Notes) { $Notes = "Céu $version" }
# Notes go through a file: Windows PowerShell mangles quotes in native arguments.
$notesFile = New-TemporaryFile
[System.IO.File]::WriteAllText($notesFile, $Notes, (New-Object System.Text.UTF8Encoding $false))
gh release create $tag $apk --title "Céu $version" --notes-file $notesFile
Remove-Item $notesFile
if ($LASTEXITCODE -ne 0) { throw "gh release create failed." }
Write-Host "Published $tag with $apk"
