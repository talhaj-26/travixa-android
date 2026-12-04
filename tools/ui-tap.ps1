param(
    [Parameter(Mandatory = $true)][string]$Text,
    [string]$Adb = $(if ($env:ADB_PATH) { $env:ADB_PATH } else { 'adb' }),
    [switch]$Exact
)

$ErrorActionPreference = 'Stop'
& $Adb shell uiautomator dump /sdcard/ui.xml | Out-Null
& $Adb pull /sdcard/ui.xml "$env:TEMP\travixa-ui.xml" | Out-Null

[xml]$doc = Get-Content "$env:TEMP\travixa-ui.xml"
$nodes = $doc.SelectNodes('//node')
$match = $null
foreach ($node in $nodes) {
    $nodeText = $node.GetAttribute('text')
    $desc = $node.GetAttribute('content-desc')
    $id = $node.GetAttribute('resource-id')
    if ($Exact) {
        if ($nodeText -eq $Text -or $desc -eq $Text -or $id -eq $Text) { $match = $node; break }
    } else {
        if ($nodeText -like "*$Text*" -or $desc -like "*$Text*" -or $id -like "*$Text*") { $match = $node; break }
    }
}

if ($null -eq $match) {
    Write-Output "NOT_FOUND: $Text"
    exit 2
}

$bounds = $match.GetAttribute('bounds')
$numbers = [regex]::Matches($bounds, '\d+') | ForEach-Object { [int]$_.Value }
$x = [int](($numbers[0] + $numbers[2]) / 2)
$y = [int](($numbers[1] + $numbers[3]) / 2)
Write-Output "TAP $x $y ($bounds) text=$($match.GetAttribute('text')) id=$($match.GetAttribute('resource-id'))"
& $Adb shell input tap $x $y
