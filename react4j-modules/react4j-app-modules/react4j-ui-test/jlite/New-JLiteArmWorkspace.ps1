<#
.SYNOPSIS
Prepares one private, throw-away copy of react4j-ui-test for one arm of the J-lite agent trial (plan-372, section 10), and prints how to build and run it.

.DESCRIPTION
The copy lives under $env:TEMP\jlite\<Code>\ and keeps the workspace layout of the module (React4J\react4j-modules\react4j-app-modules\react4j-ui-test), so that
every relative path in the build, including the parent POM chain, resolves as it does in the live tree. The copy leaves out target, .classpath, .project,
.factorypath, .settings, .git, this jlite directory and the module's loose *.log files. Each parent pom.xml that the build resolves to is copied to its
relative position; no pom.xml is edited, and no <relativePath> is touched (an emptied one would make Maven take the parent from the repository and so run a
different build).

The script creates the package directory src\main\java\org\omnaest\react4j\jlite\<Code>\ in the copy. It installs nothing, writes nothing outside
$env:TEMP\jlite\<Code>\, and starts nothing. Beside the module copy it writes two helper scripts, start-app.ps1 and stop-app.ps1, which hold the commands
that were verified end to end. It prints, for the copy: the command that compiles it offline, the command that starts the application on the given port
serving a given screen class, the URL to open, and how to stop the application and delete the copy.

The application of the copy never uses port 3001 (the default of the module's application.yml): the start command passes --server.port. The only other
mention of 3001 in the module is the CORS allow list of CorsWebConfiguration, which does not bind a port.

.PARAMETER Code
The arm code: lower case letters and digits, starting with a letter. It becomes the last segment of the screen package, org.omnaest.react4j.jlite.<Code>,
and the base name of the screenshots.

.PARAMETER Port
The port the application of this copy listens on (1024 to 65535).

.PARAMETER Replace
Removes an existing copy of the same code first. Without it an existing copy is an error.

.PARAMETER SourceRoot
Optional. The root of a React4J checkout (the directory that holds react4j-modules) to copy the module and its parent POMs from, instead of the tree this
script lives in. Use it to build the arms from a clean checkout of committed code (for example a git worktree of origin/master under a short path in
$env:TEMP) and not from the shared live tree, which carries other people's uncommitted work. The copy has the same layout as one made from the live tree.
The script prints the commit of the checkout and warns when it has uncommitted changes; it changes nothing in it. Without this parameter the copy is made
from the live tree, as before.

Either way, the screens that earlier trials left under src\test\java\org\omnaest\react4j\jlite\<code>\ are left out of the copy, so that an arm cannot read
another arm's solution; the harness's own fixtures (the sample and textflex screens) stay.

.EXAMPLE
.\New-JLiteArmWorkspace.ps1 -Code jtest -Port 3109

.EXAMPLE
.\New-JLiteArmWorkspace.ps1 -Code jtest -Port 3109 -SourceRoot C:\Users\me\AppData\Local\Temp\r4k9
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [ValidatePattern('^[a-z][a-z0-9]{1,15}$')]
    [string]$Code,

    [Parameter(Mandatory = $true)]
    [ValidateRange(1024, 65535)]
    [int]$Port,

    [switch]$Replace,

    [string]$SourceRoot
)

$ErrorActionPreference = 'Stop'

$excludedNames = @('.classpath', '.project', '.factorypath', '.settings', '.git')
$javaKeywords = @('abstract', 'assert', 'boolean', 'break', 'byte', 'case', 'catch', 'char', 'class', 'const', 'continue', 'default', 'do', 'double', 'else',
    'enum', 'extends', 'final', 'finally', 'float', 'for', 'goto', 'if', 'implements', 'import', 'instanceof', 'int', 'interface', 'long', 'native', 'new',
    'package', 'private', 'protected', 'public', 'return', 'short', 'static', 'strictfp', 'super', 'switch', 'synchronized', 'this', 'throw', 'throws',
    'transient', 'try', 'void', 'volatile', 'while')
if ($javaKeywords -contains $Code) { throw "the code '$Code' is a Java keyword and cannot be a package name" }

