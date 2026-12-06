package com.triageflow;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.triageflow.mapper")
public class TriageFlowApplication {

    public static void main(String[] args) {
        SpringApplication.run(TriageFlowApplication.class, args);
    }
}
