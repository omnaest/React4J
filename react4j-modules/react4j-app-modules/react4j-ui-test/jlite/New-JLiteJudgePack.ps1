<#
.SYNOPSIS
  Plan-372 K9-O: builds the blind folders of a judge panel from a folder of J-lite captures.

.DESCRIPTION
  For every judge it writes one folder holding ONLY images:
    pair-<id>-X-desktop.png, pair-<id>-X-phone.png, pair-<id>-Y-desktop.png, pair-<id>-Y-phone.png   (per pair)
    single-<n>-desktop.png, single-<n>-phone.png                                                       (per single screen)
  and, for a code whose capture folder holds <code>-phone-detail<Suffix>.png (plan-372 section 39: the phone after the first entry
  name was tapped), also pair-<id>-X-phone-detail.png / pair-<id>-Y-phone-detail.png / single-<n>-phone-detail.png, under the same
  neutral naming and metadata rules. A code without that image (a screen with no list) gets none, and nothing else changes.
  Which of the two codes of a pair is X and which is Y is drawn at random per judge and pair, and the numbers of the single
  screens are a random permutation per judge. The mapping (judge, pair, X/Y -> code; judge, single number -> code) is written to
  ONE manifest.json at the root of the output, next to the judge folders and never inside one.

  A judge folder holds no code, no path and no manifest: the file names carry the pair id (chosen by the caller) and X/Y or a
  number, the images are byte copies of the captures, and every copied PNG is checked for text, EXIF and other metadata chunks
  that could carry a name or a path (the script stops if one has any). The output must lie under %TEMP%, outside every project
  tree, so that no CLAUDE.md is injected into a judge that reads it.

  The draws are deterministic for a seed: the script uses its own 32-bit generator (not System.Random), so the same inputs give the
  same folders and manifest on every run and every PowerShell edition. Draw order: for each judge in turn, one coin per pair in the
  order given (X/Y), then one Fisher-Yates shuffle of the singles in the order given.

.PARAMETER CaptureFolder
  The folder with <code>-desktop<Suffix>.png and <code>-phone<Suffix>.png for every code used.

.PARAMETER Suffix
  '-full' for the full-length captures, '' (the default) for the viewport captures, so it also works on React4J/docs/jlite.
  Quote it ('-full'), or give the switch -Full instead, which a command line cannot mistake for a parameter name.

.PARAMETER Full
  The same as -Suffix '-full'.

.PARAMETER Pairs
  Pairs to compare, each as '<id>=<codeA>,<codeB>', e.g. 's1=kqv,kfm'. Several: an array, or one string separated by ';'.

.PARAMETER Singles
  Codes of screens that are scored on their own (dashboards), as an array or one string separated by ',' or ';'.

.PARAMETER JudgeCount
  How many judge folders to build.

.PARAMETER Seed
  Integer seed of the draws.

.PARAMETER OutputRoot
  The folder to create, under %TEMP%. It must not exist, or be empty, unless -Force is given (which deletes it first).

.EXAMPLE
  .\New-JLiteJudgePack.ps1 -CaptureFolder C:\W\workspace\React4J\docs\k9o\k9 -Full -Pairs 's1=kqv,kfm;m1=kcw,ksd' -Singles kxe,kuy -JudgeCount 3 -Seed 42 -OutputRoot $env:TEMP\k9o\panel\k9
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][string]$CaptureFolder,
    [string]$Suffix = '',
    [switch]$Full,
    [string[]]$Pairs = @(),
    [string[]]$Singles = @(),
    [Parameter(Mandatory = $true)][int]$JudgeCount,
    [Parameter(Mandatory = $true)][int]$Seed,
    [Parameter(Mandatory = $true)][string]$OutputRoot,
    [switch]$Force
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

if ($Full) { $Suffix = '-full' }

$ForbiddenPngChunks = @('tEXt', 'iTXt', 'zTXt', 'eXIf')

function Get-PngChunkTypes {
    param([string]$Path)
    $bytes = [System.IO.File]::ReadAllBytes($Path)
    $signature = 137, 80, 78, 71, 13, 10, 26, 10
    if ($bytes.Length -lt 8) { throw "$Path is not a PNG file" }
    for ($i = 0; $i -lt 8; $i++) {
        if ($bytes[$i] -ne $signature[$i]) { throw "$Path is not a PNG file" }
    }
    $types = New-Object System.Collections.Generic.List[string]
    $position = 8
    while ($position + 8 -le $bytes.Length) {
        $length = ([int64]$bytes[$position] * 16777216) + ([int64]$bytes[$position + 1] * 65536) + ([int64]$bytes[$position + 2] * 256) + [int64]$bytes[$position + 3]
        $types.Add([System.Text.Encoding]::ASCII.GetString($bytes, $position + 4, 4))
        $position += 12 + $length
    }
    return , $types.ToArray()
}

