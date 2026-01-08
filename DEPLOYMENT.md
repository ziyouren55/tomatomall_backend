# TomatoMall 后端部署指南

## 环境配置

本项目支持多环境配置，默认使用开发环境。

### 配置文件说明

- `application.yml` - 主配置文件，设置默认profile为dev
- `application-dev.yml` - 开发环境配置
- `application-prod.yml` - 生产环境配置

### 启动不同环境

#### 开发环境（默认）
```bash
# 使用默认配置（开发环境）
java -jar target/TomatoMall-0.0.1-SNAPSHOT.jar

# 或显式指定
java -jar target/TomatoMall-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev
```

#### 生产环境
```bash
java -jar target/TomatoMall-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod
```

#### 测试环境（如果需要）
```bash
java -jar target/TomatoMall-0.0.1-SNAPSHOT.jar --spring.profiles.active=test
```

### 环境变量覆盖

你也可以使用环境变量或系统属性来覆盖配置：

```bash
# 使用环境变量
export SPRING_DATASOURCE_URL="jdbc:mysql://prod-server:3306/prod_db"
export SPRING_DATASOURCE_USERNAME="prod_user"
export SPRING_DATASOURCE_PASSWORD="prod_pass"

java -jar target/TomatoMall-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod
```

### 数据库配置

#### 开发环境
- 数据库：`TomatoMall`
- 端口：`3306`（默认MySQL端口）
- 用户名/密码：按需配置

#### 生产环境
请在 `application-prod.yml` 中修改以下配置：
- 数据库URL和端口
- 数据库用户名和密码
- 其他生产环境特有的配置

```yaml
spring:
  datasource:
    url: jdbc:mysql://your-prod-host:your-prod-port/your-prod-db
    username: your-prod-username
    password: your-prod-password
```

### 注意事项

1. **生产环境数据库**：确保生产数据库已创建并有正确的权限
2. **备份**：部署前备份生产数据库
3. **安全**：生产环境使用强密码，避免使用root用户
4. **连接池**：生产环境可能需要调整连接池配置
5. **Redis**：确保生产环境有Redis服务

### 故障排除

如果遇到数据库连接问题：
1. 检查数据库服务是否运行
2. 验证连接字符串
3. 确认用户权限
4. 查看应用日志
