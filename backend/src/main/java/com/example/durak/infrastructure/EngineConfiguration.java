package com.example.durak.infrastructure;

import com.example.durak.ai.BotPlayerService;
import com.example.durak.engine.DurakEngine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EngineConfiguration {

    @Bean
    public DurakEngine durakEngine() {
        return new DurakEngine();
    }

    @Bean
    public BotPlayerService botPlayerService(DurakEngine durakEngine) {
        return new BotPlayerService(durakEngine);
    }
}