# A 32-bit linear congruential generator of our own, so that a seed means the same draws on every runtime.
$script:State = [int64](([int64]$Seed % 4294967296 + 4294967296) % 4294967296)
function Get-NextDraw {
    $script:State = ($script:State * 1664525 + 1013904223) % 4294967296
    return [int64][math]::Floor($script:State / 65536)   # the high 16 bits
}
for ($i = 0; $i -lt 8; $i++) { [void](Get-NextDraw) }

# ---- inputs

if ($JudgeCount -lt 1) { throw 'JudgeCount must be at least 1' }
$captures = (Resolve-Path -LiteralPath $CaptureFolder).Path

$pairList = @()
foreach ($entry in (($Pairs -join ';') -split ';')) {
    $text = $entry.Trim()
    if ($text.Length -eq 0) { continue }
    if ($text -notmatch '^([A-Za-z0-9-]+)=([A-Za-z0-9]+),([A-Za-z0-9]+)$') { throw "a pair must look like 'id=codeA,codeB', not '$text'" }
    $pairList += [pscustomobject]@{ Id = $Matches[1]; A = $Matches[2]; B = $Matches[3] }
}
$singleList = @()
foreach ($entry in (($Singles -join ',') -split '[,;]')) {
    $text = $entry.Trim()
    if ($text.Length -eq 0) { continue }
    if ($text -notmatch '^[A-Za-z0-9]+$') { throw "a single screen is named by its code, not '$text'" }
    $singleList += $text
}
if ($pairList.Count -eq 0 -and $singleList.Count -eq 0) { throw 'nothing to build: give at least one pair or one single screen' }
$ids = @($pairList | ForEach-Object { $_.Id })
if (($ids | Select-Object -Unique).Count -ne $ids.Count) { throw 'pair ids must be unique' }
$allCodes = @($pairList | ForEach-Object { $_.A; $_.B }) + $singleList
if ((@($allCodes | Select-Object -Unique)).Count -ne $allCodes.Count) { throw 'a code may appear once only, in one pair or as one single screen' }

foreach ($code in $allCodes) {
    foreach ($view in 'desktop', 'phone') {
        $source = Join-Path $captures ($code + '-' + $view + $Suffix + '.png')
        if (-not (Test-Path -LiteralPath $source)) { throw "missing capture: $source" }
        $chunks = Get-PngChunkTypes -Path $source
        $bad = @($chunks | Where-Object { $ForbiddenPngChunks -contains $_ })
        if ($bad.Count -gt 0) { throw "the capture $source carries metadata chunks ($($bad -join ', ')) that could name a code or a path" }
    }
}

# The phone-detail capture is optional per code: it exists only for a screen with a list of entries.
function Get-PhoneDetailSource {
    param([string]$Code)
    $candidate = Join-Path $captures ($Code + '-phone-detail' + $Suffix + '.png')
    if (Test-Path -LiteralPath $candidate) { return $candidate }
    return $null
}
$phoneDetailCodes = @()
foreach ($code in $allCodes) {
    $detail = Get-PhoneDetailSource -Code $code
    if ($detail) {
        $bad = @((Get-PngChunkTypes -Path $detail) | Where-Object { $ForbiddenPngChunks -contains $_ })
        if ($bad.Count -gt 0) { throw "the capture $detail carries metadata chunks ($($bad -join ', ')) that could name a code or a path" }
        $phoneDetailCodes += $code
    }
}

# ---- output location: under %TEMP%, empty