# The module that is copied: the one this script sits in (<module>\jlite), or the same module of the checkout named by -SourceRoot.
$sourceModuleRelativePath = 'react4j-modules\react4j-app-modules\react4j-ui-test'
if ($SourceRoot) {
    $sourceRootPath = [IO.Path]::GetFullPath($SourceRoot).TrimEnd('\')
    $liveModule = Join-Path $sourceRootPath $sourceModuleRelativePath
    if (-not (Test-Path -LiteralPath (Join-Path $liveModule 'pom.xml') -PathType Leaf)) { throw "'$SourceRoot' is not a React4J checkout: there is no pom.xml in '$liveModule'" }
} else {
    $sourceRootPath = $null
    $liveModule = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..')).TrimEnd('\')
    if (-not (Test-Path -LiteralPath (Join-Path $liveModule 'pom.xml') -PathType Leaf)) { throw "no pom.xml in '$liveModule'" }
}

function Test-IsUnder([string]$path, [string]$directory) {
    return $path.StartsWith($directory + '\', [StringComparison]::OrdinalIgnoreCase)
}

# The parent POMs outside the module that Maven reads: the relativePath chain, default ../pom.xml, exactly as the maven-test runbook follows it.
function Get-ParentPomChain([string]$pom) {
    $chain = New-Object Collections.Generic.List[string]
    while ($true) {
        [xml]$document = Get-Content -LiteralPath $pom -Raw
        $parent = $document.project.parent
        if (-not $parent) { break }
        $reference = '../pom.xml'
        if ($parent.PSObject.Properties.Name -contains 'relativePath') { $reference = ([string]$parent.relativePath).Trim() }
        if (-not $reference) { break }
        $candidate = [IO.Path]::GetFullPath([IO.Path]::Combine([IO.Path]::GetDirectoryName($pom), $reference))
        if (Test-Path -LiteralPath $candidate -PathType Container) { $candidate = Join-Path $candidate 'pom.xml' }
        if (-not (Test-Path -LiteralPath $candidate -PathType Leaf)) { break }
        if ($chain.Contains($candidate)) { break }
        $chain.Add($candidate)
        $pom = $candidate
    }
    return $chain
}

$parentPoms = @(Get-ParentPomChain (Join-Path $liveModule 'pom.xml'))

# The copy mirrors the workspace. From the live tree the root is the nearest ancestor holding a .claude directory, else the common ancestor of the module and
# its parent POMs, and the copy then holds the module under React4J\...; from a -SourceRoot checkout the root is the checkout itself, which takes the place of
# that React4J directory, so both kinds of copy have the same layout (and a path short enough for a build).
$mirrorRoot = $null
$copyPrefix = ''
if ($sourceRootPath) {
    $mirrorRoot = $sourceRootPath
    $copyPrefix = 'React4J\'
} else {
    for ($directory = [IO.Path]::GetDirectoryName($liveModule); $directory; $directory = [IO.Path]::GetDirectoryName($directory)) {
        if (Test-Path -LiteralPath (Join-Path $directory '.claude') -PathType Container) { $mirrorRoot = $directory; break }
    }
    if (-not $mirrorRoot) {
        $mirrorRoot = [IO.Path]::GetDirectoryName($liveModule)
        foreach ($pom in $parentPoms) {
            $directory = [IO.Path]::GetDirectoryName($pom)
            while ($directory -and $directory -ne $mirrorRoot -and -not (Test-IsUnder $mirrorRoot $directory)) {
                $directory = [IO.Path]::GetDirectoryName($directory)
            }
            if ($directory) { $mirrorRoot = $directory }
        }
    }
}
$mirrorRoot = $mirrorRoot.TrimEnd('\')
foreach ($pom in $parentPoms) {
    if (-not (Test-IsUnder $pom $mirrorRoot)) { throw "the parent POM '$pom' lies outside '$mirrorRoot', so the copy cannot place it" }
}

# Where a file of the source lies in the copy, relative to the copy's root.
function Get-CopyRelativePath([string]$path) {
    return $copyPrefix + $path.Substring($mirrorRoot.Length + 1)
}

$runRoot = Join-Path ([IO.Path]::GetTempPath()) "jlite\$Code"
$copyModule = Join-Path $runRoot (Get-CopyRelativePath $liveModule)
if (Test-IsUnder $runRoot $liveModule) { throw "the TEMP directory '$runRoot' lies inside the module" }
if ($sourceRootPath -and (Test-IsUnder $runRoot $sourceRootPath)) { throw "the TEMP directory '$runRoot' lies inside the source root '$sourceRootPath'" }

# What the copy is made from, stated so that a trial record shows it: the commit of a checkout, and whether it carries uncommitted work.
$sourceDescription = 'the live tree (uncommitted work of others included)'
if ($sourceRootPath) {
    $sourceDescription = "the checkout '$sourceRootPath'"
    $git = Get-Command git.exe -ErrorAction SilentlyContinue
    if ($git) {
        $commit = (& $git.Source -C $sourceRootPath rev-parse --short HEAD 2>$null)
        $dirty = @(& $git.Source -C $sourceRootPath status --porcelain 2>$null)
        if ($commit) { $sourceDescription += " at commit $commit" }
        if ($dirty.Count -gt 0) {
            Write-Warning "the checkout '$sourceRootPath' has $($dirty.Count) uncommitted change(s); the copy will contain them. Use a clean worktree."
            $sourceDescription += " (WITH $($dirty.Count) uncommitted change(s))"
        } elseif ($commit) {
            $sourceDescription += ' (clean)'
        }
    }
}

if (Test-Path -LiteralPath $runRoot) {
    if (-not $Replace) { throw "'$runRoot' exists already. Delete it, or pass -Replace." }
    # A copy that is still running holds files open; say so rather than leave half of it.
    Remove-Item -LiteralPath $runRoot -Recurse -Force
}

New-Item -ItemType Directory -Force -Path $copyModule | Out-Null

# Left out: target (only the module's own), the IDE and VCS metadata at any depth, this directory, the loose logs of earlier builds in the module root, and the
# screens that earlier trials left in the test sources (an arm must not be able to read another arm's solution; the fixtures the harness tests use stay).
$trialScreensDirectory = Join-Path $liveModule 'src\test\java\org\omnaest\react4j\jlite'
$harnessFixtureScreens = @('sample', 'textflex')
$earlierTrialScreens = @()
if (Test-Path -LiteralPath $trialScreensDirectory -PathType Container) {
    $earlierTrialScreens = @(Get-ChildItem -LiteralPath $trialScreensDirectory -Directory | Where-Object { $_.Name -notin $harnessFixtureScreens } | ForEach-Object { $_.FullName })
}
$excludedDirectories = @((Join-Path $liveModule 'target'), (Join-Path $liveModule 'jlite'), '.settings', '.git') + $earlierTrialScreens
$excludedFiles = @($excludedNames | Where-Object { $_ -notin @('.settings', '.git') }) + @(Get-ChildItem -LiteralPath $liveModule -File -Filter '*.log' | ForEach-Object { $_.FullName })
$robocopyArguments = @($liveModule, $copyModule, '/E', '/NFL', '/NDL', '/NJH', '/NJS', '/NP', '/R:1', '/W:1', '/XD') + $excludedDirectories + @('/XF') + $excludedFiles
& robocopy.exe @robocopyArguments | Out-Null
if ($LASTEXITCODE -ge 8) { throw "robocopy failed with exit code $LASTEXITCODE" }
$global:LASTEXITCODE = 0   # robocopy answers 1 for "files were copied", which is success and must not become the exit code of this script

foreach ($pom in $parentPoms) {
    $target = Join-Path $runRoot (Get-CopyRelativePath $pom)
    New-Item -ItemType Directory -Force -Path ([IO.Path]::GetDirectoryName($target)) | Out-Null
    Copy-Item -LiteralPath $pom -Destination $target
}

$packageDirectory = Join-Path $copyModule "src\main\java\org\omnaest\react4j\jlite\$Code"
New-Item -ItemType Directory -Force -Path $packageDirectory | Out-Null

$package = "org.omnaest.react4j.jlite.$Code"
$log = Join-Path $runRoot 'app.log'
$startScript = Join-Path $runRoot 'start-app.ps1'
$stopScript = Join-Path $runRoot 'stop-app.ps1'

# The two helper scripts hold the commands that were verified end to end; they sit beside the module in the copy's root, not inside it.
$startTemplate = @'
# Starts the application of the J-lite arm '{{CODE}}' in the background on port {{PORT}}, serving one screen class, and returns once it is up.
param(
    [Parameter(Mandatory = $true)]
    [string]$ScreenClass   # the simple name of a class in {{PACKAGE}}, or a fully qualified class name
)
$ErrorActionPreference = 'Stop'
$port = {{PORT}}
$module = '{{MODULE}}'
$log = '{{LOG}}'
$errorLog = '{{ERRORLOG}}'
$fullyQualifiedName = $ScreenClass
if (-not $ScreenClass.Contains('.')) { $fullyQualifiedName = '{{PACKAGE}}.' + $ScreenClass }

if (@(Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue).Count -gt 0) {
    throw "port $port is already in use. Stop the running application first: & '{{STOP}}'"
}
$classFile = Join-Path $module ('target\classes\' + $fullyQualifiedName.Replace('.', '\') + '.class')
if (-not (Test-Path -LiteralPath $classFile)) {
    Write-Output "WARNING: $classFile does not exist. Compile first, or the page will say that the class cannot be loaded."
}
Remove-Item -LiteralPath $log, $errorLog -ErrorAction SilentlyContinue
Set-Location -LiteralPath $module
$process = Start-Process -FilePath mvn.cmd -WindowStyle Hidden -PassThru -RedirectStandardOutput $log -RedirectStandardError $errorLog -ArgumentList '-o', '-B', '-ntp', 'spring-boot:run', ('-Dspring-boot.run.arguments="--spring.profiles.active=jlite --react4j.jlite.screen=' + $fullyQualifiedName + ' --server.port=' + $port + '"')
$deadline = (Get-Date).AddSeconds(180)
while ((Get-Date) -lt $deadline) {
    if ((Test-Path -LiteralPath $log) -and (Select-String -LiteralPath $log -Pattern 'Started MockApplication' -Quiet)) {
        Write-Output "Up: http://localhost:$port/   (serving $fullyQualifiedName; log $log)"
        return
    }
    if ($process.HasExited) { throw "the application ended with exit code $($process.ExitCode) before it was up. See $log" }
    Start-Sleep -Seconds 2
}
throw "the application was not up after 180 seconds. See $log"
'@

$stopTemplate = @'
# Stops the application of the J-lite arm '{{CODE}}' (port {{PORT}}): the listener and the Maven process that started it. Touches nothing else.
$ErrorActionPreference = 'Stop'
$port = {{PORT}}
$marker = '*\jlite\{{CODE}}\*'
$listeners = @(Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue)
if ($listeners.Count -eq 0) { Write-Output "Nothing listens on port $port."; return }
foreach ($listener in $listeners) {
    $process = Get-CimInstance Win32_Process -Filter ('ProcessId=' + $listener.OwningProcess)
    if (-not $process) { continue }
    $parent = Get-CimInstance Win32_Process -Filter ('ProcessId=' + $process.ParentProcessId)
    if ($parent -and $parent.CommandLine -like $marker) { $target = $parent }
    elseif ($process.CommandLine -like $marker) { $target = $process }
    else { throw "process $($process.ProcessId) on port $port does not belong to this copy ($marker); not stopped" }
    & taskkill.exe /T /F /PID $target.ProcessId | Out-Null
}
for ($i = 0; $i -lt 20 -and @(Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue).Count -gt 0; $i++) { Start-Sleep -Milliseconds 500 }
if (@(Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue).Count -gt 0) { throw "port $port is still in use" }
Write-Output "Stopped; port $port is free."
'@

function Expand-Template([string]$template) {
    return $template.Replace('{{CODE}}', $Code).Replace('{{PORT}}', [string]$Port).Replace('{{PACKAGE}}', $package).Replace('{{MODULE}}', $copyModule).Replace('{{LOG}}', $log).Replace('{{ERRORLOG}}', (Join-Path $runRoot 'app.err.log')).Replace('{{STOP}}', $stopScript)
}
Set-Content -LiteralPath $startScript -Value (Expand-Template $startTemplate) -Encoding UTF8
Set-Content -LiteralPath $stopScript -Value (Expand-Template $stopTemplate) -Encoding UTF8

Write-Output "J-lite arm workspace for '$Code' is ready."
Write-Output ''
Write-Output "Made from                 : $sourceDescription"
Write-Output "Earlier trial screens    : $($earlierTrialScreens.Count) left out of the copy"
Write-Output "Copy of react4j-ui-test  : $copyModule"
Write-Output "Put your screen class in : $packageDirectory"
Write-Output "Its package              : $package"
Write-Output "Port                     : $Port"
Write-Output ''
Write-Output '1. Compile offline (writes only the copy''s target directory):'
Write-Output "   Set-Location -LiteralPath '$copyModule'; mvn.cmd -o -B -ntp compile"
Write-Output ''
Write-Output '2. Start the application in the background, serving your screen class on the port (after a successful compile; returns when it is up, or fails with the reason):'
Write-Output "   & '$startScript' -ScreenClass <YourScreenClass>"
Write-Output "   It runs: mvn -o spring-boot:run in the copy with --spring.profiles.active=jlite --react4j.jlite.screen=$package.<YourScreenClass> --server.port=$Port"
Write-Output "   Its log: $log. If the class is missing or of the wrong type, the page shows a red message naming the problem."
Write-Output ''
Write-Output '3. Open:'
Write-Output "   http://localhost:$Port/"
Write-Output ''
Write-Output '4. After changing the class: stop, compile, start again.'
Write-Output ''
Write-Output '5. Stop the application (only this copy''s process; refuses anything else on the port):'
Write-Output "   & '$stopScript'"
Write-Output ''
Write-Output '6. Delete the copy when it is no longer needed (stop the application first):'
Write-Output "   Remove-Item -LiteralPath '$runRoot' -Recurse -Force"

