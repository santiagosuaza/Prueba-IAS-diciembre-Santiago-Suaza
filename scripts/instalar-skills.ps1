# Copia los skills y settings de Claude Code de _claude\ a .claude\ (ejecutar una vez desde la raíz del kit).
$raiz = Split-Path -Parent $PSScriptRoot
New-Item -ItemType Directory -Force -Path "$raiz\.claude" | Out-Null
Copy-Item -Path "$raiz\_claude\*" -Destination "$raiz\.claude" -Recurse -Force
Write-Host "Skills instalados en $raiz\.claude\skills:" -ForegroundColor Green
Get-ChildItem "$raiz\.claude\skills" -Directory | ForEach-Object { "  - " + $_.Name }
