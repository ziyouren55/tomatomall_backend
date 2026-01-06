# 设置 Java 17 环境变量
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17.0.13.11-hotspot"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"

# 获取脚本所在目录
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path

# 切换到后端目录
Set-Location -Path $scriptDir

# 启动后端
Write-Host "Starting TomatoMall Backend..."
Write-Host "Current Directory: $(Get-Location)"
Write-Host "Java Version:"
java -version
Write-Host "`nStarting Spring Boot application..."
mvn spring-boot:run
