package com.teslafin;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class TeslaFinAiApplication {

    public static void main(String[] args) {
        SpringApplication.run(TeslaFinAiApplication.class, args);
    }
}
