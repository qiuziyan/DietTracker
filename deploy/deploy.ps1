# =============================================================
# 饮食身体追踪系统 - 一键构建 + 上传 + 重启（Windows PowerShell）
# 用法： .\deploy\deploy.ps1            # 构建 + 上传 + 重启
#        .\deploy\deploy.ps1 -SkipBuild # 直接上传现有产物并重启
# =============================================================
param([switch]$SkipBuild)

$ErrorActionPreference = 'Stop'
$root    = Split-Path -Parent $PSScriptRoot
$backend = Join-Path $root 'backend'
$front   = Join-Path $root 'frontend'
$out     = Join-Path $root 'deploy'
$key     = "$env:USERPROFILE\.ssh\id_ed25519"
$server  = 'root@47.98.63.202'
$ssh     = @('-i', $key, '-o', 'BatchMode=yes')

if (-not $SkipBuild) {
    Write-Host '==> 构建后端...' -ForegroundColor Cyan
    $jdk = 'F:\ChatGPT\Project\.tools\jdk17\jdk-17.0.13+11'
    $mvn = 'F:\ChatGPT\Project\.tools\maven\apache-maven-3.9.9\bin\mvn.cmd'
    $env:JAVA_HOME = $jdk
    & $mvn -B -q -DskipTests -f (Join-Path $backend 'pom.xml') package
    if ($LASTEXITCODE -ne 0) { throw '后端构建失败' }

    Write-Host '==> 构建前端...' -ForegroundColor Cyan
    Push-Location $front; try { npm run build; if ($LASTEXITCODE -ne 0) { throw '前端构建失败' } } finally { Pop-Location }
}

Write-Host '==> 打包前端...' -ForegroundColor Cyan
$tgz = Join-Path $out 'diet-dist.tar.gz'
Remove-Item $tgz -Force -ErrorAction SilentlyContinue
tar.exe -czf $tgz -C (Join-Path $front 'dist') .

Write-Host '==> 上传...' -ForegroundColor Cyan
$jar = Join-Path $backend 'target\diet-tracker-1.0.0.jar'
scp @ssh $jar "${server}:/tmp/diet-tracker-1.0.0.jar"
scp @ssh $tgz "${server}:/tmp/diet-dist.tar.gz"
if ($LASTEXITCODE -ne 0) { throw '上传失败' }

Write-Host '==> 部署并重启...' -ForegroundColor Cyan
$remote = @'
set -e
mv -f /tmp/diet-tracker-1.0.0.jar /opt/diet-tracker/backend/diet-tracker-1.0.0.jar
rm -rf /opt/diet-tracker/www/diet/*
tar -xzf /tmp/diet-dist.tar.gz -C /opt/diet-tracker/www/diet
chmod -R 755 /opt/diet-tracker/www/diet
rm -f /tmp/diet-tracker-1.0.0.jar /tmp/diet-dist.tar.gz
systemctl restart diet-tracker
for i in $(seq 1 30); do
  sleep 1
  code=$(curl -s -m 2 -o /dev/null -w '%{http_code}' http://127.0.0.1:8081/api/ai/status || true)
  if [ "$code" = "200" ] || [ "$code" = "401" ]; then break; fi
done
echo "backend_local=$code"
systemctl is-active diet-tracker
curl -s -m 5 -o /dev/null -w "diet_root=%{http_code}\n" http://127.0.0.1/diet/
curl -s -m 5 -o /dev/null -w "diet_api=%{http_code}\n" http://127.0.0.1/diet/api/ai/status
curl -s -m 5 -o /dev/null -w "old_root=%{http_code}\n" http://127.0.0.1/
'@
$remote = $remote -replace "`r`n", "`n"
$b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($remote))
& ssh @ssh $server "echo $b64 | base64 -d > /tmp/diet_deploy.sh && bash /tmp/diet_deploy.sh && rm -f /tmp/diet_deploy.sh"
Write-Host '==> 完成: http://47.98.63.202/diet/' -ForegroundColor Green