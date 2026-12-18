package com.example.durak.infrastructure;

import com.example.durak.engine.DurakEngine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EngineConfiguration {

    @Bean
    public DurakEngine durakEngine() {
        return new DurakEngine();
    }
}
