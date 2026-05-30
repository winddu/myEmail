# MyEmail 电子邮件收发系统

基于 Java + Spring Boot + H2 数据库的轻量级电子邮件系统，支持多域名管理、标准 IMAP/SMTP 协议接口，使用单一 JAR 包运行，无需额外数据库服务。

## 功能特性

### 管理员功能
- **用户管理** — 增删改查用户，分配域名、配额、角色
- **多域名管理** — 支持多个邮件域名，每个域名可关联不同阿里云账户
- **阿里云账户管理** — 多账户支持，可设置默认账户
- **DNS自动配置** — 一键配置 MX/SPF/DMARC/A 记录
- **邮件管理** — 查看/删除所有用户的邮件及附件
- **存储监控** — 查看全局和每用户存储使用情况
- **Web收发邮件** — 在管理后台直接发送测试邮件

### 普通用户功能
- **收件箱** — 查看、阅读邮件
- **发送邮件** — 撰写并发送邮件（支持附件）
- **已发送** — 查看已发送邮件
- **标准 IMAP/SMTP** — 支持 Outlook、Thunderbird 等邮件客户端连接

### 标准协议接口
- **IMAP4rev1 (RFC 3501)** — LOGIN、SELECT、FETCH、STORE、SEARCH、UID、LIST、STATUS、APPEND 等
- **SMTP (RFC 5321)** — EHLO、AUTH LOGIN/PLAIN、MAIL FROM、RCPT TO、DATA

## 技术栈

| 组件 | 技术 |
|------|------|
| 框架 | Spring Boot 3.2.5 |
| 数据库 | H2 Database（文件模式，零配置） |
| ORM | Spring Data JPA + Hibernate |
| 身份认证 | Spring Security + JWT |
| 前端 | Thymeleaf + Bootstrap 5 |
| IMAP/SMTP | Netty 自定义实现 |
| 阿里云SDK | aliyun-java-sdk-core + alidns |

## 快速开始

### 环境要求

- JDK 17+
- Maven 3.6+

### 构建

```bash
git clone <repo-url>
cd myEmail
mvn clean package -DskipTests
```

### 运行

```bash
java -jar target/myemail-1.0.0.jar
```

或指定端口：

```bash
java -jar target/myemail-1.0.0.jar --server.port=8080
```

### 访问

| 服务 | 地址 |
|------|------|
| Web管理后台 | http://localhost:8080 |
| IMAP | localhost:143 |
| SMTP | localhost:25 |
| H2数据库控制台 | http://localhost:8080/h2-console |

### 默认管理员账号

- **用户名:** admin
- **密码:** admin123

首次启动自动创建，请及时修改密码。

## 数据库

使用 H2 文件数据库，数据文件位于项目运行目录下的 `./data/myemail.mv.db`。

不需要安装任何数据库服务，停止应用后可直接拷贝数据文件迁移。

## 配置说明

### 核心配置 (`application.yml`)

```yaml
server:
  port: 8080                    # Web端口

spring:
  datasource:
    url: jdbc:h2:file:./data/myemail;AUTO_SERVER=TRUE;MODE=MySQL

app:
  jwt:
    secret: <JWT签名密钥>        # 建议修改为自定义密钥
    expiration-ms: 86400000      # Token有效期(24小时)
  mail:
    server:
      smtp-port: 25             # SMTP服务端口
      imap-port: 143            # IMAP服务端口
  storage:
    path: ./storage/attachments  # 附件存储路径
    max-attachment-size: 52428800 # 最大附件大小(50MB)
```

### 多域名 & 阿里云配置流程

1. 登录管理后台 → **Aliyun Accounts** → 添加阿里云账户（AccessKey / Secret）
2. 进入 **Domains** → 添加域名，选择关联的阿里云账户
3. 点击 **Auto Configure DNS** 自动配置 MX/SPF/DMARC 记录
4. 在 **Users** 中添加用户，选择所属域名
5. 用户即可使用 `用户名@域名` 格式的邮箱地址

## 文件结构

```
myEmail/
├── pom.xml
├── src/main/java/com/myemail/
│   ├── MyEmailApplication.java           # 应用入口
│   ├── config/                           # 配置类
│   ├── model/                            # JPA实体
│   ├── repository/                       # 数据访问层
│   ├── service/                          # 业务逻辑
│   ├── controller/                       # REST API & 页面路由
│   ├── mailserver/
│   │   ├── imap/                         # IMAP服务器实现
│   │   └── smtp/                         # SMTP服务器实现
│   ├── security/                         # JWT & Spring Security
│   └── dto/                              # 数据传输对象
├── src/main/resources/
│   ├── application.yml                   # 配置文件
│   ├── templates/                        # Thymeleaf模板
│   │   ├── login.html                    # 登录页
│   │   ├── admin/index.html              # 管理后台
│   │   └── user/index.html               # 用户界面
│   └── static/                           # 静态资源
├── storage/attachments/                  # 附件存储
└── data/                                 # H2数据库文件
```

## API 接口

### 认证

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/auth/login` | 登录获取JWT |
| GET | `/api/auth/me` | 获取当前用户信息 |

### 管理员 API (`/api/admin/`)

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/users` | 用户列表 |
| POST | `/users` | 创建用户 |
| PUT | `/users/{id}` | 更新用户 |
| DELETE | `/users/{id}` | 禁用用户 |
| GET | `/domains` | 域名列表 |
| POST | `/domains` | 添加域名 |
| PUT | `/domains/{id}` | 更新域名 |
| DELETE | `/domains/{id}` | 删除域名 |
| POST | `/domains/{id}/dns-configure` | 自动配置DNS |
| GET | `/aliyun-accounts` | 阿里云账户列表 |
| POST | `/aliyun-accounts` | 添加阿里云账户 |
| GET | `/emails` | 所有邮件列表 |
| DELETE | `/emails/{id}` | 删除邮件 |
| GET | `/storage` | 存储信息 |
| GET | `/storage/users` | 用户存储详情 |

### 用户 API (`/api/user/`)

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/emails?folder=INBOX&page=0&size=50` | 邮件列表 |
| GET | `/emails/{id}` | 邮件详情 |
| POST | `/send` | 发送邮件 (multipart) |
| DELETE | `/emails/{id}` | 删除邮件 |
| PUT | `/emails/{id}/move?folder=TRASH` | 移动邮件 |
| PUT | `/emails/{id}/read?read=true` | 标记已读 |
| PUT | `/emails/{id}/flag?flagged=true` | 标记星标 |
| GET | `/unread-count` | 未读数 |
| GET | `/attachments/{id}` | 下载附件 |

## 开发

```bash
# 编译
mvn compile

# 运行 (开发模式)
mvn spring-boot:run

# 打包
mvn clean package -DskipTests
```

## 注意事项

- IMAP 和 SMTP 服务在应用启动后异步启动，默认需要等待约 3 秒
- Windows 上 SMTP 端口 25 可能需要管理员权限
- 生产环境建议修改 `app.jwt.secret` 为自定义密钥
- 阿里云 DNS 自动配置需要域名已在阿里云管理
- 默认管理员密码 `admin123`，首次使用请立即修改
