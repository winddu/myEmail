package com.myemail.mailserver.smtp;

import com.myemail.service.EmailService;
import com.myemail.service.UserService;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.channel.ChannelFutureListener;
import io.netty.handler.codec.LineBasedFrameDecoder;
import io.netty.handler.codec.string.StringDecoder;
import io.netty.handler.codec.string.StringEncoder;
import io.netty.handler.timeout.IdleStateHandler;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

@Component
public class SmtpServer {

    private static final Logger log = LoggerFactory.getLogger(SmtpServer.class);

    private final UserService userService;
    private final EmailService emailService;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    private final int port;

    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;

    public SmtpServer(UserService userService, EmailService emailService,
                      org.springframework.security.crypto.password.PasswordEncoder passwordEncoder,
                      org.springframework.core.env.Environment env) {
        this.userService = userService;
        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
        this.port = Integer.parseInt(env.getProperty("app.mail.server.smtp-port", "25"));
    }

    public void start() {
        bossGroup = new NioEventLoopGroup(1);
        workerGroup = new NioEventLoopGroup();

        try {
            ServerBootstrap b = new ServerBootstrap();
            b.group(bossGroup, workerGroup)
                    .channel(NioServerSocketChannel.class)
                    .childHandler(new ChannelInitializer<SocketChannel>() {
                        @Override
                        protected void initChannel(SocketChannel ch) {
                            ChannelPipeline p = ch.pipeline();
                            p.addLast(new IdleStateHandler(30, 0, 0, TimeUnit.SECONDS));
                            p.addLast(new LineBasedFrameDecoder(65536));
                            p.addLast(new StringDecoder(StandardCharsets.US_ASCII));
                            p.addLast(new StringEncoder(StandardCharsets.US_ASCII));
                            p.addLast(new SmtpHandler(userService, emailService, passwordEncoder));
                        }
                    })
                    .option(ChannelOption.SO_BACKLOG, 128)
                    .childOption(ChannelOption.SO_KEEPALIVE, true);

            b.bind(port).addListener((ChannelFutureListener) future -> {
                if (future.isSuccess()) {
                    log.info("SMTP server started on port {}", port);
                } else {
                    log.error("SMTP server failed to bind on port {}", port, future.cause());
                }
            });
        } catch (Exception e) {
            log.error("SMTP server failed to start", e);
        }
    }

    @PreDestroy
    public void stop() {
        if (bossGroup != null) bossGroup.shutdownGracefully();
        if (workerGroup != null) workerGroup.shutdownGracefully();
        log.info("SMTP server stopped");
    }
}
