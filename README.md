# monitor-server-java

MonitorX 监控后端 **Java + MySQL** 实现，HTTP API 与 Node 版 `monitor-server`（MongoDB）**兼容**，便于 `monitor-admin` 与 SDK 接入。

原 Node 项目 **无需修改**，两个服务可并存。

## 技术栈

- Java 17
- Spring Boot 3.2
- Spring Data JPA
- MySQL 8.x

## 端口

| 服务 | 默认端口 | 数据库 |
|------|----------|--------|
| monitor-server（Node） | 3000 | MongoDB |
| **monitor-server-java** | **3001** | **MySQL** |

## 1. 安装 MySQL

**Docker（推荐，与 Node 版 Mongo 并存）：**

```bash
# 在 fe-monitor 根目录
docker compose up -d mysql
```

默认：`127.0.0.1:3306`，库 `fe_monitor`，用户 `root` / 密码 `root`（与 `application.yml` 默认一致）。

**本机 MySQL：**

1. 安装 MySQL 8，记住 root 密码  
2. 执行初始化脚本（可选，JPA 也会自动建表）：

```bash
mysql -u root -p < sql/schema.sql
```

或手动创建库：

```sql
CREATE DATABASE fe_monitor DEFAULT CHARACTER SET utf8mb4;
```

## 2. 配置连接

编辑 `src/main/resources/application.yml`，或设置环境变量：

```bash
export MYSQL_HOST=127.0.0.1
export MYSQL_PORT=3306
export MYSQL_DATABASE=fe_monitor
export MYSQL_USER=root
export MYSQL_PASSWORD=你的密码
export PORT=3001
```

## 3. 启动

需本机已安装 **JDK 17+** 与 **Maven**：

```bash
cd monitor-server-java
mvn spring-boot:run
```

或打包后运行：

```bash
mvn -q -DskipTests package
java -jar target/monitor-server-java-1.0.0.jar
```

启动后：

- 健康检查：http://127.0.0.1:3001/health  
- 上报地址：http://127.0.0.1:3001/reportData  

## 4. 让 monitor-admin 连 Java 版

`monitor-admin` 通过 Vite 代理访问后端。在 `monitor-admin/vite.config.ts` 中把代理目标改为 **3001**：

```ts
proxy: {
  '/api': { target: 'http://127.0.0.1:3001', changeOrigin: true },
  '/reportData': { target: 'http://127.0.0.1:3001', changeOrigin: true },
  '/getErrorList': { target: 'http://127.0.0.1:3001', changeOrigin: true },
}
```

业务前端 SDK 的 `endpoint` 指向 Java 服务即可，例如：

```env
VITE_MONITOR_ENDPOINT=http://127.0.0.1:3001/reportData
```

## 5. 主要 API（与 Node 版一致）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/health` | 健康检查（含 `mysql: true`） |
| POST | `/reportData` | SDK 上报 |
| GET | `/api/list` | 分页列表 |
| GET | `/api/detail/{id}` | 详情（id 为数字字符串） |
| DELETE | `/api/detail/{id}` | 删除 |
| POST | `/api/batch-delete` | 批量删除 |
| GET | `/api/dashboard` | 首页统计 |
| GET | `/api/overview` | 概览 |
| GET | `/api/projects` | 项目列表 |
| GET | `/api/stats` | 按 category/type 聚合（与 Node 一致） |
| GET | `/api/trend` | 按日趋势（排除 performance，与 Node 一致） |

**配置项：** `monitorx.cors-enabled`（默认 `true`）可关闭 CORS。

## 6. 数据说明

- 列表/详情中的 `_id` 对应 MySQL 自增主键 `id` 的字符串形式  
- `data` 字段为上报原始 JSON，与 Mongo 版结构一致  
- 慢接口分级（偏慢/较慢/慢/严重慢）逻辑与 Node 版相同  

## 7. 常见问题

**连接被拒绝**

- 确认 MySQL 已启动：`mysql -u root -p -e "SELECT 1"`  
- 检查用户名、密码、库名 `fe_monitor`  

**admin 仍提示 MongoDB**

- 确认代理指向 3001，且 Java 服务已启动  
- 浏览器强刷或重启 `npm run admin`  
