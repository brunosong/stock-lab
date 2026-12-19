package com.example.stocklab.lab;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LabConfig {

    @Bean
    public ScenarioBook.Lab lab(LabDatabase database, Gate gate, Timeline timeline, ResultBoard board) {
        return new ScenarioBook.Lab(database, gate, timeline, board);
    }
}
