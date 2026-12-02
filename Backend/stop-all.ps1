$ports = @(8761, 8083, 8089)
$stopped = @()

foreach ($port in $ports) {
    $connections = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
    $procIds = $connections | Select-Object -ExpandProperty OwningProcess -Unique
    foreach ($procId in $procIds) {
        if (-not $procId) { continue }
        $proc = Get-Process -Id $procId -ErrorAction SilentlyContinue
        if ($proc) {
            Stop-Process -Id $procId -Force -ErrorAction SilentlyContinue
            $stopped += [PSCustomObject]@{ Port = $port; PID = $procId; Name = $proc.ProcessName }
            Write-Output "Arrete: port=$port pid=$procId nom=$($proc.ProcessName)"
        }
    }
}

if ($stopped.Count -eq 0) {
    Write-Output "Aucun processus en ecoute sur les ports 8761, 8083, 8089."
}
