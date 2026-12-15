$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path.TrimEnd('\') + '\'
$sandbox = $root + 'build\idea-sandbox'
$wrapper = $root + 'gradle\wrapper\gradle-wrapper.jar'

function Test-Contains([string]$text, [string]$part) {
    $text.IndexOf($part, [StringComparison]::OrdinalIgnoreCase) -ge 0
}

$all = @(Get-CimInstance Win32_Process | Where-Object { $_.CommandLine })
$byId = @{}
$all | ForEach-Object { $byId[$_.ProcessId] = $_ }

$targets = @($all | Where-Object {
    $cmd = $_.CommandLine.Replace('/', '\')
    (Test-Contains $cmd $sandbox) -or ((Test-Contains $cmd $wrapper) -and ($cmd -match 'run\w*Ide'))
})

$makeParents = @($targets | ForEach-Object {
    $parent = $byId[$_.ParentProcessId]
    for ($depth = 0; $parent -and $depth -lt 10; $depth++) {
        if ($parent.Name -match '^g?make(\.exe)?$' -and $parent.CommandLine -match 'run-(ide|rider)') { $parent }
        $parent = $byId[$parent.ParentProcessId]
    }
})

$targets + $makeParents | Sort-Object ProcessId -Unique | ForEach-Object {
    Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue
}