$tempRoot = [System.IO.Path]::GetFullPath($env:TEMP).TrimEnd('\') + '\'
$output = [System.IO.Path]::GetFullPath($OutputRoot).TrimEnd('\')
if (-not ($output + '\').StartsWith($tempRoot, [System.StringComparison]::OrdinalIgnoreCase)) { throw "the output must lie under $env:TEMP (outside every project tree), not at $output" }
if (Test-Path -LiteralPath $output) {
    if ($Force) { Remove-Item -LiteralPath $output -Recurse -Force }
    elseif (@(Get-ChildItem -LiteralPath $output -Force).Count -gt 0) { throw "$output exists and is not empty (use -Force to rebuild it)" }
}
New-Item -ItemType Directory -Path $output -Force | Out-Null

# ---- build

$judges = @()
for ($judge = 1; $judge -le $JudgeCount; $judge++) {
    $folder = Join-Path $output ('judge-' + $judge)
    New-Item -ItemType Directory -Path $folder | Out-Null
    $pairMap = [ordered]@{}
    foreach ($pair in $pairList) {
        $swap = (Get-NextDraw) % 2
        if ($swap -eq 0) { $x = $pair.A; $y = $pair.B } else { $x = $pair.B; $y = $pair.A }
        $pairMap[$pair.Id] = [ordered]@{ X = $x; Y = $y }
        foreach ($side in @(@('X', $x), @('Y', $y))) {
            foreach ($view in 'desktop', 'phone') {
                Copy-Item -LiteralPath (Join-Path $captures ($side[1] + '-' + $view + $Suffix + '.png')) -Destination (Join-Path $folder ('pair-' + $pair.Id + '-' + $side[0] + '-' + $view + '.png'))
            }
            if ($phoneDetailCodes -contains $side[1]) {
                Copy-Item -LiteralPath (Get-PhoneDetailSource -Code $side[1]) -Destination (Join-Path $folder ('pair-' + $pair.Id + '-' + $side[0] + '-phone-detail.png'))
            }
        }
    }
    $order = @($singleList)
    for ($i = $order.Count - 1; $i -ge 1; $i--) {
        $j = (Get-NextDraw) % ($i + 1)
        $held = $order[$i]; $order[$i] = $order[$j]; $order[$j] = $held
    }
    $singleMap = [ordered]@{}
    for ($n = 0; $n -lt $order.Count; $n++) {
        $number = $n + 1
        $singleMap[[string]$number] = $order[$n]
        foreach ($view in 'desktop', 'phone') {
            Copy-Item -LiteralPath (Join-Path $captures ($order[$n] + '-' + $view + $Suffix + '.png')) -Destination (Join-Path $folder ('single-' + $number + '-' + $view + '.png'))
        }
        if ($phoneDetailCodes -contains $order[$n]) {
            Copy-Item -LiteralPath (Get-PhoneDetailSource -Code $order[$n]) -Destination (Join-Path $folder ('single-' + $number + '-phone-detail.png'))
        }
    }
    $judges += [ordered]@{ judge = $judge; folder = ('judge-' + $judge); pairs = $pairMap; singles = $singleMap }
}

# ---- check what a judge can see

foreach ($judgeFolder in (Get-ChildItem -LiteralPath $output -Directory)) {
    foreach ($file in (Get-ChildItem -LiteralPath $judgeFolder.FullName -Force)) {
        if ($file.Name -notmatch '^(pair-[A-Za-z0-9-]+-[XY]|single-[0-9]+)-(desktop|phone|phone-detail)\.png$') { throw "unexpected file in a judge folder: $($file.FullName)" }
        foreach ($code in $allCodes) {
            if ($file.Name -match [regex]::Escape($code)) { throw "the file name $($file.Name) carries the code $code" }
        }
        $bad = @((Get-PngChunkTypes -Path $file.FullName) | Where-Object { $ForbiddenPngChunks -contains $_ })
        if ($bad.Count -gt 0) { throw "$($file.FullName) carries metadata chunks: $($bad -join ', ')" }
    }
}

# ---- the manifest, beside the judge folders and never inside one

$manifest = [ordered]@{
    tool         = 'New-JLiteJudgePack.ps1'
    seed         = $Seed
    suffix       = $Suffix
    captureFolder = $captures
    judgeCount   = $JudgeCount
    phoneDetailCodes = @($phoneDetailCodes)
    judges       = $judges
}
$manifestPath = Join-Path $output 'manifest.json'
$json = $manifest | ConvertTo-Json -Depth 8
[System.IO.File]::WriteAllText($manifestPath, $json, (New-Object System.Text.UTF8Encoding($false)))

Write-Output "judge packs: $output"
foreach ($judgeFolder in (Get-ChildItem -LiteralPath $output -Directory | Sort-Object Name)) {
    $names = (Get-ChildItem -LiteralPath $judgeFolder.FullName | Sort-Object Name | ForEach-Object { $_.Name }) -join ' '
    Write-Output ("{0}: {1}" -f $judgeFolder.Name, $names)
}
Write-Output "manifest: $manifestPath"
