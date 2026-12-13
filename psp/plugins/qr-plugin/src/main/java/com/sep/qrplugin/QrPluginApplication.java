package com.sep.qrplugin;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling // QrStatusChecker
public class QrPluginApplication {

    public static void main(String[] args) {
        SpringApplication.run(QrPluginApplication.class, args);
    }
}
